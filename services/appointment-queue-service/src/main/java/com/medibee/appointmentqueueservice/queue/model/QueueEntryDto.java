package com.medibee.appointmentqueueservice.queue.model;

import com.medibee.appointmentqueueservice.domain.QueueEntryStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * API representation of a patient's serial entry in a queue session.
 */
public record QueueEntryDto(
        UUID entryId,
        UUID sessionId,
        UUID appointmentId,
        String bookingReference,
        UUID doctorId,
        UUID patientId,
        int serialNumber,
        QueueEntryStatus status,
        String slotStart,
        String slotEnd,
        Instant calledAt,
        Instant completedAt) {
}
