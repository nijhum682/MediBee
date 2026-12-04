package com.medibee.appointmentqueueservice.booking.model;

import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Non-clinical appointment ownership & status reference shared with patient-medical-service.
 */
public record AppointmentReferenceDto(
        UUID appointmentId,
        String bookingReference,
        UUID doctorId,
        UUID patientId,
        LocalDate date,
        String startTime,
        String endTime,
        String timeZone,
        AppointmentStatus status) {
}
