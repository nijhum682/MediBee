package com.medibee.appointmentqueueservice.availability.model;

/**
 * Availability state of an individual time slot.
 */
public enum SlotStatus {
    AVAILABLE,
    BOOKED,
    PAST,
    UNAVAILABLE
}
