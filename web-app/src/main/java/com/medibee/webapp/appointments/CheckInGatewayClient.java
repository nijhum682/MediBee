package com.medibee.webapp.appointments;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Calls the API Gateway for assistant appointment search and patient check-in.
 */
@Component
public class CheckInGatewayClient {

    public record CheckInAppointmentView(
            UUID appointmentId,
            String bookingReference,
            UUID doctorId,
            String doctorName,
            String department,
            UUID patientId,
            LocalDate date,
            String startTime,
            String endTime,
            String timeZone,
            String status,
            String reason,
            Instant checkedInAt,
            UUID checkedInBy) {
    }

    public record SearchResult(List<CheckInAppointmentView> appointments, String errorMessage) {
    }

    public record CheckInActionResult(CheckInAppointmentView appointment, String errorMessage) {
    }

    private final RestClient client;
    private final ObjectMapper objectMapper;

    public CheckInGatewayClient(
            @Value("${medibee.gateway-url}") String gatewayUrl,
            ObjectMapper objectMapper) {
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.client = RestClient.builder().baseUrl(gatewayUrl).requestFactory(factory).build();
        this.objectMapper = objectMapper;
    }

    public SearchResult searchAppointments(UUID staffId, String role, LocalDate date, String query) {
        try {
            CheckInAppointmentView[] body = client.get()
                    .uri(uriBuilder -> {
                        var builder = uriBuilder.path("/api/v1/appointments/check-in/search")
                                .queryParam("date", date.toString());
                        if (query != null && !query.isBlank()) {
                            builder.queryParam("query", query.trim());
                        }
                        return builder.build();
                    })
                    .header("X-Staff-Id", staffId.toString())
                    .header("X-User-Role", role)
                    .retrieve()
                    .body(CheckInAppointmentView[].class);
            return new SearchResult(body == null ? List.of() : Arrays.asList(body), null);
        } catch (RestClientResponseException ex) {
            return new SearchResult(List.of(), extractMessage(ex, "Unable to search appointments for check-in."));
        } catch (RestClientException ex) {
            return new SearchResult(List.of(), "Appointment service is currently unavailable via the API Gateway.");
        }
    }

    public CheckInActionResult checkIn(UUID staffId, String role, UUID appointmentId) {
        try {
            CheckInAppointmentView updated = client.post()
                    .uri("/api/v1/appointments/{id}/check-in", appointmentId)
                    .header("X-Staff-Id", staffId.toString())
                    .header("X-User-Role", role)
                    .retrieve()
                    .body(CheckInAppointmentView.class);
            return new CheckInActionResult(updated, null);
        } catch (RestClientResponseException ex) {
            return new CheckInActionResult(null, extractMessage(ex, "Could not complete check-in."));
        } catch (RestClientException ex) {
            return new CheckInActionResult(null, "Appointment service is currently unavailable via the API Gateway.");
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
