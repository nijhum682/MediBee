package com.medibee.webapp.appointments;

import jakarta.servlet.http.HttpSession;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

/**
 * Resolves authenticated assistant or admin staff identity for check-in pages.
 */
@Component
public class StaffSessionHelper {

    public record StaffPrincipal(UUID staffId, String role, boolean demoSession) {
    }

    public static final String SESSION_STAFF_ID = "MEDIBEE_STAFF_ID";
    public static final String SESSION_STAFF_ROLE = "MEDIBEE_STAFF_ROLE";
    static final UUID LOCAL_DEMO_ASSISTANT_ID = UUID.fromString("44444444-4444-4444-8444-444444444401");

    private final boolean localDemoAuth;

    public StaffSessionHelper(@Value("${medibee.web.local-demo-auth:false}") boolean localDemoAuth) {
        this.localDemoAuth = localDemoAuth;
    }

    public Optional<StaffPrincipal> resolveStaff(Authentication authentication, HttpSession session) {
        if (authentication != null && authentication.isAuthenticated()) {
            Optional<UUID> id = tryParseUuid(authentication.getName());
            Optional<String> role = extractStaffRole(authentication);
            if (id.isPresent() && role.isPresent()) {
                return Optional.of(new StaffPrincipal(id.get(), role.get(), false));
            }
        }
        if (session != null) {
            Optional<UUID> id = tryParseUuid(String.valueOf(session.getAttribute(SESSION_STAFF_ID)));
            Object rawRole = session.getAttribute(SESSION_STAFF_ROLE);
            if (id.isPresent() && rawRole instanceof String roleStr && isAllowedRole(roleStr)) {
                return Optional.of(new StaffPrincipal(id.get(), roleStr.trim().toUpperCase(), false));
            }
        }
        if (localDemoAuth) {
            return Optional.of(new StaffPrincipal(LOCAL_DEMO_ASSISTANT_ID, "ASSISTANT", true));
        }
        return Optional.empty();
    }

    private Optional<String> extractStaffRole(Authentication authentication) {
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            String name = authority.getAuthority();
            if ("ROLE_ASSISTANT".equalsIgnoreCase(name) || "ASSISTANT".equalsIgnoreCase(name)) {
                return Optional.of("ASSISTANT");
            }
            if ("ROLE_ADMIN".equalsIgnoreCase(name) || "ADMIN".equalsIgnoreCase(name)) {
                return Optional.of("ADMIN");
            }
        }
        return Optional.empty();
    }

    private boolean isAllowedRole(String role) {
        return "ASSISTANT".equalsIgnoreCase(role.trim()) || "ADMIN".equalsIgnoreCase(role.trim());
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
