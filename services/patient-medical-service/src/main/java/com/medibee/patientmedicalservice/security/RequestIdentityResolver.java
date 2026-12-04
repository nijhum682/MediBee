package com.medibee.patientmedicalservice.security;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medibee.patientmedicalservice.patient.MedicalExceptions.UnauthorizedException;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Extracts and validates the caller's identity from a Bearer JWT or trusted gateway headers.
 */
@Component
public class RequestIdentityResolver {

    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_USER_ROLE = "X-User-Role";

    private final ObjectMapper objectMapper;
    private final String jwtSecret;
    private final boolean allowHeaderIdentity;

    public RequestIdentityResolver(
            ObjectMapper objectMapper,
            @Value("${medibee.security.jwt-secret:}") String jwtSecret,
            @Value("${medibee.security.allow-header-identity:true}") boolean allowHeaderIdentity) {
        this.objectMapper = objectMapper;
        this.jwtSecret = jwtSecret == null ? "" : jwtSecret.trim();
        this.allowHeaderIdentity = allowHeaderIdentity;
    }

    public AuthenticatedUser resolve(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return parseAndVerifyJwt(authHeader.substring(7).trim());
        }

        if (allowHeaderIdentity) {
            String userIdRaw = request.getHeader(HEADER_USER_ID);
            String role = request.getHeader(HEADER_USER_ROLE);
            if (userIdRaw != null && !userIdRaw.isBlank() && role != null && !role.isBlank()) {
                return new AuthenticatedUser(parseUuid(userIdRaw), role.trim().toUpperCase());
            }
        }

        throw new UnauthorizedException("Authentication required");
    }

    private AuthenticatedUser parseAndVerifyJwt(String token) {
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw new UnauthorizedException("Invalid JWT format");
        }
        if (!jwtSecret.isEmpty()) {
            verifyHmacSignature(parts[0], parts[1], parts[2]);
        }
        try {
            byte[] payloadBytes = Base64.getUrlDecoder().decode(parts[1]);
            Map<String, Object> claims = objectMapper.readValue(payloadBytes, new TypeReference<>() {});
            Object expObj = claims.get("exp");
            if (expObj instanceof Number expNum) {
                if (Instant.now().getEpochSecond() >= expNum.longValue()) {
                    throw new UnauthorizedException("JWT token expired");
                }
            }
            Object sub = claims.get("sub");
            Object role = claims.get("role");
            if (sub == null || role == null || role.toString().isBlank()) {
                throw new UnauthorizedException("JWT missing required claims");
            }
            return new AuthenticatedUser(parseUuid(sub.toString()), role.toString().trim().toUpperCase());
        } catch (UnauthorizedException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new UnauthorizedException("Invalid JWT payload");
        }
    }

    private void verifyHmacSignature(String headerB64, String payloadB64, String signatureB64) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(jwtSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expected = mac.doFinal((headerB64 + "." + payloadB64).getBytes(StandardCharsets.UTF_8));
            byte[] actual = Base64.getUrlDecoder().decode(signatureB64);
            if (!MessageDigest.isEqual(expected, actual)) {
                throw new UnauthorizedException("Invalid JWT signature");
            }
        } catch (UnauthorizedException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new UnauthorizedException("Failed to verify JWT signature");
        }
    }

    private UUID parseUuid(String raw) {
        try {
            return UUID.fromString(raw.trim());
        } catch (IllegalArgumentException ex) {
            throw new UnauthorizedException("Invalid user identifier");
        }
    }
}
