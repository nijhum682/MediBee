package com.medibee.appointmentqueueservice.booking.model;

import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Patient-facing appointment summary returned on booking, cancellation, and history endpoints.
 */
public record AppointmentSummaryDto(
        UUID appointmentId,
        String bookingReference,
        UUID doctorId,
        String doctorName,
        String department,
        UUID patientId,
        LocalDate date,
        String startTime,
        String endTime,
        String timeZone,
        AppointmentStatus status,
        String reason,
        String cancellationReason,
        Instant createdAt) {
}
