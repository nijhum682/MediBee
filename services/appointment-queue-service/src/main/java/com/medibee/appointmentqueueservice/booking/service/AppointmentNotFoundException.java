package com.medibee.appointmentqueueservice.booking.service;

/**
 * Thrown when an appointment UUID does not exist.
 */
public class AppointmentNotFoundException extends RuntimeException {

    public AppointmentNotFoundException(String message) {
        super(message);
    }
}
