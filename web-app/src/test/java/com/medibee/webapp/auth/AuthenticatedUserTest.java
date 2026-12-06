package com.medibee.webapp.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class AuthenticatedUserTest {

    @Test
    void dashboardPathMapsEachKnownRole() {
        assertEquals("/patient/dashboard", userWithRole("PATIENT").dashboardPath());
        assertEquals("/doctor/dashboard", userWithRole("DOCTOR").dashboardPath());
        assertEquals("/assistant/dashboard", userWithRole("ASSISTANT").dashboardPath());
        assertEquals("/admin/dashboard", userWithRole("ADMIN").dashboardPath());
    }

    @Test
    void dashboardPathFallsBackToRootForNullOrUnknownRole() {
        assertEquals("/", userWithRole(null).dashboardPath());
        assertEquals("/", userWithRole("GUEST").dashboardPath());
    }

    @Test
    void roleLabelFormatsKnownRoles() {
        assertEquals("Patient", userWithRole("PATIENT").roleLabel());
        assertEquals("Doctor", userWithRole("DOCTOR").roleLabel());
        assertEquals("Medical Assistant", userWithRole("ASSISTANT").roleLabel());
        assertEquals("Administrator", userWithRole("ADMIN").roleLabel());
    }

    @Test
    void roleLabelFallsBackForNullOrCustomRole() {
        assertEquals("User", userWithRole(null).roleLabel());
        assertEquals("SUPERVISOR", userWithRole("SUPERVISOR").roleLabel());
    }

    private AuthenticatedUser userWithRole(String role) {
        return new AuthenticatedUser(UUID.randomUUID(), "Test User", "test@medibee.local", role, "ACTIVE", "token");
    }
}
