package com.medibee.appointmentqueueservice.checkin.adapter;

import com.medibee.appointmentqueueservice.availability.service.IdentityServiceUnavailableException;
import com.medibee.appointmentqueueservice.checkin.model.AssistantAssignmentSnapshot;
import com.medibee.appointmentqueueservice.checkin.port.DoctorAssignmentClient;
import com.medibee.appointmentqueueservice.config.AppointmentProperties;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * HTTP client adapter calling identity-staff-service for 1-to-1 doctor-assistant assignment lookup.
 */
@Component
public class IdentityDoctorAssignmentClient implements DoctorAssignmentClient {

    private static final Map<UUID, UUID> LOCAL_DEMO_ASSIGNMENTS = Map.of(
            UUID.fromString("44444444-4444-4444-8444-444444444401"),
            UUID.fromString("11111111-1111-4111-8111-111111111101"),
            UUID.fromString("44444444-4444-4444-8444-444444444402"),
            UUID.fromString("11111111-1111-4111-8111-111111111102"));

    private final RestClient identityRestClient;
    private final AppointmentProperties properties;

    public IdentityDoctorAssignmentClient(RestClient identityRestClient, AppointmentProperties properties) {
        this.identityRestClient = identityRestClient;
        this.properties = properties;
    }

    @Override
    public Optional<UUID> findAssignedDoctorId(UUID assistantId) {
        try {
            AssistantAssignmentSnapshot snapshot = identityRestClient.get()
                    .uri("/api/v1/identity/assignments/assistants/{assistantId}", assistantId)
                    .retrieve()
                    .body(AssistantAssignmentSnapshot.class);
            if (snapshot == null || !snapshot.active() || snapshot.doctorId() == null) {
                return Optional.empty();
            }
            return Optional.of(snapshot.doctorId());
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 404) {
                return properties.isLocalDemoData()
                        ? Optional.ofNullable(LOCAL_DEMO_ASSIGNMENTS.get(assistantId))
                        : Optional.empty();
            }
            if (properties.isLocalDemoData()) {
                return Optional.ofNullable(LOCAL_DEMO_ASSIGNMENTS.get(assistantId));
            }
            throw new IdentityServiceUnavailableException(
                    "Failed to verify assistant assignment with identity service", ex);
        } catch (RestClientException ex) {
            if (properties.isLocalDemoData()) {
                return Optional.ofNullable(LOCAL_DEMO_ASSIGNMENTS.get(assistantId));
            }
            throw new IdentityServiceUnavailableException("Identity service is currently unavailable", ex);
        }
    }
}
