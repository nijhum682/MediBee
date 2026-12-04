package com.medibee.appointmentqueueservice.availability.service;

/**
 * Thrown when identity-staff-service cannot be reached in non-demo environments.
 */
public class IdentityServiceUnavailableException extends RuntimeException {

    public IdentityServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
