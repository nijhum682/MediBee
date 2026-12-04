package com.medibee.appointmentqueueservice.queue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.medibee.appointmentqueueservice.availability.model.DoctorScheduleSnapshot;
import com.medibee.appointmentqueueservice.availability.model.SchedulableDoctorDto;
import com.medibee.appointmentqueueservice.availability.port.DoctorScheduleClient;
import com.medibee.appointmentqueueservice.booking.adapter.InMemoryAppointmentStore;
import com.medibee.appointmentqueueservice.booking.model.AppointmentRecord;
import com.medibee.appointmentqueueservice.booking.service.ForbiddenBookingException;
import com.medibee.appointmentqueueservice.checkin.model.CheckInAppointmentDto;
import com.medibee.appointmentqueueservice.checkin.port.DoctorAssignmentClient;
import com.medibee.appointmentqueueservice.checkin.service.PatientCheckInService;
import com.medibee.appointmentqueueservice.config.AppointmentProperties;
import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
import com.medibee.appointmentqueueservice.queue.adapter.InMemoryQueueStore;
import com.medibee.appointmentqueueservice.queue.model.DoctorUpcomingAppointmentDto;
import com.medibee.appointmentqueueservice.queue.model.QueueBoardResponse;
import com.medibee.appointmentqueueservice.queue.service.SerialQueueService;
import com.medibee.appointmentqueueservice.queue.strategy.SerialOrderQueueStrategy;
import com.medibee.appointmentqueueservice.security.CallerPrincipal;
import com.medibee.appointmentqueueservice.security.UserRole;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DoctorUpcomingIsolationTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Dhaka");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 4);

    private UUID doctor1Id;
    private UUID doctor2Id;
    private UUID assistant1Id;
    private UUID assistant2Id;
    private UUID appt1Id;
    private UUID appt2Id;

    private PatientCheckInService checkInService;
    private SerialQueueService queueService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(TODAY.atTime(9, 0).atZone(ZONE).toInstant(), ZONE);
        AppointmentProperties props = new AppointmentProperties();
        props.setLocalDemoData(false);
        props.setZoneId("Asia/Dhaka");

        doctor1Id = UUID.randomUUID();
        doctor2Id = UUID.randomUUID();
        assistant1Id = UUID.randomUUID();
        assistant2Id = UUID.randomUUID();
        appt1Id = UUID.randomUUID();
        appt2Id = UUID.randomUUID();

        InMemoryAppointmentStore appointmentStore = new InMemoryAppointmentStore(props, clock);
        appointmentStore.createBooking(new AppointmentRecord(
                appt1Id, "MB-DOC1-001", doctor1Id, "Dr. One", "Cardiology",
                UUID.randomUUID(), TODAY, LocalTime.of(9, 30), LocalTime.of(9, 45),
                "Asia/Dhaka", AppointmentStatus.ACCEPTED, "Chest checkup", null, Instant.now(clock), null));
        appointmentStore.createBooking(new AppointmentRecord(
                appt2Id, "MB-DOC2-001", doctor2Id, "Dr. Two", "Neurology",
                UUID.randomUUID(), TODAY, LocalTime.of(10, 0), LocalTime.of(10, 15),
                "Asia/Dhaka", AppointmentStatus.ACCEPTED, "Migraine", null, Instant.now(clock), null));

        Map<UUID, UUID> assignments = Map.of(assistant1Id, doctor1Id, assistant2Id, doctor2Id);
        DoctorAssignmentClient assignmentClient = id -> Optional.ofNullable(assignments.get(id));
        DoctorScheduleClient scheduleClient = new DoctorScheduleClient() {
            @Override
            public Optional<DoctorScheduleSnapshot> fetchDoctorSchedule(UUID doctorId) {
                return Optional.empty();
            }

            @Override
            public List<SchedulableDoctorDto> listSchedulableDoctors() {
                return List.of();
            }
        };

        checkInService = new PatientCheckInService(appointmentStore, assignmentClient, props, clock);
        queueService = new SerialQueueService(
                new InMemoryQueueStore(appointmentStore),
                appointmentStore,
                assignmentClient,
                scheduleClient,
                new SerialOrderQueueStrategy(),
                props,
                clock);
    }

    @Test
    void twoDoctorsAndTwoAssistantsAreStrictlyIsolated() {
        CallerPrincipal doc1 = new CallerPrincipal(doctor1Id, UserRole.DOCTOR);
        CallerPrincipal doc2 = new CallerPrincipal(doctor2Id, UserRole.DOCTOR);
        CallerPrincipal asst1 = new CallerPrincipal(assistant1Id, UserRole.ASSISTANT);
        CallerPrincipal asst2 = new CallerPrincipal(assistant2Id, UserRole.ASSISTANT);

        // Assistant 1 sees only Doctor 1's appointment; Assistant 2 sees only Doctor 2's
        List<CheckInAppointmentDto> asst1List = checkInService.searchAppointments(asst1, TODAY, null, null);
        List<CheckInAppointmentDto> asst2List = checkInService.searchAppointments(asst2, TODAY, null, null);
        assertThat(asst1List).extracting(CheckInAppointmentDto::appointmentId).containsExactly(appt1Id);
        assertThat(asst2List).extracting(CheckInAppointmentDto::appointmentId).containsExactly(appt2Id);

        // Cross-doctor access by assistants is forbidden
        assertThatThrownBy(() -> checkInService.searchAppointments(asst1, TODAY, doctor2Id, null))
                .isInstanceOf(ForbiddenBookingException.class);
        assertThatThrownBy(() -> checkInService.checkIn(asst1, appt2Id))
                .isInstanceOf(ForbiddenBookingException.class);

        // Assistant 1 checks in and issues serial for Doctor 1
        checkInService.checkIn(asst1, appt1Id);
        queueService.createOrOpenSession(asst1, null, TODAY);
        queueService.issueSerial(asst1, appt1Id);

        QueueBoardResponse board1 = queueService.getCurrentQueueBoard(asst1, null, TODAY);
        QueueBoardResponse board2 = queueService.getCurrentQueueBoard(asst2, null, TODAY);
        assertThat(board1.sessionExists()).isTrue();
        assertThat(board1.entries()).hasSize(1);
        assertThat(board2.sessionExists()).isFalse();

        // Doctor 1 sees only Doctor 1's upcoming appointment with serial #1; Doctor 2 sees only Doctor 2's
        List<DoctorUpcomingAppointmentDto> doc1Upcoming = queueService.getDoctorUpcomingAppointments(doc1, null, TODAY);
        List<DoctorUpcomingAppointmentDto> doc2Upcoming = queueService.getDoctorUpcomingAppointments(doc2, null, TODAY);
        assertThat(doc1Upcoming).hasSize(1);
        assertThat(doc1Upcoming.get(0).appointmentId()).isEqualTo(appt1Id);
        assertThat(doc1Upcoming.get(0).serialNumber()).isEqualTo(1);

        assertThat(doc2Upcoming).hasSize(1);
        assertThat(doc2Upcoming.get(0).appointmentId()).isEqualTo(appt2Id);
        assertThat(doc2Upcoming.get(0).serialNumber()).isNull();

        // Doctor 1 cannot query Doctor 2's upcoming appointments
        assertThatThrownBy(() -> queueService.getDoctorUpcomingAppointments(doc1, doctor2Id, TODAY))
                .isInstanceOf(ForbiddenBookingException.class);
    }
}
