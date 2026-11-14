package com.medibee.appointmentqueueservice.availability.model;

import java.time.DayOfWeek;
import java.time.LocalTime;

/**
 * Weekly schedule window published by identity-staff-service for a doctor.
 */
public record ScheduleWindow(
        DayOfWeek dayOfWeek,
        LocalTime startTime,
        LocalTime endTime,
        Integer slotDurationMinutes,
        Integer bufferMinutes) {

    public ScheduleWindow(
            DayOfWeek dayOfWeek,
            LocalTime startTime,
            LocalTime endTime,
            Integer slotDurationMinutes) {
        this(dayOfWeek, startTime, endTime, slotDurationMinutes, 0);
    }
}
