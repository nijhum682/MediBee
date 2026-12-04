package com.medibee.appointmentqueueservice.domain;

/**
 * Auditable event categories recorded for queue state changes.
 */
public enum QueueEventType {
    SESSION_CREATED,
    SERIAL_ISSUED,
    CALLED_NEXT,
    SKIPPED,
    COMPLETED
}
