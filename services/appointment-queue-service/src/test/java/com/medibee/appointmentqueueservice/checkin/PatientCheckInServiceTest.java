package com.medibee.appointmentqueueservice.checkin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.medibee.appointmentqueueservice.availability.model.DoctorScheduleSnapshot;
import com.medibee.appointmentqueueservice.availability.model.SchedulableDoctorDto;
import com.medibee.appointmentqueueservice.availability.model.ScheduleWindow;
import com.medibee.appointmentqueueservice.availability.port.DoctorScheduleClient;
import com.medibee.appointmentqueueservice.availability.service.DoctorAvailabilityService;
import com.medibee.appointmentqueueservice.booking.adapter.InMemoryAppointmentStore;
import com.medibee.appointmentqueueservice.booking.model.AppointmentSummaryDto;
import com.medibee.appointmentqueueservice.booking.model.CreateAppointmentRequest;
import com.medibee.appointmentqueueservice.booking.service.AppointmentBookingService;
import com.medibee.appointmentqueueservice.booking.service.ForbiddenBookingException;
import com.medibee.appointmentqueueservice.booking.service.SlotConflictException;
import com.medibee.appointmentqueueservice.checkin.model.CheckInAppointmentDto;
import com.medibee.appointmentqueueservice.checkin.port.DoctorAssignmentClient;
import com.medibee.appointmentqueueservice.checkin.service.PatientCheckInService;
import com.medibee.appointmentqueueservice.config.AppointmentProperties;
import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
import com.medibee.appointmentqueueservice.security.CallerPrincipal;
import com.medibee.appointmentqueueservice.security.UserRole;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PatientCheckInServiceTest {

    private static final ZoneId DHAKA = ZoneId.of("Asia/Dhaka");
    private static final UUID DOCTOR_A = UUID.fromString("11111111-1111-4111-8111-111111111101");
    private static final UUID DOCTOR_B = UUID.fromString("11111111-1111-4111-8111-111111111102");
    private static final UUID ASSISTANT_A = UUID.fromString("44444444-4444-4444-8444-444444444401");
    private static final UUID ASSISTANT_B = UUID.fromString("44444444-4444-4444-8444-444444444402");
    private static final UUID UNASSIGNED_ASSISTANT = UUID.fromString("44444444-4444-4444-8444-444444444409");
    private static final UUID ADMIN_ID = UUID.fromString("55555555-5555-4555-8555-555555555501");
    private static final UUID PATIENT_ID = UUID.fromString("22222222-2222-4222-8222-222222222201");
    private static final LocalDate VISIT_DATE = LocalDate.of(2026, 12, 2);

    private AppointmentBookingService bookingService;
    private PatientCheckInService checkInService;
    private AppointmentSummaryDto doctorABooking;
    private AppointmentSummaryDto doctorBBooking;

    @BeforeEach
    void setUp() {
        var properties = new AppointmentProperties();
        properties.setZoneId("Asia/Dhaka");
        properties.setDefaultSlotMinutes(15);
        properties.setMaxAdvanceDays(30);
        properties.setLocalDemoData(false);

        Instant now = ZonedDateTime.of(2026, 12, 1, 9, 0, 0, 0, DHAKA).toInstant();
        Clock clock = Clock.fixed(now, DHAKA);

        Map<UUID, DoctorScheduleSnapshot> doctors = Map.of(
                DOCTOR_A, new DoctorScheduleSnapshot(
                        DOCTOR_A, "Dr. Amina Rahman", "Cardiology", true, true, 15,
                        List.of(new ScheduleWindow(DayOfWeek.WEDNESDAY, LocalTime.of(9, 0), LocalTime.of(11, 0), 15))),
                DOCTOR_B, new DoctorScheduleSnapshot(
                        DOCTOR_B, "Dr. Tariq Karim", "Neurology", true, true, 15,
                        List.of(new ScheduleWindow(DayOfWeek.WEDNESDAY, LocalTime.of(14, 0), LocalTime.of(16, 0), 15))));

        DoctorScheduleClient scheduleClient = new DoctorScheduleClient() {
            @Override
            public Optional<DoctorScheduleSnapshot> fetchDoctorSchedule(UUID doctorId) {
                return Optional.ofNullable(doctors.get(doctorId));
            }

            @Override
            public List<SchedulableDoctorDto> listSchedulableDoctors() {
                return List.of();
            }
        };

        Map<UUID, UUID> assignments = Map.of(
                ASSISTANT_A, DOCTOR_A,
                ASSISTANT_B, DOCTOR_B);
        DoctorAssignmentClient assignmentClient = assistantId -> Optional.ofNullable(assignments.get(assistantId));

        var store = new InMemoryAppointmentStore(properties, clock);
        var availabilityService = new DoctorAvailabilityService(scheduleClient, store, properties, clock);
        bookingService = new AppointmentBookingService(availabilityService, store, clock);
        checkInService = new PatientCheckInService(store, assignmentClient, properties, clock);

        doctorABooking = bookingService.createAppointment(
                PATIENT_ID, new CreateAppointmentRequest(DOCTOR_A, VISIT_DATE, "09:00", "Follow-up"));
        doctorBBooking = bookingService.createAppointment(
                PATIENT_ID, new CreateAppointmentRequest(DOCTOR_B, VISIT_DATE, "14:00", "Consult"));
    }

    @Test
    void assignedAssistantChecksInApprovedAppointmentAndRejectsDuplicate() {
        var assistant = new CallerPrincipal(ASSISTANT_A, UserRole.ASSISTANT);

        assertThatThrownBy(() -> checkInService.checkIn(assistant, doctorABooking.appointmentId()))
                .isInstanceOf(SlotConflictException.class);
        checkInService.accept(assistant, doctorABooking.appointmentId());
        CheckInAppointmentDto checkedIn = checkInService.checkIn(assistant, doctorABooking.appointmentId());

        assertThat(checkedIn.status()).isEqualTo(AppointmentStatus.CHECKED_IN);
        assertThat(checkedIn.checkedInBy()).isEqualTo(ASSISTANT_A);
        assertThat(checkedIn.checkedInAt()).isNotNull();

        assertThatThrownBy(() -> checkInService.checkIn(assistant, doctorABooking.appointmentId()))
                .isInstanceOf(SlotConflictException.class)
                .hasMessageContaining("already checked in");
    }

    @Test
    void rejectsOtherDoctorOrUnassignedAssistantAndAllowsAdmin() {
        var otherAssistant = new CallerPrincipal(ASSISTANT_B, UserRole.ASSISTANT);
        var unassigned = new CallerPrincipal(UNASSIGNED_ASSISTANT, UserRole.ASSISTANT);
        var admin = new CallerPrincipal(ADMIN_ID, UserRole.ADMIN);

        assertThatThrownBy(() -> checkInService.checkIn(otherAssistant, doctorABooking.appointmentId()))
                .isInstanceOf(ForbiddenBookingException.class);
        assertThatThrownBy(() -> checkInService.checkIn(unassigned, doctorABooking.appointmentId()))
                .isInstanceOf(ForbiddenBookingException.class);

        checkInService.accept(admin, doctorBBooking.appointmentId());
        CheckInAppointmentDto checkedInByAdmin = checkInService.checkIn(admin, doctorBBooking.appointmentId());
        assertThat(checkedInByAdmin.status()).isEqualTo(AppointmentStatus.CHECKED_IN);
        assertThat(checkedInByAdmin.checkedInBy()).isEqualTo(ADMIN_ID);
    }

    @Test
    void rejectsCheckInForCancelledAppointmentAndScopesAssistantSearch() {
        bookingService.cancelAppointment(PATIENT_ID, doctorABooking.appointmentId(), "Cannot attend");

        var assistantA = new CallerPrincipal(ASSISTANT_A, UserRole.ASSISTANT);
        assertThatThrownBy(() -> checkInService.checkIn(assistantA, doctorABooking.appointmentId()))
                .isInstanceOf(SlotConflictException.class)
                .hasMessageContaining("CANCELLED");

        List<CheckInAppointmentDto> scopedResults = checkInService.searchAppointments(
                assistantA, VISIT_DATE, null, doctorABooking.bookingReference());
        assertThat(scopedResults).hasSize(1);
        assertThat(scopedResults.get(0).doctorId()).isEqualTo(DOCTOR_A);

        assertThatThrownBy(() -> checkInService.searchAppointments(assistantA, VISIT_DATE, DOCTOR_B, null))
                .isInstanceOf(ForbiddenBookingException.class);
    }
    @Test
    void assignedAssistantCanDeclineAndReleaseTheSlot() {
        var assistant = new CallerPrincipal(ASSISTANT_A, UserRole.ASSISTANT);
        var otherAssistant = new CallerPrincipal(ASSISTANT_B, UserRole.ASSISTANT);
        UUID rejectedId = doctorABooking.appointmentId();

        assertThatThrownBy(() -> checkInService.reject(otherAssistant, rejectedId))
                .isInstanceOf(ForbiddenBookingException.class);
        assertThat(checkInService.reject(assistant, rejectedId).status()).isEqualTo(AppointmentStatus.REJECTED);
        assertThat(checkInService.reject(assistant, rejectedId).status()).isEqualTo(AppointmentStatus.REJECTED);
        assertThatThrownBy(() -> checkInService.accept(assistant, rejectedId))
                .isInstanceOf(SlotConflictException.class);

        var newRequest = new CreateAppointmentRequest(DOCTOR_A, VISIT_DATE, "09:00", "New request");
        assertThat(bookingService.createAppointment(PATIENT_ID, newRequest).appointmentId()).isNotEqualTo(rejectedId);
        assertThat(bookingService.getMyAppointment(PATIENT_ID, rejectedId).status()).isEqualTo(AppointmentStatus.REJECTED);
    }
}
