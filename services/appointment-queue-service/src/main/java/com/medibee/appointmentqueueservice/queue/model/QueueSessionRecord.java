package com.medibee.appointmentqueueservice.queue.model;

import com.medibee.appointmentqueueservice.domain.QueueSessionStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Internal snapshot of a doctor's daily queue session.
 */
public record QueueSessionRecord(
        UUID sessionId,
        UUID doctorId,
        LocalDate sessionDate,
        QueueSessionStatus status,
        int nextSerial,
        UUID createdBy,
        Instant createdAt) {
}
