package com.medibee.appointmentqueueservice.booking.service;

/**
 * Thrown when a protected booking endpoint lacks valid patient authentication.
 */
public class UnauthorizedBookingException extends RuntimeException {

    public UnauthorizedBookingException(String message) {
        super(message);
    }
}
