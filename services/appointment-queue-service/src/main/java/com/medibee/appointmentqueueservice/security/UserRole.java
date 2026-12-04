package com.medibee.appointmentqueueservice.security;

/**
 * Application roles recognized by appointment-queue-service RBAC.
 */
public enum UserRole {
    PATIENT,
    DOCTOR,
    ASSISTANT,
    ADMIN,
    SERVICE;

    public static UserRole parse(String rawRole) {
        if (rawRole == null || rawRole.isBlank()) {
            throw new IllegalArgumentException("Missing user role");
        }
        return UserRole.valueOf(rawRole.trim().toUpperCase());
    }
}
