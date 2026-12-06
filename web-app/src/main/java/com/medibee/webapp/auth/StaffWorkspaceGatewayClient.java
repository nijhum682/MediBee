package com.medibee.webapp.auth;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import com.medibee.webapp.common.CacheConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Gateway client for Doctor and Assistant dashboard data across identity, appointment, and medical services.
 */
@Component
public class StaffWorkspaceGatewayClient {

    public record MyAssignmentView(
            UUID assignmentId,
            UUID doctorId,
            String doctorName,
            String doctorEmail,
            String doctorBmdcNumber,
            String doctorSpecialization,
            UUID assistantId,
            String assistantName,
            String assistantEmail,
            String assistantDepartment,
            boolean active) {
    }

    public record DoctorUpcomingAppointmentView(
            UUID appointmentId,
            String bookingReference,
            UUID doctorId,
            UUID patientId,
            LocalDate appointmentDate,
            String slotStart,
            String slotEnd,
            String appointmentStatus,
            String reason,
            Integer serialNumber,
            String queueStatus) {
    }

    public record DoctorVisitHistoryView(
            UUID consultationId,
            UUID appointmentId,
            UUID patientIdentityId,
            UUID doctorIdentityId,
            String chiefComplaint,
            String assessment,
            String visitStatus,
            UUID prescriptionId,
            Instant updatedAt) {
    }

    public record PendingAssistantView(
            UUID id,
            String fullName,
            String email,
            String phone,
            String department,
            String status) {
    }

    private final RestClient client;

    public StaffWorkspaceGatewayClient(@Value("${medibee.gateway-url}") String gatewayUrl) {
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.client = RestClient.builder().baseUrl(gatewayUrl).requestFactory(factory).build();
    }

    @Cacheable(
            cacheNames = CacheConfig.STAFF_ASSIGNMENT,
            key = "#accessToken",
            condition = "#accessToken != null && !#accessToken.isBlank()",
            unless = "#result == null")
    public Optional<MyAssignmentView> fetchMyAssignment(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            return Optional.empty();
        }
        try {
            MyAssignmentView body = client.get()
                    .uri("/api/v1/identity/staff/me/assignment")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(MyAssignmentView.class);
            return Optional.ofNullable(body);
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    public List<PendingAssistantView> fetchPendingUnassignedAssistants(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            return List.of();
        }
        try {
            PendingAssistantView[] body = client.get()
                    .uri("/api/v1/identity/staff/me/pending-assistants")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(PendingAssistantView[].class);
            return body == null ? List.of() : Arrays.asList(body);
        } catch (Exception ex) {
            return List.of();
        }
    }

    @CacheEvict(cacheNames = CacheConfig.STAFF_ASSIGNMENT, allEntries = true)
    public MyAssignmentView chooseAssistant(String accessToken, UUID assistantId) {
        return client.post()
                .uri("/api/v1/identity/staff/me/choose-assistant/{assistantId}", assistantId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .body(MyAssignmentView.class);
    }

    public List<DoctorUpcomingAppointmentView> fetchDoctorUpcomingAppointments(
            AuthenticatedUser doctor,
            LocalDate date) {
        if (doctor == null || doctor.id() == null) {
            return List.of();
        }
        try {
            var spec = client.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/api/v1/appointments/doctor/upcoming")
                            .queryParam("date", date.toString())
                            .build())
                    .header("X-Staff-Id", doctor.id().toString())
                    .header("X-User-Role", "DOCTOR");
            if (doctor.accessToken() != null && !doctor.accessToken().isBlank()) {
                spec = spec.header(HttpHeaders.AUTHORIZATION, "Bearer " + doctor.accessToken());
            }
            DoctorUpcomingAppointmentView[] body = spec.retrieve().body(DoctorUpcomingAppointmentView[].class);
            return body == null ? List.of() : Arrays.asList(body);
        } catch (Exception ex) {
            return List.of();
        }
    }

    @Cacheable(
            cacheNames = CacheConfig.PATIENT_NAME,
            key = "#patientId",
            condition = "#patientId != null",
            unless = "#result == null")
    public String fetchPatientName(AuthenticatedUser doctor, UUID patientId) {
        if (doctor == null || doctor.accessToken() == null || patientId == null) return null;
        try {
            Map<?, ?> profile = client.get().uri("/api/v1/medical/patients/{id}", patientId)
                    .headers(headers -> headers.setBearerAuth(doctor.accessToken()))
                    .retrieve().body(Map.class);
            return profile != null && profile.get("fullName") instanceof String name ? name : null;
        } catch (org.springframework.web.client.RestClientException ex) {
            return null;
        }
    }

    public List<DoctorVisitHistoryView> fetchDoctorCompletedVisits(AuthenticatedUser doctor) {
        if (doctor == null || doctor.id() == null) {
            return List.of();
        }
        try {
            var spec = client.get()
                    .uri("/api/v1/medical/doctors/me/consultations")
                    .header("X-User-Id", doctor.id().toString())
                    .header("X-User-Role", "DOCTOR");
            if (doctor.accessToken() != null && !doctor.accessToken().isBlank()) {
                spec = spec.header(HttpHeaders.AUTHORIZATION, "Bearer " + doctor.accessToken());
            }
            DoctorVisitHistoryView[] body = spec.retrieve().body(DoctorVisitHistoryView[].class);
            return body == null ? List.of() : Arrays.asList(body);
        } catch (Exception ex) {
            return List.of();
        }
    }
}
