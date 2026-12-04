package com.medibee.webapp.appointments;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Calls the API Gateway for patient-scoped read-only live queue tracking.
 */
@Component
public class LiveQueueGatewayClient {

    public record LiveQueueStatusView(
            UUID appointmentId,
            String bookingReference,
            UUID doctorId,
            String doctorName,
            String department,
            LocalDate date,
            String slotStart,
            String slotEnd,
            String timeZone,
            String appointmentStatus,
            boolean queueActive,
            Integer ownSerial,
            String ownQueueStatus,
            Integer nowServingSerial,
            Integer peopleAhead,
            Integer estimatedWaitMinutes,
            String estimateLabel,
            String estimateNote,
            int pollingIntervalSeconds,
            Instant checkedAt) {
    }

    public record LiveQueueResult(LiveQueueStatusView status, String errorMessage, int httpStatus) {
    }

    private final RestClient client;
    private final ObjectMapper objectMapper;

    public LiveQueueGatewayClient(
            @Value("${medibee.gateway-url}") String gatewayUrl,
            ObjectMapper objectMapper) {
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.client = RestClient.builder().baseUrl(gatewayUrl).requestFactory(factory).build();
        this.objectMapper = objectMapper;
    }

    public LiveQueueResult fetchLiveQueue(UUID patientId, UUID appointmentId) {
        return fetchLiveQueue(patientId, appointmentId, null);
    }

    public LiveQueueResult fetchLiveQueue(UUID patientId, UUID appointmentId, String token) {
        try {
            LiveQueueStatusView body = client.get()
                    .uri("/api/v1/appointments/{id}/live-queue", appointmentId)
                    .header("X-Patient-Id", patientId.toString())
                    .header("X-User-Role", "PATIENT")
                    .headers(headers -> {
                        if (token != null) headers.setBearerAuth(token);
                    })
                    .retrieve()
                    .body(LiveQueueStatusView.class);
            return new LiveQueueResult(body, null, 200);
        } catch (RestClientResponseException ex) {
            return new LiveQueueResult(
                    null,
                    extractMessage(ex, "Unable to retrieve live queue status."),
                    ex.getStatusCode().value());
        } catch (RestClientException ex) {
            return new LiveQueueResult(
                    null,
                    "Appointment service is currently unavailable via the API Gateway.",
                    503);
        }
    }

    private String extractMessage(RestClientResponseException ex, String fallback) {
        try {
            JsonNode root = objectMapper.readTree(ex.getResponseBodyAsString());
            if (root.hasNonNull("message")) {
                return root.get("message").asText();
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }
}
