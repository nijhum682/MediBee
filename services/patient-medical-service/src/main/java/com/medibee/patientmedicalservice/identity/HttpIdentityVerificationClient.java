package com.medibee.patientmedicalservice.identity;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * HTTP client for validating identity user IDs via identity-staff-service.
 * When remote verification is disabled (e.g., local bootstrap before Member 1's user lookup API is live),
 * it returns a local active-patient summary for any valid non-null UUID.
 */
@Component
public class HttpIdentityVerificationClient implements IdentityVerificationClient {

    private final RestClient restClient;
    private final boolean verifyRemote;

    public HttpIdentityVerificationClient(
            @Value("${medibee.identity.base-url:http://localhost:8081}") String identityBaseUrl,
            @Value("${medibee.identity.verify-remote:false}") boolean verifyRemote) {
        var factory = new JdkClientHttpRequestFactory(
                java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.restClient = RestClient.builder().baseUrl(identityBaseUrl).requestFactory(factory).build();
        this.verifyRemote = verifyRemote;
    }

    @Override
    public boolean verifyPatientIdentity(UUID identityUserId) {
        return fetchPatientIdentity(identityUserId).isPresent();
    }

    @Override
    public Optional<IdentityUserSummary> fetchPatientIdentity(UUID identityUserId) {
        if (identityUserId == null) {
            return Optional.empty();
        }
        if (!verifyRemote) {
            return Optional.of(new IdentityUserSummary(identityUserId, "MediBee Patient", "PATIENT", "ACTIVE"));
        }
        try {
            Map<?, ?> response = restClient.get()
                    .uri("/api/v1/identity/users/{id}", identityUserId)
                    .retrieve()
                    .body(Map.class);
            if (response == null) {
                return Optional.empty();
            }
            String role = response.get("role") == null ? "PATIENT" : response.get("role").toString();
            String status = response.get("status") == null ? "ACTIVE" : response.get("status").toString();
            if (!"PATIENT".equalsIgnoreCase(role) || !"ACTIVE".equalsIgnoreCase(status)) {
                return Optional.empty();
            }
            Object rawName = response.get("fullName") != null ? response.get("fullName") : response.get("name");
            String fullName = (rawName == null || rawName.toString().isBlank())
                    ? "MediBee Patient"
                    : rawName.toString().trim();
            return Optional.of(new IdentityUserSummary(identityUserId, fullName, role, status));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }
}
