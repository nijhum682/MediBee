package com.medibee.appointmentqueueservice.security;

import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * Thread-safe Singleton + Flyweight cache for immutable role {@link SimpleGrantedAuthority} instances.
 */
public final class RoleAuthorityFlyweight {

    private static final RoleAuthorityFlyweight INSTANCE = new RoleAuthorityFlyweight();

    private final ConcurrentMap<String, SimpleGrantedAuthority> cache = new ConcurrentHashMap<>();

    private RoleAuthorityFlyweight() {
    }

    public static RoleAuthorityFlyweight getInstance() {
        return INSTANCE;
    }

    public SimpleGrantedAuthority forRole(String roleName) {
        if (roleName == null || roleName.isBlank()) {
            throw new IllegalArgumentException("Role name must not be blank.");
        }
        String normalized = roleName.trim().toUpperCase(Locale.ROOT);
        String authority = normalized.startsWith("ROLE_") ? normalized : "ROLE_" + normalized;
        return cache.computeIfAbsent(authority, SimpleGrantedAuthority::new);
    }
}
