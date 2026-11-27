package com.medibee.identitystaffservice.auth;

import java.util.UUID;

public record AccountSummary(
        UUID id,
        String fullName,
        String email,
        AuthRole role,
        AuthStatus status) {
}
