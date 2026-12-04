package com.medibee.appointmentqueueservice.availability.model;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Response payload returned by the doctor availability endpoint.
 */
public record DoctorAvailabilityResponse(
        UUID doctorId,
        String doctorName,
        String department,
        boolean active,
        LocalDate date,
        String timeZone,
        int slotDurationMinutes,
        String message,
        List<TimeSlotDto> slots) {
}
