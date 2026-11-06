package com.medibee.appointmentqueueservice.availability.model;

import java.util.UUID;

/**
 * Summary of an approved active doctor exposed for slot selection.
 */
public record SchedulableDoctorDto(
        UUID doctorId,
        String doctorName,
        String department,
        boolean active,
        int slotDurationMinutes) {
}
