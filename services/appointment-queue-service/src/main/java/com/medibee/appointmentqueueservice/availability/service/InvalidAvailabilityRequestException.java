package com.medibee.appointmentqueueservice.availability.service;

/**
 * Thrown when availability query parameters violate agreed scheduling constraints.
 */
public class InvalidAvailabilityRequestException extends RuntimeException {

    public InvalidAvailabilityRequestException(String message) {
        super(message);
    }
}
