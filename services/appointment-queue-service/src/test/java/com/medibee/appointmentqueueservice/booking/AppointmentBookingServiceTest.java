package com.medibee.appointmentqueueservice.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.medibee.appointmentqueueservice.availability.model.DoctorScheduleSnapshot;
import com.medibee.appointmentqueueservice.availability.model.SchedulableDoctorDto;
import com.medibee.appointmentqueueservice.availability.model.ScheduleWindow;
import com.medibee.appointmentqueueservice.availability.model.SlotStatus;
import com.medibee.appointmentqueueservice.availability.port.DoctorScheduleClient;
import com.medibee.appointmentqueueservice.availability.service.DoctorAvailabilityService;
import com.medibee.appointmentqueueservice.availability.service.InvalidAvailabilityRequestException;
import com.medibee.appointmentqueueservice.booking.adapter.InMemoryAppointmentStore;
import com.medibee.appointmentqueueservice.booking.model.AppointmentReferenceDto;
import com.medibee.appointmentqueueservice.booking.model.AppointmentSummaryDto;
import com.medibee.appointmentqueueservice.booking.model.CreateAppointmentRequest;
import com.medibee.appointmentqueueservice.booking.service.AppointmentBookingService;
import com.medibee.appointmentqueueservice.booking.service.ForbiddenBookingException;
import com.medibee.appointmentqueueservice.booking.service.SlotConflictException;
import com.medibee.appointmentqueueservice.config.AppointmentProperties;
import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AppointmentBookingServiceTest {

    private static final ZoneId DHAKA = ZoneId.of("Asia/Dhaka");
    private static final UUID DOCTOR_ID = UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa1");
    private static final UUID PATIENT_A = UUID.fromString("bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbb1");
    private static final UUID PATIENT_B = UUID.fromString("bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbb2");
    private static final LocalDate BOOKING_DATE = LocalDate.of(2026, 12, 2);

    private DoctorAvailabilityService availabilityService;
    private AppointmentBookingService bookingService;

    @BeforeEach
    void setUp() {
        var properties = new AppointmentProperties();
        properties.setZoneId("Asia/Dhaka");
        properties.setDefaultSlotMinutes(15);
        properties.setMaxAdvanceDays(30);
        properties.setLocalDemoData(false);

        Instant now = ZonedDateTime.of(2026, 12, 1, 9, 0, 0, 0, DHAKA).toInstant();
        Clock clock = Clock.fixed(now, DHAKA);

        DoctorScheduleClient scheduleClient = new StubScheduleClient(new DoctorScheduleSnapshot(
                DOCTOR_ID,
                "Dr. Amina Rahman",
                "Cardiology",
                true,
                true,
                15,
                List.of(new ScheduleWindow(DayOfWeek.WEDNESDAY, LocalTime.of(9, 0), LocalTime.of(10, 0), 15))));

        var store = new InMemoryAppointmentStore(properties, clock);
        availabilityService = new DoctorAvailabilityService(scheduleClient, store, properties, clock);
        bookingService = new AppointmentBookingService(availabilityService, store, clock);
    }

    @Test
    void booksAvailableSlotOnceAndUpdatesAvailabilityAndHistory() {
        AppointmentSummaryDto created = bookingService.createAppointment(
                PATIENT_A,
                new CreateAppointmentRequest(DOCTOR_ID, BOOKING_DATE, "09:15", "Chest checkup"));

        assertThat(created.status()).isEqualTo(AppointmentStatus.BOOKED);
        assertThat(created.bookingReference()).startsWith("MB-20261202-");
        assertThat(created.endTime()).isEqualTo("09:30");

        var availability = availabilityService.getAvailability(DOCTOR_ID, BOOKING_DATE);
        assertThat(availability.slots().get(1).status()).isEqualTo(SlotStatus.BOOKED);
        assertThat(availability.slots().get(1).selectable()).isFalse();

        assertThat(bookingService.getMyAppointments(PATIENT_A)).hasSize(1);
        assertThat(bookingService.getMyAppointments(PATIENT_B)).isEmpty();
    }

    @Test
    void rejectsConflictingBookingsUnderConcurrency() throws Exception {
        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger conflictCount = new AtomicInteger();

        try {
            List<Callable<Void>> tasks = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                UUID patientId = UUID.randomUUID();
                tasks.add(() -> {
                    ready.countDown();
                    go.await();
                    try {
                        bookingService.createAppointment(
                                patientId,
                                new CreateAppointmentRequest(DOCTOR_ID, BOOKING_DATE, "09:30", "Concurrent test"));
                        successCount.incrementAndGet();
                    } catch (SlotConflictException ex) {
                        conflictCount.incrementAndGet();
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

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(conflictCount.get()).isEqualTo(threads - 1);
    }

    @Test
    void enforcesPatientOwnershipAndAllowsCancelToFreeSlot() {
        AppointmentSummaryDto created = bookingService.createAppointment(
                PATIENT_A,
                new CreateAppointmentRequest(DOCTOR_ID, BOOKING_DATE, "09:00", "Follow up"));

        assertThatThrownBy(() -> bookingService.getMyAppointment(PATIENT_B, created.appointmentId()))
                .isInstanceOf(ForbiddenBookingException.class);

        assertThatThrownBy(() -> bookingService.cancelAppointment(PATIENT_B, created.appointmentId(), "Not mine"))
                .isInstanceOf(ForbiddenBookingException.class);

        AppointmentSummaryDto cancelled = bookingService.cancelAppointment(
                PATIENT_A, created.appointmentId(), "Schedule changed");

        assertThat(cancelled.status()).isEqualTo(AppointmentStatus.CANCELLED);
        assertThat(cancelled.cancellationReason()).isEqualTo("Schedule changed");

        var availability = availabilityService.getAvailability(DOCTOR_ID, BOOKING_DATE);
        assertThat(availability.slots().get(0).status()).isEqualTo(SlotStatus.AVAILABLE);
        assertThat(availability.slots().get(0).selectable()).isTrue();

        assertThatThrownBy(() -> bookingService.cancelAppointment(PATIENT_A, created.appointmentId(), "Again"))
                .isInstanceOf(SlotConflictException.class);
    }

    @Test
    void rejectsSlotOutsideScheduleAndExposesNonClinicalReference() {
        assertThatThrownBy(() -> bookingService.createAppointment(
                PATIENT_A,
                new CreateAppointmentRequest(DOCTOR_ID, BOOKING_DATE, "11:00", "Invalid")))
                .isInstanceOf(InvalidAvailabilityRequestException.class);

        AppointmentSummaryDto created = bookingService.createAppointment(
                PATIENT_A,
                new CreateAppointmentRequest(DOCTOR_ID, BOOKING_DATE, "09:45", "Private note"));

        AppointmentReferenceDto ref = bookingService.getAppointmentReference(created.appointmentId());
        assertThat(ref.appointmentId()).isEqualTo(created.appointmentId());
        assertThat(ref.doctorId()).isEqualTo(DOCTOR_ID);
        assertThat(ref.patientId()).isEqualTo(PATIENT_A);
        assertThat(ref.status()).isEqualTo(AppointmentStatus.BOOKED);
    }

    private record StubScheduleClient(DoctorScheduleSnapshot snapshot) implements DoctorScheduleClient {
        @Override
        public Optional<DoctorScheduleSnapshot> fetchDoctorSchedule(UUID doctorId) {
            return doctorId.equals(snapshot.doctorId()) ? Optional.of(snapshot) : Optional.empty();
        }

        @Override
        public List<SchedulableDoctorDto> listSchedulableDoctors() {
            return List.of();
        }
    }
}
