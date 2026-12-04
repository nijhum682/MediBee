package com.medibee.appointmentqueueservice.availability.service;

import com.medibee.appointmentqueueservice.availability.model.BookedSlot;
import com.medibee.appointmentqueueservice.availability.model.DoctorAvailabilityResponse;
import com.medibee.appointmentqueueservice.availability.model.DoctorScheduleSnapshot;
import com.medibee.appointmentqueueservice.availability.model.SchedulableDoctorDto;
import com.medibee.appointmentqueueservice.availability.model.ScheduleWindow;
import com.medibee.appointmentqueueservice.availability.model.SlotStatus;
import com.medibee.appointmentqueueservice.availability.model.TimeSlotDto;
import com.medibee.appointmentqueueservice.availability.port.BookedSlotReader;
import com.medibee.appointmentqueueservice.availability.port.DoctorScheduleClient;
import com.medibee.appointmentqueueservice.availability.strategy.BufferedSlotStrategy;
import com.medibee.appointmentqueueservice.availability.strategy.FixedIntervalSlotStrategy;
import com.medibee.appointmentqueueservice.availability.strategy.SlotAllocationStrategy;
import com.medibee.appointmentqueueservice.availability.strategy.SlotAllocationStrategy.SlotInterval;
import com.medibee.appointmentqueueservice.availability.strategy.SlotAllocationStrategyResolver;
import com.medibee.appointmentqueueservice.config.AppointmentProperties;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Combines published doctor schedules with existing bookings to produce selectable slots.
 */
@Service
public class DoctorAvailabilityService {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private final DoctorScheduleClient scheduleClient;
    private final BookedSlotReader bookedSlotReader;
    private final AppointmentProperties properties;
    private final Clock hospitalClock;
    private final SlotAllocationStrategyResolver strategyResolver;

    public DoctorAvailabilityService(
            DoctorScheduleClient scheduleClient,
            BookedSlotReader bookedSlotReader,
            AppointmentProperties properties,
            Clock hospitalClock) {
        this(scheduleClient, bookedSlotReader, properties, hospitalClock,
                new SlotAllocationStrategyResolver(List.of(
                        new BufferedSlotStrategy(),
                        new FixedIntervalSlotStrategy())));
    }

    @Autowired
    public DoctorAvailabilityService(
            DoctorScheduleClient scheduleClient,
            BookedSlotReader bookedSlotReader,
            AppointmentProperties properties,
            Clock hospitalClock,
            SlotAllocationStrategyResolver strategyResolver) {
        this.scheduleClient = scheduleClient;
        this.bookedSlotReader = bookedSlotReader;
        this.properties = properties;
        this.hospitalClock = hospitalClock;
        this.strategyResolver = strategyResolver;
    }

    public List<SchedulableDoctorDto> listSchedulableDoctors() {
        return scheduleClient.listSchedulableDoctors();
    }

    public DoctorAvailabilityResponse getAvailability(UUID doctorId, LocalDate requestedDate) {
        ZoneId zoneId = ZoneId.of(properties.getZoneId());
        ZonedDateTime now = ZonedDateTime.now(hospitalClock).withZoneSameInstant(zoneId);
        LocalDate targetDate = requestedDate != null ? requestedDate : now.toLocalDate();

        validateTargetDate(targetDate, now.toLocalDate());

        DoctorScheduleSnapshot snapshot = scheduleClient.fetchDoctorSchedule(doctorId)
                .orElseThrow(() -> new DoctorNotFoundException("Doctor not found: " + doctorId));

        int baseDuration = resolveDuration(snapshot.slotDurationMinutes(), properties.getDefaultSlotMinutes());

        if (!snapshot.isEligibleForBooking()) {
            return new DoctorAvailabilityResponse(
                    snapshot.doctorId(),
                    snapshot.doctorName(),
                    snapshot.department(),
                    false,
                    targetDate,
                    zoneId.getId(),
                    baseDuration,
                    "Doctor is currently unavailable for appointments",
                    List.of());
        }

        List<ScheduleWindow> dayWindows = (snapshot.windows() == null ? List.<ScheduleWindow>of() : snapshot.windows())
                .stream()
                .filter(window -> window.dayOfWeek() == targetDate.getDayOfWeek())
                .sorted(Comparator.comparing(ScheduleWindow::startTime))
                .toList();

        if (dayWindows.isEmpty()) {
            return new DoctorAvailabilityResponse(
                    snapshot.doctorId(),
                    snapshot.doctorName(),
                    snapshot.department(),
                    true,
                    targetDate,
                    zoneId.getId(),
                    baseDuration,
                    "No schedule published for " + targetDate.getDayOfWeek(),
                    List.of());
        }

        List<BookedSlot> bookedSlots = bookedSlotReader.findBookedSlots(doctorId, targetDate);
        List<TimeSlotDto> slots = buildSlots(dayWindows, bookedSlots, targetDate, zoneId, now, baseDuration);

        String message = slots.stream().noneMatch(TimeSlotDto::selectable)
                ? "No selectable slots remain for the selected date"
                : null;

        return new DoctorAvailabilityResponse(
                snapshot.doctorId(),
                snapshot.doctorName(),
                snapshot.department(),
                true,
                targetDate,
                zoneId.getId(),
                baseDuration,
                message,
                slots);
    }

