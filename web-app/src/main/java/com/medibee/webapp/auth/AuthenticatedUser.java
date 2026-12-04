package com.medibee.webapp.auth;

import java.io.Serializable;
import java.util.UUID;

public record AuthenticatedUser(
        UUID id,
        String fullName,
        String email,
        String role,
        String status,
        String accessToken) implements Serializable {

    public String dashboardPath() {
        if (role == null) {
            return "/";
        }
        return switch (role) {
            case "PATIENT" -> "/patient/dashboard";
            case "DOCTOR" -> "/doctor/dashboard";
            case "ASSISTANT" -> "/assistant/dashboard";
            case "ADMIN" -> "/admin/dashboard";
            default -> "/";
        };
    }

    public String roleLabel() {
        if (role == null) {
            return "User";
        }
        return switch (role) {
            case "PATIENT" -> "Patient";
            case "DOCTOR" -> "Doctor";
            case "ASSISTANT" -> "Medical Assistant";
            case "ADMIN" -> "Administrator";
            default -> role;
        };
    }
}
