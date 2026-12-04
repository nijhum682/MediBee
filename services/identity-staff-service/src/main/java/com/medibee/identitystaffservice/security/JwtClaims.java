package com.medibee.identitystaffservice.security;

import com.medibee.identitystaffservice.auth.AuthRole;
import com.medibee.identitystaffservice.auth.AuthStatus;
import java.time.Instant;
import java.util.UUID;

public record JwtClaims(
        UUID userId,
        String email,
        String fullName,
        AuthRole role,
        AuthStatus status,
        Instant expiresAt) {
}
