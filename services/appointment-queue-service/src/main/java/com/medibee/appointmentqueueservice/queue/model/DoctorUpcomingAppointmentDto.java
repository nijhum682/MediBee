package com.medibee.appointmentqueueservice.queue.model;

import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
import java.time.LocalDate;
import java.util.UUID;

public record DoctorUpcomingAppointmentDto(
        UUID appointmentId,
        String bookingReference,
        UUID doctorId,
        UUID patientId,
        LocalDate appointmentDate,
        String slotStart,
        String slotEnd,
        AppointmentStatus status,
        String reason,
        Integer serialNumber,
        String queueStatus) {
}
