package com.medibee.appointmentqueueservice.availability.service;

/**
 * Thrown when a doctor schedule cannot be resolved for the requested doctor UUID.
 */
public class DoctorNotFoundException extends RuntimeException {

    public DoctorNotFoundException(String message) {
        super(message);
    }
}
