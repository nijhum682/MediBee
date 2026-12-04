package com.medibee.patientmedicalservice.identity;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * HTTP client for verifying appointment details (appointment-queue-service) and
 * doctor-assistant assignments (identity-staff-service).
 * When remote verification is disabled in local mode, provides deterministic demo verification.
 */
@Component
public class HttpClinicalAuthorizationClient implements ClinicalAuthorizationClient {

    private static final UUID DEMO_PATIENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID DEMO_DOCTOR_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    private final RestClient identityClient;
    private final RestClient appointmentClient;
    private final boolean verifyRemote;

    public HttpClinicalAuthorizationClient(
            @Value("${medibee.identity.base-url:http://localhost:8081}") String identityBaseUrl,
            @Value("${medibee.appointment.base-url:http://localhost:8082}") String appointmentBaseUrl,
            @Value("${medibee.clinical.verify-remote:false}") boolean verifyRemote) {
        var factory = new JdkClientHttpRequestFactory(
                java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.identityClient = RestClient.builder().baseUrl(identityBaseUrl).requestFactory(factory).build();
        this.appointmentClient = RestClient.builder().baseUrl(appointmentBaseUrl).requestFactory(factory).build();
        this.verifyRemote = verifyRemote;
    }

    @Override
    public Optional<AppointmentSummary> verifyAppointment(UUID appointmentId) {
        if (appointmentId == null) {
            return Optional.empty();
        }
        if (!verifyRemote) {
            return Optional.of(new AppointmentSummary(appointmentId, DEMO_PATIENT_ID, DEMO_DOCTOR_ID, "IN_CONSULTATION"));
        }
        try {
            Map<?, ?> response = appointmentClient.get()
                    .uri("/api/v1/appointments/{id}/reference", appointmentId)
                    .headers(headers -> {
                        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes request) {
                            String authorization = request.getRequest().getHeader(HttpHeaders.AUTHORIZATION);
                            if (authorization != null) {
                                headers.set(HttpHeaders.AUTHORIZATION, authorization);
                            }
                        }
                    })
                    .retrieve()
                    .body(Map.class);
            if (response == null || response.get("patientId") == null || response.get("doctorId") == null) {
                return Optional.empty();
            }
            UUID patientId = UUID.fromString(response.get("patientId").toString());
            UUID doctorId = UUID.fromString(response.get("doctorId").toString());
            String status = response.get("status") == null ? "BOOKED" : response.get("status").toString();
            return Optional.of(new AppointmentSummary(appointmentId, patientId, doctorId, status));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    @Override
    public boolean isAssistantAssignedToDoctor(UUID assistantIdentityId, UUID doctorIdentityId) {
        if (assistantIdentityId == null || doctorIdentityId == null) {
            return false;
        }
        if (!verifyRemote) {
            return true;
        }
        try {
            Map<?, ?> response = identityClient.get()
                    .uri("/api/v1/identity/assignments/assistants/{id}", assistantIdentityId)
                    .retrieve()
                    .body(Map.class);
            return response != null && Boolean.TRUE.equals(response.get("active"))
                    && doctorIdentityId.toString().equals(response.get("doctorId"));
        } catch (Exception ex) {
            return false;
        }
    }

    @Override
    public Optional<DoctorProfileSummary> fetchDoctorProfile(UUID doctorIdentityId) {
        if (doctorIdentityId == null || !verifyRemote) {
            return Optional.empty();
        }
        try {
            Map<?, ?> response = identityClient.get()
                    .uri("/api/v1/identity/doctors/{id}", doctorIdentityId)
                    .retrieve()
                    .body(Map.class);
            if (response == null) {
                return Optional.empty();
            }
            return Optional.of(new DoctorProfileSummary(
                    doctorIdentityId,
                    str(response.get("fullName")),
                    str(response.get("qualifications")),
                    str(response.get("department")),
                    str(response.get("bmdcNumber"))));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private String str(Object val) {
        return val == null || val.toString().isBlank() ? null : val.toString().trim();
    }
}
