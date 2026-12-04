package com.medibee.webapp.appointments;

import com.medibee.webapp.auth.AuthenticatedUser;
import jakarta.servlet.http.HttpSession;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

/**
 * Resolves authenticated staff and doctor identities for check-in and queue management pages.
 */
@Component
public class StaffSessionHelper {

    public record StaffPrincipal(UUID staffId, String role, boolean demoSession) {
    }

    public static final String SESSION_STAFF_ID = "MEDIBEE_STAFF_ID";
    public static final String SESSION_STAFF_ROLE = "MEDIBEE_STAFF_ROLE";
    static final UUID LOCAL_DEMO_ASSISTANT_ID = UUID.fromString("44444444-4444-4444-8444-444444444401");

    private static final Set<String> CHECK_IN_ROLES = Set.of("ASSISTANT", "ADMIN");
    private static final Set<String> QUEUE_ROLES = Set.of("DOCTOR", "ASSISTANT", "ADMIN");

    private final boolean localDemoAuth;

    public StaffSessionHelper(@Value("${medibee.web.local-demo-auth:false}") boolean localDemoAuth) {
        this.localDemoAuth = localDemoAuth;
    }

    public Optional<StaffPrincipal> resolveStaff(Authentication authentication, HttpSession session) {
        return resolveWithAllowedRoles(authentication, session, CHECK_IN_ROLES);
    }

    public Optional<StaffPrincipal> resolveQueueOperator(Authentication authentication, HttpSession session) {
        return resolveWithAllowedRoles(authentication, session, QUEUE_ROLES);
    }

    private Optional<StaffPrincipal> resolveWithAllowedRoles(
            Authentication authentication,
            HttpSession session,
            Set<String> allowedRoles) {

        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return allowedRoles.contains(user.role())
                    ? Optional.of(new StaffPrincipal(user.id(), user.role(), false))
                    : Optional.empty();
        }
        if (authentication != null && authentication.isAuthenticated()) {
            Optional<UUID> id = tryParseUuid(authentication.getName());
            Optional<String> role = extractRole(authentication, allowedRoles);
            if (id.isPresent() && role.isPresent()) {
                return Optional.of(new StaffPrincipal(id.get(), role.get(), false));
            }
        }
        if (session != null) {
            Optional<UUID> id = tryParseUuid(String.valueOf(session.getAttribute(SESSION_STAFF_ID)));
            Object rawRole = session.getAttribute(SESSION_STAFF_ROLE);
            if (id.isPresent() && rawRole instanceof String roleStr) {
                String normalized = roleStr.trim().toUpperCase();
                if (allowedRoles.contains(normalized)) {
                    return Optional.of(new StaffPrincipal(id.get(), normalized, false));
                }
            }
        }
        if (localDemoAuth) {
            return Optional.of(new StaffPrincipal(LOCAL_DEMO_ASSISTANT_ID, "ASSISTANT", true));
        }
        return Optional.empty();
    }

    private Optional<String> extractRole(Authentication authentication, Set<String> allowedRoles) {
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            String raw = authority.getAuthority();
            if (raw == null) {
                continue;
            }
            String normalized = raw.startsWith("ROLE_") ? raw.substring(5).toUpperCase() : raw.toUpperCase();
            if (allowedRoles.contains(normalized)) {
                return Optional.of(normalized);
            }
        }
        return Optional.empty();
    }

    private Optional<UUID> tryParseUuid(String value) {
        if (value == null || value.isBlank() || "null".equals(value)) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(value.trim()));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
