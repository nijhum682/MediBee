package com.medibee.appointmentqueueservice.booking.service;

/**
 * Thrown when the caller's role or resource ownership does not permit the action.
 */
public class ForbiddenBookingException extends RuntimeException {

    public ForbiddenBookingException(String message) {
        super(message);
    }
}