    private void validateTargetDate(LocalDate targetDate, LocalDate today) {
        if (targetDate.isBefore(today)) {
            throw new InvalidAvailabilityRequestException(
                    "Availability cannot be requested for a past date: " + targetDate);
        }
        LocalDate maxDate = today.plusDays(properties.getMaxAdvanceDays());
        if (targetDate.isAfter(maxDate)) {
            throw new InvalidAvailabilityRequestException(
                    "Availability cannot be requested beyond " + properties.getMaxAdvanceDays() + " days ahead");
        }
    }

    private List<TimeSlotDto> buildSlots(
            List<ScheduleWindow> windows,
            List<BookedSlot> bookedSlots,
            LocalDate date,
            ZoneId zoneId,
            ZonedDateTime now,
            int fallbackDuration) {

        var slotMap = new LinkedHashMap<LocalTime, TimeSlotDto>();

        for (ScheduleWindow window : windows) {
            if (window.startTime() == null || window.endTime() == null
                    || !window.endTime().isAfter(window.startTime())) {
                continue;
            }
            int duration = resolveDuration(window.slotDurationMinutes(), fallbackDuration);
            SlotAllocationStrategy strategy = strategyResolver.resolve(window);
            for (SlotInterval interval : strategy.allocate(window, duration)) {
                TimeSlotDto slot = toTimeSlot(
                        date, interval.startTime(), interval.endTime(), zoneId, now, bookedSlots);
                slotMap.putIfAbsent(interval.startTime(), slot);
            }
        }

        return slotMap.values().stream()
                .sorted(Comparator.comparing(TimeSlotDto::startTime))
                .toList();
    }

    private TimeSlotDto toTimeSlot(
            LocalDate date,
            LocalTime start,
            LocalTime end,
            ZoneId zoneId,
            ZonedDateTime now,
            List<BookedSlot> bookedSlots) {

        ZonedDateTime startZoned = ZonedDateTime.of(date, start, zoneId);
        ZonedDateTime endZoned = ZonedDateTime.of(date, end, zoneId);

        boolean isBooked = bookedSlots.stream().anyMatch(booked -> booked.overlaps(start, end));
        boolean isPast = !startZoned.isAfter(now);

        SlotStatus status;
        if (isBooked) {
            status = SlotStatus.BOOKED;
        } else if (isPast) {
            status = SlotStatus.PAST;
        } else {
            status = SlotStatus.AVAILABLE;
        }

        return new TimeSlotDto(
                start.format(TIME_FORMAT),
                end.format(TIME_FORMAT),
                startZoned.toOffsetDateTime(),
                endZoned.toOffsetDateTime(),
                status,
                status == SlotStatus.AVAILABLE);
    }

    private int resolveDuration(Integer candidate, int fallback) {
        if (candidate != null && candidate > 0) {
            return candidate;
        }
        return Math.max(fallback, 5);
    }
}
