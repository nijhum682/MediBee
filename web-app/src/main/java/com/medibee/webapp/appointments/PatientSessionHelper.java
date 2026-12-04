package com.medibee.webapp.appointments;

import com.medibee.webapp.auth.AuthenticatedUser;
import jakarta.servlet.http.HttpSession;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/**
 * Resolves the authenticated patient UUID from SecurityContext/session,
 * with a gated local demo fallback when running before Member 1's login-rbac lands.
 */
@Component
public class PatientSessionHelper {

    public static final String SESSION_PATIENT_ID = "MEDIBEE_PATIENT_ID";
    static final UUID LOCAL_DEMO_PATIENT_ID = UUID.fromString("22222222-2222-4222-8222-222222222201");

    private final boolean localDemoAuth;

    public PatientSessionHelper(@Value("${medibee.web.local-demo-auth:false}") boolean localDemoAuth) {
        this.localDemoAuth = localDemoAuth;
    }

    public Optional<UUID> resolvePatientId(Authentication authentication, HttpSession session) {
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return "PATIENT".equals(user.role()) ? Optional.of(user.id()) : Optional.empty();
        }
        if (authentication != null && authentication.isAuthenticated()) {
            Optional<UUID> fromAuth = tryParseUuid(authentication.getName());
            if (fromAuth.isPresent()) {
                return fromAuth;
            }
        }
        if (session != null) {
            Object raw = session.getAttribute(SESSION_PATIENT_ID);
            if (raw instanceof UUID uuid) {
                return Optional.of(uuid);
            }
            if (raw instanceof String text) {
                Optional<UUID> parsed = tryParseUuid(text);
                if (parsed.isPresent()) {
                    return parsed;
                }
            }
        }
        if (localDemoAuth) {
            return Optional.of(LOCAL_DEMO_PATIENT_ID);
        }
        return Optional.empty();
    }

    public boolean isLocalDemoAuthActive(Authentication authentication, HttpSession session) {
        if (authentication != null && authentication.isAuthenticated()
                && (authentication.getPrincipal() instanceof AuthenticatedUser
                    || tryParseUuid(authentication.getName()).isPresent())) {
            return false;
        }
        if (session != null && session.getAttribute(SESSION_PATIENT_ID) != null) {
            return false;
        }
        return localDemoAuth;
    }

    private Optional<UUID> tryParseUuid(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(value.trim()));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
