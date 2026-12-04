package com.medibee.appointmentqueueservice.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medibee.appointmentqueueservice.booking.service.UnauthorizedBookingException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

class JwtTokenVerifierTest {

    private static final String SECRET = "medibee-test-jwt-secret-key-minimum-32-bytes";
    private static final Instant NOW = Instant.parse("2026-12-01T06:00:00Z");

    private final SecurityProperties properties = new SecurityProperties();
    private final JwtTokenVerifier verifier;

    JwtTokenVerifierTest() {
        properties.setJwtSecret(SECRET);
        properties.setRequireJwt(true);
        this.verifier = new JwtTokenVerifier(properties, new ObjectMapper(), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void verifiesValidHs256Token() throws Exception {
        UUID userId = UUID.fromString("22222222-2222-4222-8222-222222222201");
        String token = signToken(userId.toString(), "PATIENT", NOW.plusSeconds(300).getEpochSecond(), SECRET);

        CallerPrincipal principal = verifier.verify(token);

        assertThat(principal.userId()).isEqualTo(userId);
        assertThat(principal.role()).isEqualTo(UserRole.PATIENT);
    }

    @Test
    void rejectsExpiredToken() throws Exception {
        String token = signToken(
                UUID.randomUUID().toString(),
                "PATIENT",
                NOW.minusSeconds(10).getEpochSecond(),
                SECRET);

        assertThatThrownBy(() -> verifier.verify(token))
                .isInstanceOf(UnauthorizedBookingException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void rejectsTamperedSignature() throws Exception {
        String token = signToken(
                UUID.randomUUID().toString(),
                "ADMIN",
                NOW.plusSeconds(300).getEpochSecond(),
                "wrong-secret-key-that-does-not-match-32-bytes");

        assertThatThrownBy(() -> verifier.verify(token))
                .isInstanceOf(UnauthorizedBookingException.class)
                .hasMessageContaining("Invalid JWT signature");
    }

    static String signToken(String subject, String role, long expEpochSeconds, String secret) throws Exception {
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        String header = encoder.encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String payloadJson = String.format("{\"sub\":\"%s\",\"role\":\"%s\",\"exp\":%d}", subject, role, expEpochSeconds);
        String payload = encoder.encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
        String signingInput = header + "." + payload;

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String sig = encoder.encodeToString(mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8)));
        return signingInput + "." + sig;
    }
}
