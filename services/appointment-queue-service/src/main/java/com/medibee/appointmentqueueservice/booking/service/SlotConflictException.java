package com.medibee.appointmentqueueservice.booking.service;

/**
 * Thrown when a slot is already booked or an appointment cannot transition state.
 */
public class SlotConflictException extends RuntimeException {

    public SlotConflictException(String message) {
        super(message);
    }
}
