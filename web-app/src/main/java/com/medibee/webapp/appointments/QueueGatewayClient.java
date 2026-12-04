package com.medibee.webapp.appointments;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medibee.webapp.appointments.CheckInGatewayClient.CheckInAppointmentView;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Calls the API Gateway for doctor/assistant serial queue session and entry controls.
 */
@Component
public class QueueGatewayClient {

    public record CreateSessionPayload(UUID doctorId, LocalDate date) {
    }

    public record QueueActionPayload(String reason) {
    }

    public record QueueEntryView(
            UUID entryId,
            UUID sessionId,
            UUID appointmentId,
            String bookingReference,
            UUID doctorId,
            UUID patientId,
            int serialNumber,
            String status,
            String slotStart,
            String slotEnd,
            Instant calledAt,
            Instant completedAt) {
    }

    public record QueueEventView(
            UUID eventId,
            UUID sessionId,
            UUID entryId,
            UUID appointmentId,
            Integer serialNumber,
            String eventType,
            UUID actorId,
            String actorRole,
            String details,
            Instant occurredAt) {
    }

    public record QueueBoardView(
            UUID sessionId,
            UUID doctorId,
            String doctorName,
            String department,
            LocalDate date,
            boolean sessionExists,
            String sessionStatus,
            int nextSerial,
            QueueEntryView nowServing,
            List<QueueEntryView> entries,
            List<CheckInAppointmentView> readyForSerial,
            List<QueueEventView> events) {
    }

    public record BoardResult(QueueBoardView board, String errorMessage) {
    }

    public record EntryActionResult(QueueEntryView entry, String errorMessage) {
    }

    private final RestClient client;
    private final ObjectMapper objectMapper;

    public QueueGatewayClient(
            @Value("${medibee.gateway-url}") String gatewayUrl,
            ObjectMapper objectMapper) {
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.client = RestClient.builder().baseUrl(gatewayUrl).requestFactory(factory).build();
        this.objectMapper = objectMapper;
    }

    public BoardResult fetchCurrentBoard(UUID staffId, String role, LocalDate date) {
        try {
            QueueBoardView body = client.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/api/v1/appointments/queues/current")
                            .queryParam("date", date.toString())
                            .build())
                    .header("X-Staff-Id", staffId.toString())
                    .header("X-User-Role", role)
                    .retrieve()
                    .body(QueueBoardView.class);
            return new BoardResult(body, null);
        } catch (RestClientResponseException ex) {
            return new BoardResult(null, extractMessage(ex, "Unable to load current queue."));
        } catch (RestClientException ex) {
            return new BoardResult(null, "Appointment service is currently unavailable via the API Gateway.");
        }
    }

    public BoardResult openSession(UUID staffId, String role, LocalDate date) {
        try {
            QueueBoardView body = client.post()
                    .uri("/api/v1/appointments/queues/sessions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Staff-Id", staffId.toString())
                    .header("X-User-Role", role)
                    .body(new CreateSessionPayload(null, date))
                    .retrieve()
                    .body(QueueBoardView.class);
            return new BoardResult(body, null);
        } catch (RestClientResponseException ex) {
            return new BoardResult(null, extractMessage(ex, "Could not open queue session."));
        } catch (RestClientException ex) {
            return new BoardResult(null, "Appointment service is currently unavailable via the API Gateway.");
        }
    }

    public EntryActionResult issueSerial(UUID staffId, String role, UUID appointmentId) {
        try {
            QueueEntryView entry = client.post()
                    .uri("/api/v1/appointments/{id}/queue", appointmentId)
                    .header("X-Staff-Id", staffId.toString())
                    .header("X-User-Role", role)
                    .retrieve()
                    .body(QueueEntryView.class);
            return new EntryActionResult(entry, null);
        } catch (RestClientResponseException ex) {
            return new EntryActionResult(null, extractMessage(ex, "Could not issue queue serial."));
        } catch (RestClientException ex) {
            return new EntryActionResult(null, "Appointment service is currently unavailable via the API Gateway.");
        }
    }

    public EntryActionResult callNext(UUID staffId, String role, UUID sessionId) {
        try {
            QueueEntryView entry = client.post()
                    .uri("/api/v1/appointments/queues/sessions/{id}/call-next", sessionId)
                    .header("X-Staff-Id", staffId.toString())
                    .header("X-User-Role", role)
                    .retrieve()
                    .body(QueueEntryView.class);
            return new EntryActionResult(entry, null);
        } catch (RestClientResponseException ex) {
            return new EntryActionResult(null, extractMessage(ex, "Could not call next patient."));
        } catch (RestClientException ex) {
            return new EntryActionResult(null, "Appointment service is currently unavailable via the API Gateway.");
        }
    }

    public EntryActionResult skipEntry(UUID staffId, String role, UUID entryId, String reason) {
        try {
            QueueEntryView entry = client.post()
                    .uri("/api/v1/appointments/queues/entries/{id}/skip", entryId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Staff-Id", staffId.toString())
                    .header("X-User-Role", role)
                    .body(new QueueActionPayload(reason))
                    .retrieve()
                    .body(QueueEntryView.class);
            return new EntryActionResult(entry, null);
        } catch (RestClientResponseException ex) {
            return new EntryActionResult(null, extractMessage(ex, "Could not skip queue entry."));
        } catch (RestClientException ex) {
            return new EntryActionResult(null, "Appointment service is currently unavailable via the API Gateway.");
        }
    }

    public EntryActionResult completeEntry(UUID staffId, String role, UUID entryId, String reason) {
        try {
            QueueEntryView entry = client.post()
                    .uri("/api/v1/appointments/queues/entries/{id}/complete", entryId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Staff-Id", staffId.toString())
                    .header("X-User-Role", role)
                    .body(new QueueActionPayload(reason))
                    .retrieve()
                    .body(QueueEntryView.class);
            return new EntryActionResult(entry, null);
        } catch (RestClientResponseException ex) {
            return new EntryActionResult(null, extractMessage(ex, "Could not complete queue entry."));
        } catch (RestClientException ex) {
            return new EntryActionResult(null, "Appointment service is currently unavailable via the API Gateway.");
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
