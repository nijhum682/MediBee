package com.medibee.appointmentqueueservice.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medibee.appointmentqueueservice.booking.service.UnauthorizedBookingException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

/**
 * Verifies HS256 JWT signatures, expiry timestamps, subject UUIDs, and role claims.
 */
@Component
public class JwtTokenVerifier {

    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();

    private final SecurityProperties properties;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public JwtTokenVerifier(SecurityProperties properties, ObjectMapper objectMapper, Clock clock) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public CallerPrincipal verify(String bearerToken) {
        if (bearerToken == null || bearerToken.isBlank()) {
            throw new UnauthorizedBookingException("Missing bearer token");
        }
        String[] parts = bearerToken.split("\\.");
        if (parts.length != 3) {
            throw new UnauthorizedBookingException("Malformed JWT");
        }

        byte[] headerBytes = decodeBase64Url(parts[0], "Malformed JWT header");
        byte[] payloadBytes = decodeBase64Url(parts[1], "Malformed JWT payload");
        byte[] actualSignature = decodeBase64Url(parts[2], "Malformed JWT signature");

        JsonNode header = parseJson(headerBytes, "Malformed JWT header");
        if (!"HS256".equals(header.path("alg").asText())) {
            throw new UnauthorizedBookingException("Unsupported JWT algorithm");
        }

        byte[] expectedSignature = signHmacSha256(parts[0] + "." + parts[1]);
        if (!MessageDigest.isEqual(expectedSignature, actualSignature)) {
            throw new UnauthorizedBookingException("Invalid JWT signature");
        }

        JsonNode claims = parseJson(payloadBytes, "Malformed JWT claims");
        if (!claims.has("exp") || !claims.get("exp").isNumber()) {
            throw new UnauthorizedBookingException("JWT expiry claim is required");
        }
        Instant expiry = Instant.ofEpochSecond(claims.get("exp").asLong());
        if (!expiry.isAfter(clock.instant())) {
            throw new UnauthorizedBookingException("JWT has expired");
        }

        String rawSub = claims.path("sub").asText(null);
        String rawRole = claims.path("role").asText(null);
        try {
            UUID userId = UUID.fromString(rawSub);
            UserRole role = UserRole.parse(rawRole);
            return new CallerPrincipal(userId, role);
        } catch (RuntimeException ex) {
            throw new UnauthorizedBookingException("JWT contains invalid subject or role claims");
        }
    }

    private byte[] decodeBase64Url(String segment, String errorMessage) {
        try {
            return URL_DECODER.decode(segment);
        } catch (IllegalArgumentException ex) {
            throw new UnauthorizedBookingException(errorMessage);
        }
    }

    private JsonNode parseJson(byte[] bytes, String errorMessage) {
        try {
            return objectMapper.readTree(bytes);
        } catch (Exception ex) {
            throw new UnauthorizedBookingException(errorMessage);
        }
    }

    private byte[] signHmacSha256(String signingInput) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec key = new SecretKeySpec(
                    properties.getJwtSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(key);
            return mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Unable to initialize HMAC-SHA256 verifier", ex);
        }
    }
}
