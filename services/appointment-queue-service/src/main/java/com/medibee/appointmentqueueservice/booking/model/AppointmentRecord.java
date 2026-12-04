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
        Instant cancelledAt,
        Instant checkedInAt,
        UUID checkedInBy) {

    public AppointmentRecord(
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
        this(id, bookingReference, doctorId, doctorName, department, patientId,
                appointmentDate, slotStart, slotEnd, timeZone, status, reason,
                cancellationReason, createdAt, cancelledAt, null, null);
    }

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
                now,
                checkedInAt,
                checkedInBy);
    }

    public AppointmentRecord checkIn(UUID staffId, Instant now) {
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
                AppointmentStatus.CHECKED_IN,
                reason,
                cancellationReason,
                createdAt,
                cancelledAt,
                now,
                staffId);
    }

    public AppointmentRecord assignSlot(LocalTime start, LocalTime end) {
        return new AppointmentRecord(id, bookingReference, doctorId, doctorName, department,
                patientId, appointmentDate, start, end, timeZone, AppointmentStatus.ACCEPTED,
                reason, cancellationReason, createdAt, cancelledAt, checkedInAt, checkedInBy);
    }

    public AppointmentRecord withStatus(AppointmentStatus newStatus) {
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
                newStatus,
                reason,
                cancellationReason,
                createdAt,
                cancelledAt,
                checkedInAt,
                checkedInBy);
    }
}
