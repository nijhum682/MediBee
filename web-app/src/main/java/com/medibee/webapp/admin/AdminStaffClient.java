package com.medibee.webapp.admin;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class AdminStaffClient {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public AdminStaffClient(
            @Value("${medibee.gateway-url}") String gatewayUrl,
            ObjectMapper objectMapper) {
        var factory = new JdkClientHttpRequestFactory(
                java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.restClient = RestClient.builder().baseUrl(gatewayUrl).requestFactory(factory).build();
        this.objectMapper = objectMapper;
    }

    public StaffListView listStaff(String accessToken, String status, String role) {
        if (accessToken == null || accessToken.isBlank()) {
            return StaffListView.empty();
        }
        String uri = UriComponentsBuilder.fromPath("/api/v1/identity/admin/staff")
                .queryParamIfPresent("status", status != null && !status.isBlank() ? java.util.Optional.of(status) : java.util.Optional.empty())
                .queryParamIfPresent("role", role != null && !role.isBlank() ? java.util.Optional.of(role) : java.util.Optional.empty())
                .toUriString();
        try {
            StaffListView body = restClient.get()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(StaffListView.class);
            return body != null ? body : StaffListView.empty();
        } catch (Exception ex) {
            return StaffListView.empty();
        }
    }

    public StaffDetailView getStaffDetail(String accessToken, UUID id) {
        return restClient.get()
                .uri("/api/v1/identity/admin/staff/{id}", id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .body(StaffDetailView.class);
    }

    public StaffDetailView approveStaff(String accessToken, UUID id, String note) {
        try {
            Map<String, String> payload = note != null && !note.isBlank()
                    ? Map.of("note", note.trim())
                    : Map.of();
            return restClient.post()
                    .uri("/api/v1/identity/admin/staff/{id}/approve", id)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(StaffDetailView.class);
        } catch (HttpClientErrorException ex) {
            throw new AdminClientException(extractMessage(ex));
        }
    }

    public StaffDetailView rejectStaff(String accessToken, UUID id, String reason) {
        try {
            return restClient.post()
                    .uri("/api/v1/identity/admin/staff/{id}/reject", id)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("reason", reason == null ? "" : reason.trim()))
                    .retrieve()
                    .body(StaffDetailView.class);
        } catch (HttpClientErrorException ex) {
            throw new AdminClientException(extractMessage(ex));
        }
    }

    public StaffDetailView updateStatus(String accessToken, UUID id, String status, String reason) {
        try {
            Map<String, String> payload = new LinkedHashMap<>();
            payload.put("status", status);
            if (reason != null && !reason.isBlank()) {
                payload.put("reason", reason.trim());
            }
            return restClient.patch()
                    .uri("/api/v1/identity/admin/staff/{id}/status", id)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(StaffDetailView.class);
        } catch (HttpClientErrorException ex) {
            throw new AdminClientException(extractMessage(ex));
        }
    }

    public StaffDetailView createStaff(String accessToken, AdminCreateStaffForm form) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("fullName", form.getFullName());
            payload.put("email", form.getEmail());
            payload.put("phone", form.getPhone());
            payload.put("password", form.getPassword());
            payload.put("role", form.getRole());
            payload.put("bmdcNumber", form.getBmdcNumber());
            payload.put("specialization", form.getSpecialization());
            payload.put("department", form.getDepartment());
            payload.put("status", form.getStatus());
            payload.put("note", form.getNote());

            return restClient.post()
                    .uri("/api/v1/identity/admin/staff")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(StaffDetailView.class);
        } catch (HttpClientErrorException ex) {
            throw new AdminClientException(extractMessage(ex));
        }
    }

    public List<AuditLogView> listAuditLogs(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            return List.of();
        }
        try {
            List<AuditLogView> logs = restClient.get()
                    .uri("/api/v1/identity/admin/audit-logs")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return logs != null ? logs : List.of();
        } catch (Exception ex) {
            return List.of();
        }
    }

    public DoctorManagementOverviewView getAssignmentOverview(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            return DoctorManagementOverviewView.empty();
        }
        try {
            DoctorManagementOverviewView body = restClient.get()
                    .uri("/api/v1/identity/admin/assignments/overview")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(DoctorManagementOverviewView.class);
            return body != null ? body : DoctorManagementOverviewView.empty();
        } catch (Exception ex) {
            return DoctorManagementOverviewView.empty();
        }
    }

    public DoctorAssignmentView assignOrReassignAssistant(
            String accessToken,
            UUID doctorId,
            UUID assistantId,
            String note) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("assistantId", assistantId);
            if (note != null && !note.isBlank()) {
                payload.put("note", note.trim());
            }
            return restClient.put()
                    .uri("/api/v1/identity/admin/doctors/{doctorId}/assignment", doctorId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(DoctorAssignmentView.class);
        } catch (HttpClientErrorException ex) {
            throw new AdminClientException(extractMessage(ex));
        }
    }

    public DoctorAssignmentView unassignDoctor(String accessToken, UUID doctorId, String note) {
        try {
            String uri = UriComponentsBuilder.fromPath("/api/v1/identity/admin/doctors/{doctorId}/assignment")
                    .queryParamIfPresent("note", note != null && !note.isBlank()
                            ? java.util.Optional.of(note.trim())
                            : java.util.Optional.empty())
                    .buildAndExpand(doctorId)
                    .toUriString();
            return restClient.delete()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(DoctorAssignmentView.class);
        } catch (HttpClientErrorException ex) {
            throw new AdminClientException(extractMessage(ex));
        }
    }

    public DoctorAssignmentView unassignAssistant(String accessToken, UUID assistantId, String note) {
        try {
            String uri = UriComponentsBuilder.fromPath("/api/v1/identity/admin/assistants/{assistantId}/assignment")
                    .queryParamIfPresent("note", note != null && !note.isBlank()
                            ? java.util.Optional.of(note.trim())
                            : java.util.Optional.empty())
                    .buildAndExpand(assistantId)
                    .toUriString();
            return restClient.delete()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(DoctorAssignmentView.class);
        } catch (HttpClientErrorException ex) {
            throw new AdminClientException(extractMessage(ex));
        }
    }

    private String extractMessage(HttpClientErrorException ex) {
        try {
            Map<?, ?> body = objectMapper.readValue(ex.getResponseBodyAsString(), Map.class);
            Object message = body.get("message");
            if (message != null && !message.toString().isBlank()) {
                return message.toString();
            }
        } catch (Exception ignored) {
        }
        return "Request failed (" + ex.getStatusCode().value() + ").";
    }

    public static class AdminClientException extends RuntimeException {
        public AdminClientException(String message) {
            super(message);
        }
    }

    public record StaffListView(List<StaffAccountView> accounts, StaffCountsView counts) {
        public static StaffListView empty() {
            return new StaffListView(List.of(), new StaffCountsView(0, 0, 0, 0, 0));
        }
    }

    public record StaffCountsView(long total, long pending, long active, long suspended, long rejected) {
    }

    public record StaffDocumentView(
            UUID id,
            String originalFilename,
            String contentType,
            long sizeBytes,
            String storageKey,
            Instant uploadedAt
    ) {
    }

    public record StaffAccountView(
            UUID id,
            String fullName,
            String email,
            String phone,
            String role,
            String status,
            String bmdcNumber,
            String specialization,
            String department,
            List<StaffDocumentView> documents,
            Instant createdAt
    ) {
    }

    public record AuditLogView(
            UUID id,
            UUID staffAccountId,
            String staffEmail,
            String staffName,
            String action,
            String previousStatus,
            String newStatus,
            String reason,
            UUID actorId,
            String actorEmail,
            String actorName,
            Instant occurredAt
    ) {
    }

    public record StaffDetailView(StaffAccountView account, List<AuditLogView> auditLogs) {
    }

    public record DoctorAssignmentView(
            UUID assignmentId,
            UUID doctorId,
            String doctorName,
            String doctorEmail,
            String doctorBmdcNumber,
            String doctorSpecialization,
            String doctorStatus,
            UUID assistantId,
            String assistantName,
            String assistantEmail,
            String assistantDepartment,
            String assistantStatus,
            boolean active,
            Instant assignedAt,
            Instant unassignedAt,
            String note
    ) {
    }

    public record DoctorOverviewItemView(StaffAccountView doctor, DoctorAssignmentView activeAssignment) {
    }

    public record AssistantOverviewItemView(StaffAccountView assistant, DoctorAssignmentView activeAssignment) {
    }

    public record DoctorManagementOverviewView(
            List<DoctorOverviewItemView> doctors,
            List<AssistantOverviewItemView> assistants,
            List<StaffAccountView> eligibleAssistants,
            List<StaffAccountView> eligibleDoctors
    ) {
        public static DoctorManagementOverviewView empty() {
            return new DoctorManagementOverviewView(List.of(), List.of(), List.of(), List.of());
        }
    }
}
