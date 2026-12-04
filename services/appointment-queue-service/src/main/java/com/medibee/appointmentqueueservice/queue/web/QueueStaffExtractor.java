package com.medibee.appointmentqueueservice.queue.web;

import com.medibee.appointmentqueueservice.booking.service.ForbiddenBookingException;
import com.medibee.appointmentqueueservice.booking.service.UnauthorizedBookingException;
import com.medibee.appointmentqueueservice.security.CallerPrincipal;
import com.medibee.appointmentqueueservice.security.JwtTokenVerifier;
import com.medibee.appointmentqueueservice.security.SecurityProperties;
import com.medibee.appointmentqueueservice.security.UserRole;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Extracts and validates DOCTOR, ASSISTANT, or ADMIN identity for serial queue management.
 */
@Component
public class QueueStaffExtractor {

    private static final Set<UserRole> ALLOWED_QUEUE_ROLES =
            EnumSet.of(UserRole.DOCTOR, UserRole.ASSISTANT, UserRole.ADMIN);

    private final JwtTokenVerifier jwtTokenVerifier;
    private final SecurityProperties securityProperties;

    public QueueStaffExtractor(JwtTokenVerifier jwtTokenVerifier, SecurityProperties securityProperties) {
        this.jwtTokenVerifier = jwtTokenVerifier;
        this.securityProperties = securityProperties;
    }

    public CallerPrincipal requireQueueOperator(String authorizationHeader, String rawStaffId, String rawRole) {
        CallerPrincipal principal = resolvePrincipal(authorizationHeader, rawStaffId, rawRole);
        if (!ALLOWED_QUEUE_ROLES.contains(principal.role())) {
            throw new ForbiddenBookingException("Only doctors, assigned assistants, or admins may manage the queue");
        }
        return principal;
    }

    private CallerPrincipal resolvePrincipal(String authorizationHeader, String rawStaffId, String rawRole) {
        if (authorizationHeader != null && !authorizationHeader.isBlank()) {
            String trimmed = authorizationHeader.trim();
            if (!trimmed.regionMatches(true, 0, "Bearer ", 0, 7)) {
                throw new UnauthorizedBookingException("Authorization header must use Bearer scheme");
            }
            return jwtTokenVerifier.verify(trimmed.substring(7).trim());
        }

        if (securityProperties.isRequireJwt()) {
            throw new UnauthorizedBookingException("Bearer JWT authentication is required");
        }

        if (rawStaffId == null || rawStaffId.isBlank() || rawRole == null || rawRole.isBlank()) {
            throw new UnauthorizedBookingException("Staff or doctor authentication is required");
        }

        UserRole role;
        try {
            role = UserRole.parse(rawRole);
        } catch (IllegalArgumentException ex) {
            throw new ForbiddenBookingException("Unrecognized caller role");
        }

        try {
            return new CallerPrincipal(UUID.fromString(rawStaffId.trim()), role);
        } catch (IllegalArgumentException ex) {
            throw new UnauthorizedBookingException("Invalid authenticated operator identifier");
        }
    }
}
