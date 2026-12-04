package com.medibee.appointmentqueueservice.checkin.model;

import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Appointment view returned by check-in search and check-in confirmation endpoints.
 */
public record CheckInAppointmentDto(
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
        Instant checkedInAt,
        UUID checkedInBy) {
}
