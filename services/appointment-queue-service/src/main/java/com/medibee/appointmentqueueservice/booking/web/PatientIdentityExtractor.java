package com.medibee.appointmentqueueservice.booking.web;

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
 * Resolves caller identity and enforces RBAC using HS256 JWTs (and gateway headers in local dev).
 */
@Component
public class PatientIdentityExtractor {

    private static final Set<UserRole> CLINICAL_REFERENCE_ROLES =
            EnumSet.of(UserRole.DOCTOR, UserRole.ASSISTANT, UserRole.ADMIN, UserRole.SERVICE);

    private final JwtTokenVerifier jwtTokenVerifier;
    private final SecurityProperties securityProperties;

    public PatientIdentityExtractor(JwtTokenVerifier jwtTokenVerifier, SecurityProperties securityProperties) {
        this.jwtTokenVerifier = jwtTokenVerifier;
        this.securityProperties = securityProperties;
    }

    public UUID requirePatientId(String authorizationHeader, String rawPatientId, String rawRole) {
        CallerPrincipal principal = resolvePrincipal(authorizationHeader, rawPatientId, rawRole, true);
        if (principal.role() != UserRole.PATIENT) {
            throw new ForbiddenBookingException("Only authenticated patients may book or manage patient appointments");
        }
        return principal.userId();
    }

    public void authorizeReferenceAccess(
            UUID appointmentPatientId,
            String authorizationHeader,
            String rawPatientId,
            String rawRole) {

        CallerPrincipal principal = resolvePrincipal(authorizationHeader, rawPatientId, rawRole, false);
        if (principal == null) {
            // In local non-strict mode, allow internal service-to-service reference calls without auth headers.
            return;
        }
        if (CLINICAL_REFERENCE_ROLES.contains(principal.role())) {
            return;
        }
        if (principal.role() == UserRole.PATIENT && principal.userId().equals(appointmentPatientId)) {
            return;
        }
        throw new ForbiddenBookingException("You are not authorized to access this appointment reference");
    }

    private CallerPrincipal resolvePrincipal(
            String authorizationHeader,
            String rawPatientId,
            String rawRole,
            boolean requiredInLocalMode) {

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

        if (rawPatientId == null || rawPatientId.isBlank()) {
            if (requiredInLocalMode) {
                throw new UnauthorizedBookingException("Patient authentication is required");
            }
            if (rawRole == null || rawRole.isBlank()) {
                return null;
            }
        }

        UserRole role = UserRole.PATIENT;
        if (rawRole != null && !rawRole.isBlank()) {
            try {
                role = UserRole.parse(rawRole);
            } catch (IllegalArgumentException ex) {
                throw new ForbiddenBookingException("Unrecognized caller role");
            }
        }

        if (rawPatientId == null || rawPatientId.isBlank()) {
            if (CLINICAL_REFERENCE_ROLES.contains(role)) {
                return new CallerPrincipal(null, role);
            }
            throw new UnauthorizedBookingException("Patient authentication is required");
        }

        try {
            return new CallerPrincipal(UUID.fromString(rawPatientId.trim()), role);
        } catch (IllegalArgumentException ex) {
            throw new UnauthorizedBookingException("Invalid authenticated caller identifier");
        }
    }
}
