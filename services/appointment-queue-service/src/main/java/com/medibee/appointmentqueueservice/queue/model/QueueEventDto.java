package com.medibee.appointmentqueueservice.queue.model;

import com.medibee.appointmentqueueservice.domain.QueueEventType;
import java.time.Instant;
import java.util.UUID;

/**
 * Auditable queue transition event recorded for every session/serial state change.
 */
public record QueueEventDto(
        UUID eventId,
        UUID sessionId,
        UUID entryId,
        UUID appointmentId,
        Integer serialNumber,
        QueueEventType eventType,
        UUID actorId,
        String actorRole,
        String details,
        Instant occurredAt) {
}
