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
import com.medibee.appointmentqueueservice.booking.service.SlotConflictException;
import com.medibee.appointmentqueueservice.checkin.port.DoctorAssignmentClient;
import com.medibee.appointmentqueueservice.checkin.service.PatientCheckInService;
import com.medibee.appointmentqueueservice.config.AppointmentProperties;
import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
import com.medibee.appointmentqueueservice.domain.QueueEntryStatus;
import com.medibee.appointmentqueueservice.domain.QueueEventType;
import com.medibee.appointmentqueueservice.queue.adapter.InMemoryQueueStore;
import com.medibee.appointmentqueueservice.queue.model.QueueBoardResponse;
import com.medibee.appointmentqueueservice.queue.model.QueueEntryDto;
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
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SerialQueueServiceTest {

    private static final ZoneId DHAKA = ZoneId.of("Asia/Dhaka");
    private static final UUID DOCTOR_A = UUID.fromString("11111111-1111-4111-8111-111111111101");
    private static final UUID DOCTOR_B = UUID.fromString("11111111-1111-4111-8111-111111111102");
    private static final UUID ASSISTANT_A = UUID.fromString("44444444-4444-4444-8444-444444444401");
    private static final UUID ASSISTANT_B = UUID.fromString("44444444-4444-4444-8444-444444444402");
    private static final LocalDate VISIT_DATE = LocalDate.of(2026, 12, 2);

    private InMemoryAppointmentStore appointmentStore;
    private AppointmentBookingService bookingService;
    private PatientCheckInService checkInService;
    private SerialQueueService queueService;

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
                        List.of(new ScheduleWindow(DayOfWeek.WEDNESDAY, LocalTime.of(9, 0), LocalTime.of(12, 0), 15))),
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

        appointmentStore = new InMemoryAppointmentStore(properties, clock);
        var availabilityService = new DoctorAvailabilityService(scheduleClient, appointmentStore, properties, clock);
        bookingService = new AppointmentBookingService(availabilityService, appointmentStore, clock);
        checkInService = new PatientCheckInService(appointmentStore, assignmentClient, properties, clock);
        var queueStore = new InMemoryQueueStore(appointmentStore);
        queueService = new SerialQueueService(
                queueStore,
                appointmentStore,
                assignmentClient,
                scheduleClient,
                new SerialOrderQueueStrategy(),
                properties,
                clock);
    }

    @Test
    void managesSessionSerialsCallNextSkipCompleteAndRecordsAuditEvents() {
        var assistantA = new CallerPrincipal(ASSISTANT_A, UserRole.ASSISTANT);
        var doctorA = new CallerPrincipal(DOCTOR_A, UserRole.DOCTOR);

        UUID appt1 = bookAndCheckIn(DOCTOR_A, "09:00", assistantA);
        UUID appt2 = bookAndCheckIn(DOCTOR_A, "09:15", assistantA);

        QueueBoardResponse opened = queueService.createOrOpenSession(assistantA, null, VISIT_DATE);
        assertThat(opened.sessionExists()).isTrue();

        QueueEntryDto serial1 = queueService.issueSerial(assistantA, appt1);
        QueueEntryDto serial2 = queueService.issueSerial(assistantA, appt2);
        assertThat(serial1.serialNumber()).isEqualTo(1);
        assertThat(serial2.serialNumber()).isEqualTo(2);
        assertThat(appointmentStore.findById(appt1).orElseThrow().status()).isEqualTo(AppointmentStatus.IN_QUEUE);

        QueueEntryDto skipped = queueService.skipEntry(assistantA, serial1.entryId(), "Stepped out");
        assertThat(skipped.status()).isEqualTo(QueueEntryStatus.SKIPPED);

        QueueEntryDto serving = queueService.callNext(doctorA, opened.sessionId());
        assertThat(serving.serialNumber()).isEqualTo(2);
        assertThat(serving.status()).isEqualTo(QueueEntryStatus.SERVING);

        QueueEntryDto completed = queueService.completeEntry(doctorA, serving.entryId(), "Done");
        assertThat(completed.status()).isEqualTo(QueueEntryStatus.COMPLETED);
        assertThat(appointmentStore.findById(appt2).orElseThrow().status()).isEqualTo(AppointmentStatus.COMPLETED);

        QueueBoardResponse board = queueService.getCurrentQueueBoard(doctorA, null, VISIT_DATE);
        assertThat(board.events().stream().map(e -> e.eventType())).containsExactlyInAnyOrder(
                QueueEventType.SESSION_CREATED,
                QueueEventType.SERIAL_ISSUED,
                QueueEventType.SERIAL_ISSUED,
                QueueEventType.SKIPPED,
                QueueEventType.CALLED_NEXT,
                QueueEventType.COMPLETED);
    }

    @Test
    void preventsDuplicateSerialsUnderConcurrentIssuance() throws Exception {
        var assistantA = new CallerPrincipal(ASSISTANT_A, UserRole.ASSISTANT);
        List<String> slots = List.of("09:00", "09:15", "09:30", "09:45", "10:00", "10:15");
        List<UUID> appointmentIds = new ArrayList<>();
        for (String slot : slots) {
            appointmentIds.add(bookAndCheckIn(DOCTOR_A, slot, assistantA));
        }

        int count = appointmentIds.size();
        ExecutorService pool = Executors.newFixedThreadPool(count);
        CountDownLatch ready = new CountDownLatch(count);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();

        try {
            for (UUID apptId : appointmentIds) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return queueService.issueSerial(assistantA, apptId).serialNumber();
                }));
            }
            ready.await();
            go.countDown();

            Set<Integer> issuedSerials = new HashSet<>();
            for (Future<Integer> future : futures) {
                issuedSerials.add(future.get());
            }
            assertThat(issuedSerials).containsExactlyInAnyOrder(1, 2, 3, 4, 5, 6);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void rejectsDuplicateSerialForSameAppointmentUnderConcurrency() throws Exception {
        var assistantA = new CallerPrincipal(ASSISTANT_A, UserRole.ASSISTANT);
        UUID apptId = bookAndCheckIn(DOCTOR_A, "09:00", assistantA);

        int threads = 6;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger conflict = new AtomicInteger();

        try {
            List<Callable<Void>> tasks = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                tasks.add(() -> {
                    ready.countDown();
                    go.await();
                    try {
                        queueService.issueSerial(assistantA, apptId);
                        success.incrementAndGet();
                    } catch (SlotConflictException ex) {
                        conflict.incrementAndGet();
                    }
                    return null;
                });
            }
            List<Future<Void>> futures = new ArrayList<>();
            for (Callable<Void> task : tasks) {
                futures.add(pool.submit(task));
            }
            ready.await();
            go.countDown();
            for (Future<Void> future : futures) {
                future.get();
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(success.get()).isEqualTo(1);
        assertThat(conflict.get()).isEqualTo(threads - 1);
    }

    @Test
    void preventsAnotherDoctorsAssistantOrDoctorFromModifyingQueue() {
        var assistantA = new CallerPrincipal(ASSISTANT_A, UserRole.ASSISTANT);
        var assistantB = new CallerPrincipal(ASSISTANT_B, UserRole.ASSISTANT);
        var doctorB = new CallerPrincipal(DOCTOR_B, UserRole.DOCTOR);

        UUID appt1 = bookAndCheckIn(DOCTOR_A, "09:00", assistantA);
        QueueBoardResponse session = queueService.createOrOpenSession(assistantA, null, VISIT_DATE);
        QueueEntryDto serial1 = queueService.issueSerial(assistantA, appt1);

        assertThatThrownBy(() -> queueService.getCurrentQueueBoard(assistantB, DOCTOR_A, VISIT_DATE))
                .isInstanceOf(ForbiddenBookingException.class);
        assertThatThrownBy(() -> queueService.issueSerial(assistantB, appt1))
                .isInstanceOf(ForbiddenBookingException.class);
        assertThatThrownBy(() -> queueService.callNext(assistantB, session.sessionId()))
                .isInstanceOf(ForbiddenBookingException.class);
        assertThatThrownBy(() -> queueService.skipEntry(assistantB, serial1.entryId(), "Unauthorized"))
                .isInstanceOf(ForbiddenBookingException.class);
        assertThatThrownBy(() -> queueService.completeEntry(doctorB, serial1.entryId(), "Unauthorized"))
                .isInstanceOf(ForbiddenBookingException.class);
    }

    @Test
    void completeVisitMarksPatientCompletedAndAutomaticallyCallsNextWaitingSerial() {
        var assistantA = new CallerPrincipal(ASSISTANT_A, UserRole.ASSISTANT);
        var doctorA = new CallerPrincipal(DOCTOR_A, UserRole.DOCTOR);

        UUID appt1 = bookAndCheckIn(DOCTOR_A, "09:00", assistantA);
        UUID appt2 = bookAndCheckIn(DOCTOR_A, "09:15", assistantA);

        QueueBoardResponse session = queueService.createOrOpenSession(assistantA, null, VISIT_DATE);
        QueueEntryDto serial1 = queueService.issueSerial(assistantA, appt1);
        QueueEntryDto serial2 = queueService.issueSerial(assistantA, appt2);
        queueService.callNext(doctorA, session.sessionId());

        QueueEntryDto completed = queueService.completeVisit(doctorA, appt1);
        assertThat(completed.status()).isEqualTo(QueueEntryStatus.COMPLETED);

        QueueBoardResponse board = queueService.getCurrentQueueBoard(doctorA, DOCTOR_A, VISIT_DATE);
        assertThat(board.nowServing()).isNotNull();
        assertThat(board.nowServing().entryId()).isEqualTo(serial2.entryId());
        assertThat(board.nowServing().serialNumber()).isEqualTo(serial2.serialNumber());
        assertThat(board.nowServing().status()).isEqualTo(QueueEntryStatus.SERVING);
        assertThat(board.entries().stream().filter(e -> e.status() == QueueEntryStatus.COMPLETED).count()).isEqualTo(1);
        assertThat(board.entries().stream().filter(e -> e.status() == QueueEntryStatus.WAITING).count()).isEqualTo(0);
    }

    @Test
    void completeVisitPromotesWaitingFirstPatientWhenNoneServingAndCallsNext() {
        var assistantA = new CallerPrincipal(ASSISTANT_A, UserRole.ASSISTANT);
        var doctorA = new CallerPrincipal(DOCTOR_A, UserRole.DOCTOR);

        UUID appt1 = bookAndCheckIn(DOCTOR_A, "09:00", assistantA);
        UUID appt2 = bookAndCheckIn(DOCTOR_A, "09:15", assistantA);

        queueService.createOrOpenSession(assistantA, null, VISIT_DATE);
        queueService.issueSerial(assistantA, appt1);
        QueueEntryDto serial2 = queueService.issueSerial(assistantA, appt2);

        QueueEntryDto completed = queueService.completeVisit(doctorA, appt1);
        assertThat(completed.status()).isEqualTo(QueueEntryStatus.COMPLETED);

        QueueBoardResponse board = queueService.getCurrentQueueBoard(doctorA, DOCTOR_A, VISIT_DATE);
        assertThat(board.nowServing()).isNotNull();
        assertThat(board.nowServing().entryId()).isEqualTo(serial2.entryId());
        assertThat(board.nowServing().status()).isEqualTo(QueueEntryStatus.SERVING);
    }

    private UUID bookAndCheckIn(UUID doctorId, String slotStart, CallerPrincipal assistant) {
        AppointmentSummaryDto booked = bookingService.createAppointment(
                UUID.randomUUID(),
                new CreateAppointmentRequest(doctorId, VISIT_DATE, slotStart, "Checkup"));
        checkInService.accept(assistant, booked.appointmentId());
        checkInService.checkIn(assistant, booked.appointmentId());
        return booked.appointmentId();
    }
}
