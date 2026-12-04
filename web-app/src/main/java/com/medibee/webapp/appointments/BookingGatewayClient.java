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
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Calls the API Gateway for appointment booking, history, and cancellation.
 */
@Component
public class BookingGatewayClient {

    public record CreateBookingPayload(UUID doctorId, LocalDate date, String startTime, String reason) {
    }

    public record CancelBookingPayload(String reason) {
    }

    public record AppointmentView(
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
            String cancellationReason,
            Instant createdAt) {
    }

    public record BookingResult(AppointmentView appointment, String errorMessage, boolean conflict) {
    }

    public record AppointmentsResult(List<AppointmentView> appointments, String errorMessage) {
    }

    private final RestClient client;
    private final ObjectMapper objectMapper;

    public BookingGatewayClient(
            @Value("${medibee.gateway-url}") String gatewayUrl,
            ObjectMapper objectMapper) {
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.client = RestClient.builder().baseUrl(gatewayUrl).requestFactory(factory).build();
        this.objectMapper = objectMapper;
    }

    public BookingResult createAppointment(UUID patientId, CreateBookingPayload payload) {
        try {
            AppointmentView created = client.post()
                    .uri("/api/v1/appointments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Patient-Id", patientId.toString())
                    .header("X-User-Role", "PATIENT")
                    .body(payload)
                    .retrieve()
                    .body(AppointmentView.class);
            return new BookingResult(created, null, false);
        } catch (RestClientResponseException ex) {
            boolean conflict = ex.getStatusCode().value() == 409;
            return new BookingResult(null, extractMessage(ex, "Could not complete appointment booking."), conflict);
        } catch (RestClientException ex) {
            return new BookingResult(null, "Appointment service is currently unavailable via the API Gateway.", false);
        }
    }

    public AppointmentsResult fetchMyAppointments(UUID patientId) {
        try {
            AppointmentView[] body = client.get()
                    .uri("/api/v1/appointments/my")
                    .header("X-Patient-Id", patientId.toString())
                    .header("X-User-Role", "PATIENT")
                    .retrieve()
                    .body(AppointmentView[].class);
            return new AppointmentsResult(body == null ? List.of() : Arrays.asList(body), null);
        } catch (RestClientResponseException ex) {
            return new AppointmentsResult(List.of(), extractMessage(ex, "Could not load your appointments."));
        } catch (RestClientException ex) {
            return new AppointmentsResult(List.of(), "Appointment service is currently unavailable via the API Gateway.");
        }
    }

    public BookingResult fetchAppointment(UUID patientId, UUID appointmentId) {
        try {
            AppointmentView view = client.get()
                    .uri("/api/v1/appointments/{id}", appointmentId)
                    .header("X-Patient-Id", patientId.toString())
                    .header("X-User-Role", "PATIENT")
                    .retrieve()
                    .body(AppointmentView.class);
            return new BookingResult(view, null, false);
        } catch (RestClientResponseException ex) {
            return new BookingResult(null, extractMessage(ex, "Unable to load appointment details."), false);
        } catch (RestClientException ex) {
            return new BookingResult(null, "Appointment service is currently unavailable via the API Gateway.", false);
        }
    }

    public BookingResult cancelAppointment(UUID patientId, UUID appointmentId, String reason) {
        try {
            AppointmentView updated = client.post()
                    .uri("/api/v1/appointments/{id}/cancel", appointmentId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Patient-Id", patientId.toString())
                    .header("X-User-Role", "PATIENT")
                    .body(new CancelBookingPayload(reason))
                    .retrieve()
                    .body(AppointmentView.class);
            return new BookingResult(updated, null, false);
        } catch (RestClientResponseException ex) {
            boolean conflict = ex.getStatusCode().value() == 409;
            return new BookingResult(null, extractMessage(ex, "Could not cancel appointment."), conflict);
        } catch (RestClientException ex) {
            return new BookingResult(null, "Appointment service is currently unavailable via the API Gateway.", false);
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
