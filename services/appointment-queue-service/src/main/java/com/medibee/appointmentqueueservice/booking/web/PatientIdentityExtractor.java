package com.medibee.appointmentqueueservice.booking.web;

import com.medibee.appointmentqueueservice.booking.service.ForbiddenBookingException;
import com.medibee.appointmentqueueservice.booking.service.UnauthorizedBookingException;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Extracts and validates the authenticated patient identity and role from gateway-forwarded headers.
 */
@Component
public class PatientIdentityExtractor {

    public UUID requirePatientId(String rawPatientId, String rawRole) {
        if (rawPatientId == null || rawPatientId.isBlank()) {
            throw new UnauthorizedBookingException("Patient authentication is required");
        }
        if (rawRole != null && !rawRole.isBlank() && !"PATIENT".equalsIgnoreCase(rawRole.trim())) {
            throw new ForbiddenBookingException("Only authenticated patients may book or manage patient appointments");
        }
        try {
            return UUID.fromString(rawPatientId.trim());
        } catch (IllegalArgumentException ex) {
            throw new UnauthorizedBookingException("Invalid authenticated patient identifier");
        }
    }
}
