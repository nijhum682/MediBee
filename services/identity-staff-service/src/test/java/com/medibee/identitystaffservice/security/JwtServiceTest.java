package com.medibee.identitystaffservice.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medibee.identitystaffservice.auth.AuthRole;
import com.medibee.identitystaffservice.auth.AuthStatus;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRET = "medibee-unit-test-jwt-signing-key-32-bytes!";
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void constructorRejectsShortSecret() {
        assertThrows(IllegalArgumentException.class, () -> new JwtService("too-short", 3600, objectMapper));
    }

    @Test
    void issueTokenAndParseAndValidateRoundTripsClaims() {
        JwtService jwtService = new JwtService(SECRET, 3600, objectMapper);
        UUID userId = UUID.randomUUID();

        String token = jwtService.issueToken(userId, "admin@medibee.local", "Farhana Kabir", AuthRole.ADMIN, AuthStatus.ACTIVE);
        JwtClaims claims = jwtService.parseAndValidate(token);

        assertEquals(userId, claims.userId());
        assertEquals("admin@medibee.local", claims.email());
        assertEquals("Farhana Kabir", claims.fullName());
        assertEquals(AuthRole.ADMIN, claims.role());
        assertEquals(AuthStatus.ACTIVE, claims.status());
        assertTrue(claims.expiresAt().isAfter(Instant.now()));
    }

    @Test
    void parseAndValidateRejectsBlankToken() {
        JwtService jwtService = new JwtService(SECRET, 3600, objectMapper);
        assertThrows(IllegalArgumentException.class, () -> jwtService.parseAndValidate("  "));
        assertThrows(IllegalArgumentException.class, () -> jwtService.parseAndValidate(null));
    }

    @Test
    void parseAndValidateRejectsMalformedToken() {
        JwtService jwtService = new JwtService(SECRET, 3600, objectMapper);
        assertThrows(IllegalArgumentException.class, () -> jwtService.parseAndValidate("only.two"));
    }

    @Test
    void parseAndValidateRejectsTamperedSignature() {
        JwtService jwtService = new JwtService(SECRET, 3600, objectMapper);
        String token = jwtService.issueToken(UUID.randomUUID(), "doc@medibee.local", "Doc", AuthRole.DOCTOR, AuthStatus.ACTIVE);
        String tampered = token.substring(0, token.lastIndexOf('.') + 1) + "tamperedSig";

        assertThrows(IllegalArgumentException.class, () -> jwtService.parseAndValidate(tampered));
    }

    @Test
    void parseAndValidateRejectsExpiredToken() {
        JwtService jwtService = new JwtService(SECRET, -60, objectMapper);
        String expired = jwtService.issueToken(UUID.randomUUID(), "doc@medibee.local", "Doc", AuthRole.DOCTOR, AuthStatus.ACTIVE);

        assertThrows(IllegalArgumentException.class, () -> jwtService.parseAndValidate(expired));
    }

    @Test
    void parseAndValidateRejectsDifferentSecret() {
        JwtService issuer = new JwtService(SECRET, 3600, objectMapper);
        JwtService verifier = new JwtService("another-32-byte-secret-key-for-testing!", 3600, objectMapper);
        String token = issuer.issueToken(UUID.randomUUID(), "doc@medibee.local", "Doc", AuthRole.DOCTOR, AuthStatus.ACTIVE);

        assertThrows(IllegalArgumentException.class, () -> verifier.parseAndValidate(token));
    }

    @Test
    void parseAndValidateRejectsInvalidBase64Signature() {
        JwtService jwtService = new JwtService(SECRET, 3600, objectMapper);
        String fakeHeader = Base64.getUrlEncoder().withoutPadding().encodeToString("{\"alg\":\"HS256\"}".getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class, () -> jwtService.parseAndValidate(fakeHeader + ".e30.!!!"));
    }
}
