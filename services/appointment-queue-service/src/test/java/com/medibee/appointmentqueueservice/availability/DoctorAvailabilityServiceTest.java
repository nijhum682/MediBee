package com.medibee.appointmentqueueservice.availability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.medibee.appointmentqueueservice.availability.model.BookedSlot;
import com.medibee.appointmentqueueservice.availability.model.DoctorAvailabilityResponse;
import com.medibee.appointmentqueueservice.availability.model.DoctorScheduleSnapshot;
import com.medibee.appointmentqueueservice.availability.model.SchedulableDoctorDto;
import com.medibee.appointmentqueueservice.availability.model.ScheduleWindow;
import com.medibee.appointmentqueueservice.availability.model.SlotStatus;
import com.medibee.appointmentqueueservice.availability.port.BookedSlotReader;
import com.medibee.appointmentqueueservice.availability.port.DoctorScheduleClient;
import com.medibee.appointmentqueueservice.availability.service.DoctorAvailabilityService;
import com.medibee.appointmentqueueservice.availability.service.DoctorNotFoundException;
import com.medibee.appointmentqueueservice.availability.service.InvalidAvailabilityRequestException;
import com.medibee.appointmentqueueservice.config.AppointmentProperties;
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

class DoctorAvailabilityServiceTest {

    private static final ZoneId DHAKA = ZoneId.of("Asia/Dhaka");
    private static final UUID ACTIVE_DOCTOR_ID = UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa1");
    private static final UUID INACTIVE_DOCTOR_ID = UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa2");

    private AppointmentProperties properties;
    private Clock fixedClock;

    @BeforeEach
    void setUp() {
        properties = new AppointmentProperties();
        properties.setZoneId("Asia/Dhaka");
        properties.setDefaultSlotMinutes(15);
        properties.setMaxAdvanceDays(30);

        Instant now = ZonedDateTime.of(2026, 12, 1, 9, 20, 0, 0, DHAKA).toInstant();
        fixedClock = Clock.fixed(now, DHAKA);
    }

    @Test
    void marksPastAndBookedSlotsUnselectableAndLeavesFutureOpenSlotsSelectable() {
        DoctorScheduleClient scheduleClient = new StubScheduleClient(Optional.of(new DoctorScheduleSnapshot(
                ACTIVE_DOCTOR_ID,
                "Dr. Amina Rahman",
                "Cardiology",
                true,
                true,
                15,
                List.of(new ScheduleWindow(DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(10, 0), 15)))));
        BookedSlotReader bookedReader = (doctorId, date) -> List.of(
                new BookedSlot(LocalTime.of(9, 30), LocalTime.of(9, 45)));

        var service = new DoctorAvailabilityService(scheduleClient, bookedReader, properties, fixedClock);

        DoctorAvailabilityResponse response = service.getAvailability(ACTIVE_DOCTOR_ID, LocalDate.of(2026, 12, 1));

        assertThat(response.active()).isTrue();
        assertThat(response.timeZone()).isEqualTo("Asia/Dhaka");
        assertThat(response.slotDurationMinutes()).isEqualTo(15);
        assertThat(response.slots()).hasSize(4);

        assertThat(response.slots().get(0).startTime()).isEqualTo("09:00");
        assertThat(response.slots().get(0).status()).isEqualTo(SlotStatus.PAST);
        assertThat(response.slots().get(0).selectable()).isFalse();

        assertThat(response.slots().get(1).startTime()).isEqualTo("09:15");
        assertThat(response.slots().get(1).status()).isEqualTo(SlotStatus.PAST);
        assertThat(response.slots().get(1).selectable()).isFalse();

        assertThat(response.slots().get(2).startTime()).isEqualTo("09:30");
        assertThat(response.slots().get(2).status()).isEqualTo(SlotStatus.BOOKED);
        assertThat(response.slots().get(2).selectable()).isFalse();

        assertThat(response.slots().get(3).startTime()).isEqualTo("09:45");
        assertThat(response.slots().get(3).status()).isEqualTo(SlotStatus.AVAILABLE);
        assertThat(response.slots().get(3).selectable()).isTrue();
    }

    @Test
    void rejectsPastDates() {
        DoctorScheduleClient scheduleClient = new StubScheduleClient(Optional.empty());
        BookedSlotReader bookedReader = (doctorId, date) -> List.of();
        var service = new DoctorAvailabilityService(scheduleClient, bookedReader, properties, fixedClock);

        assertThatThrownBy(() -> service.getAvailability(ACTIVE_DOCTOR_ID, LocalDate.of(2026, 11, 30)))
                .isInstanceOf(InvalidAvailabilityRequestException.class)
                .hasMessageContaining("past date");
    }

    @Test
    void returnsNoSlotsWhenDoctorIsInactiveOrUnapproved() {
        DoctorScheduleClient scheduleClient = new StubScheduleClient(Optional.of(new DoctorScheduleSnapshot(
                INACTIVE_DOCTOR_ID,
                "Dr. Pending",
                "Neurology",
                false,
                false,
                15,
                List.of(new ScheduleWindow(DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(10, 0), 15)))));
        BookedSlotReader bookedReader = (doctorId, date) -> List.of();
        var service = new DoctorAvailabilityService(scheduleClient, bookedReader, properties, fixedClock);

        DoctorAvailabilityResponse response = service.getAvailability(INACTIVE_DOCTOR_ID, LocalDate.of(2026, 12, 1));

        assertThat(response.active()).isFalse();
        assertThat(response.slots()).isEmpty();
        assertThat(response.message()).contains("unavailable");
    }

    @Test
    void throwsDoctorNotFoundWhenIdentityReturnsEmpty() {
        DoctorScheduleClient scheduleClient = new StubScheduleClient(Optional.empty());
        BookedSlotReader bookedReader = (doctorId, date) -> List.of();
        var service = new DoctorAvailabilityService(scheduleClient, bookedReader, properties, fixedClock);

        assertThatThrownBy(() -> service.getAvailability(ACTIVE_DOCTOR_ID, LocalDate.of(2026, 12, 2)))
                .isInstanceOf(DoctorNotFoundException.class);
    }

    @Test
    void returnsEmptySlotsWhenDoctorHasNoScheduleForRequestedDay() {
        DoctorScheduleClient scheduleClient = new StubScheduleClient(Optional.of(new DoctorScheduleSnapshot(
                ACTIVE_DOCTOR_ID,
                "Dr. Amina Rahman",
                "Cardiology",
                true,
                true,
                15,
                List.of(new ScheduleWindow(DayOfWeek.FRIDAY, LocalTime.of(9, 0), LocalTime.of(10, 0), 15)))));
        BookedSlotReader bookedReader = (doctorId, date) -> List.of();
        var service = new DoctorAvailabilityService(scheduleClient, bookedReader, properties, fixedClock);

        DoctorAvailabilityResponse response = service.getAvailability(ACTIVE_DOCTOR_ID, LocalDate.of(2026, 12, 2));

        assertThat(response.active()).isTrue();
        assertThat(response.slots()).isEmpty();
        assertThat(response.message()).contains("WEDNESDAY");
    }

    private record StubScheduleClient(Optional<DoctorScheduleSnapshot> snapshot) implements DoctorScheduleClient {
        @Override
        public Optional<DoctorScheduleSnapshot> fetchDoctorSchedule(UUID doctorId) {
            return snapshot;
        }

        @Override
        public List<SchedulableDoctorDto> listSchedulableDoctors() {
            return List.of();
        }
    }
}
