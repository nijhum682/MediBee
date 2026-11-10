package com.medibee.appointmentqueueservice.booking.model;

import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Internal booking domain record persisted by AppointmentStore adapters.
 */
public record AppointmentRecord(
        UUID id,
        String bookingReference,
        UUID doctorId,
        String doctorName,
        String department,
        UUID patientId,
        LocalDate appointmentDate,
        LocalTime slotStart,
        LocalTime slotEnd,
        String timeZone,
        AppointmentStatus status,
        String reason,
        String cancellationReason,
        Instant createdAt,
        Instant cancelledAt) {

    public AppointmentRecord cancel(String reasonText, Instant now) {
        return new AppointmentRecord(
                id,
                bookingReference,
                doctorId,
                doctorName,
                department,
                patientId,
                appointmentDate,
                slotStart,
                slotEnd,
                timeZone,
                AppointmentStatus.CANCELLED,
                reason,
                reasonText,
                createdAt,
                now);
    }
}
