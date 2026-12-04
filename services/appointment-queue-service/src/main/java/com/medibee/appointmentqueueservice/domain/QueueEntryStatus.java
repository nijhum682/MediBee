package com.medibee.appointmentqueueservice.domain;

/**
 * Lifecycle state of a patient's serial number inside a queue session.
 */
public enum QueueEntryStatus {
    WAITING,
    SERVING,
    SKIPPED,
    COMPLETED
}
