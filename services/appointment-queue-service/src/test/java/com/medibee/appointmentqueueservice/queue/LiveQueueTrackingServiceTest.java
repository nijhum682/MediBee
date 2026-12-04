package com.medibee.appointmentqueueservice.queue;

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
import com.medibee.appointmentqueueservice.checkin.port.DoctorAssignmentClient;
import com.medibee.appointmentqueueservice.checkin.service.PatientCheckInService;
import com.medibee.appointmentqueueservice.config.AppointmentProperties;
import com.medibee.appointmentqueueservice.queue.adapter.InMemoryQueueStore;
import com.medibee.appointmentqueueservice.queue.model.LiveQueueStatusDto;
import com.medibee.appointmentqueueservice.queue.model.QueueBoardResponse;
import com.medibee.appointmentqueueservice.queue.model.QueueEntryDto;
import com.medibee.appointmentqueueservice.queue.service.LiveQueueTrackingService;
import com.medibee.appointmentqueueservice.queue.service.SerialQueueService;
import com.medibee.appointmentqueueservice.queue.strategy.SerialOrderQueueStrategy;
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
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LiveQueueTrackingServiceTest {

    private static final ZoneId DHAKA = ZoneId.of("Asia/Dhaka");
    private static final UUID DOCTOR_ID = UUID.fromString("11111111-1111-4111-8111-111111111101");
    private static final UUID ASSISTANT_ID = UUID.fromString("44444444-4444-4444-8444-444444444401");
    private static final UUID PATIENT_1 = UUID.fromString("22222222-2222-4222-8222-222222222201");
    private static final UUID PATIENT_2 = UUID.fromString("22222222-2222-4222-8222-222222222202");
    private static final UUID PATIENT_3 = UUID.fromString("22222222-2222-4222-8222-222222222203");
    private static final LocalDate VISIT_DATE = LocalDate.of(2026, 12, 2);

    private AppointmentBookingService bookingService;
    private PatientCheckInService checkInService;
    private SerialQueueService queueService;
    private LiveQueueTrackingService trackingService;

    @BeforeEach
    void setUp() {
        var properties = new AppointmentProperties();
        properties.setZoneId("Asia/Dhaka");
        properties.setDefaultSlotMinutes(15);
        properties.setMaxAdvanceDays(30);
        properties.setLocalDemoData(false);
        properties.setQueuePollSeconds(10);

        Instant now = ZonedDateTime.of(2026, 12, 1, 9, 0, 0, 0, DHAKA).toInstant();
        Clock clock = Clock.fixed(now, DHAKA);

        var snapshot = new DoctorScheduleSnapshot(
                DOCTOR_ID, "Dr. Amina Rahman", "Cardiology", true, true, 15,
                List.of(new ScheduleWindow(DayOfWeek.WEDNESDAY, LocalTime.of(9, 0), LocalTime.of(12, 0), 15)));

        DoctorScheduleClient scheduleClient = new DoctorScheduleClient() {
            @Override
            public Optional<DoctorScheduleSnapshot> fetchDoctorSchedule(UUID doctorId) {
                return doctorId.equals(DOCTOR_ID) ? Optional.of(snapshot) : Optional.empty();
            }

            @Override
            public List<SchedulableDoctorDto> listSchedulableDoctors() {
                return List.of();
            }
        };

        DoctorAssignmentClient assignmentClient = assistantId ->
                assistantId.equals(ASSISTANT_ID) ? Optional.of(DOCTOR_ID) : Optional.empty();

        var appointmentStore = new InMemoryAppointmentStore(properties, clock);
        var availabilityService = new DoctorAvailabilityService(scheduleClient, appointmentStore, properties, clock);
        bookingService = new AppointmentBookingService(availabilityService, appointmentStore, clock);
        checkInService = new PatientCheckInService(appointmentStore, assignmentClient, properties, clock);
        var queueStore = new InMemoryQueueStore(appointmentStore);
        queueService = new SerialQueueService(
                queueStore, appointmentStore, assignmentClient, scheduleClient,
                new SerialOrderQueueStrategy(), properties, clock);
        trackingService = new LiveQueueTrackingService(
                appointmentStore, queueStore, scheduleClient, properties, clock);
    }

    @Test
    void computesOwnSerialNowServingPeopleAheadAndLabeledEstimate() {
        var assistant = new CallerPrincipal(ASSISTANT_ID, UserRole.ASSISTANT);
        AppointmentSummaryDto appt1 = bookAndCheckIn(PATIENT_1, "09:00", assistant);
        AppointmentSummaryDto appt2 = bookAndCheckIn(PATIENT_2, "09:15", assistant);
        AppointmentSummaryDto appt3 = bookAndCheckIn(PATIENT_3, "09:30", assistant);

        QueueBoardResponse session = queueService.createOrOpenSession(assistant, null, VISIT_DATE);
        QueueEntryDto e1 = queueService.issueSerial(assistant, appt1.appointmentId());
        queueService.issueSerial(assistant, appt2.appointmentId());
        queueService.issueSerial(assistant, appt3.appointmentId());

        queueService.callNext(assistant, session.sessionId());

        LiveQueueStatusDto p3Status = trackingService.getLiveQueueStatus(PATIENT_3, appt3.appointmentId());
        assertThat(p3Status.ownSerial()).isEqualTo(3);
        assertThat(p3Status.nowServingSerial()).isEqualTo(1);
        assertThat(p3Status.peopleAhead()).isEqualTo(2);
        assertThat(p3Status.estimatedWaitMinutes()).isEqualTo(30);
        assertThat(p3Status.estimateLabel()).contains("Estimated wait");
        assertThat(p3Status.estimateNote()).contains("Actual consultation time may vary");
        assertThat(p3Status.pollingIntervalSeconds()).isEqualTo(10);

        LiveQueueStatusDto p1Status = trackingService.getLiveQueueStatus(PATIENT_1, appt1.appointmentId());
        assertThat(p1Status.ownQueueStatus()).isEqualTo("SERVING");
        assertThat(p1Status.peopleAhead()).isZero();
        assertThat(p1Status.estimatedWaitMinutes()).isZero();

        queueService.completeEntry(assistant, e1.entryId(), "Done");
        LiveQueueStatusDto p1Completed = trackingService.getLiveQueueStatus(PATIENT_1, appt1.appointmentId());
        assertThat(p1Completed.ownQueueStatus()).isEqualTo("COMPLETED");
    }

    @Test
    void blocksAnotherPatientFromTrackingUnauthorizedAppointment() {
        AppointmentSummaryDto appt1 = bookingService.createAppointment(
                PATIENT_1, new CreateAppointmentRequest(DOCTOR_ID, VISIT_DATE, "09:00", "Private"));

        LiveQueueStatusDto unqueued = trackingService.getLiveQueueStatus(PATIENT_1, appt1.appointmentId());
        assertThat(unqueued.ownQueueStatus()).isEqualTo("NOT_CHECKED_IN");

        assertThatThrownBy(() -> trackingService.getLiveQueueStatus(PATIENT_2, appt1.appointmentId()))
                .isInstanceOf(ForbiddenBookingException.class);
    }

    private AppointmentSummaryDto bookAndCheckIn(UUID patientId, String slotStart, CallerPrincipal assistant) {
        AppointmentSummaryDto booked = bookingService.createAppointment(
                patientId, new CreateAppointmentRequest(DOCTOR_ID, VISIT_DATE, slotStart, "Checkup"));
        checkInService.accept(assistant, booked.appointmentId());
        checkInService.checkIn(assistant, booked.appointmentId());
        return booked;
    }
}
