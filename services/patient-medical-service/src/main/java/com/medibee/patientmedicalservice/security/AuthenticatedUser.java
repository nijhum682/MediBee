package com.medibee.patientmedicalservice.security;

import java.util.UUID;

/**
 * Authenticated caller identity resolved from the request context.
 */
public record AuthenticatedUser(UUID userId, String role) {

    public boolean isPatient() {
        return "PATIENT".equalsIgnoreCase(role);
    }

    public boolean isDoctor() {
        return "DOCTOR".equalsIgnoreCase(role);
    }

    public boolean isAssistant() {
        return "ASSISTANT".equalsIgnoreCase(role);
    }

    public boolean isAdmin() {
        return "ADMIN".equalsIgnoreCase(role);
    }
}
