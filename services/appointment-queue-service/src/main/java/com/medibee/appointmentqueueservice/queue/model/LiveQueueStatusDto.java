package com.medibee.appointmentqueueservice.queue.model;

import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Read-only live queue progress payload returned to the owning patient.
 */
public record LiveQueueStatusDto(
        UUID appointmentId,
        String bookingReference,
        UUID doctorId,
        String doctorName,
        String department,
        LocalDate date,
        String slotStart,
        String slotEnd,
        String timeZone,
        AppointmentStatus appointmentStatus,
        boolean queueActive,
        Integer ownSerial,
        String ownQueueStatus,
        Integer nowServingSerial,
        Integer peopleAhead,
        Integer estimatedWaitMinutes,
        String estimateLabel,
        String estimateNote,
        int pollingIntervalSeconds,
        Instant checkedAt) {
}
