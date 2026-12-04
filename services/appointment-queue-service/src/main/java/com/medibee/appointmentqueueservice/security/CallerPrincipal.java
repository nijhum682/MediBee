package com.medibee.appointmentqueueservice.security;

import java.util.UUID;

/**
 * Authenticated caller identity resolved from a verified JWT or gateway context.
 */
public record CallerPrincipal(UUID userId, UserRole role) {
}
