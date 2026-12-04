package com.medibee.appointmentqueueservice.availability.model;

import java.time.LocalTime;

/**
 * Time interval already occupied by a non-cancelled appointment.
 */
public record BookedSlot(LocalTime startTime, LocalTime endTime) {

    public boolean overlaps(LocalTime candidateStart, LocalTime candidateEnd) {
        return startTime.isBefore(candidateEnd) && endTime.isAfter(candidateStart);
    }
}
