package com.medibee.webapp.appointments;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medibee.webapp.common.CacheConfig;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Calls the API Gateway to retrieve schedulable doctors and slot availability.
 */
@Component
public class AvailabilityGatewayClient {

    public record SchedulableDoctorView(
            UUID doctorId,
            String doctorName,
            String department,
            boolean active,
            int slotDurationMinutes) {
    }

    public record TimeSlotView(
            String startTime,
            String endTime,
            String status,
            boolean selectable) {
    }

    public record DoctorAvailabilityView(
            UUID doctorId,
            String doctorName,
            String department,
            boolean active,
            LocalDate date,
            String timeZone,
            int slotDurationMinutes,
            String message,
            List<TimeSlotView> slots) {
    }

    public record DoctorsResult(List<SchedulableDoctorView> doctors, String errorMessage) {
    }

    public record AvailabilityResult(DoctorAvailabilityView availability, String errorMessage) {
    }

    private final RestClient client;
    private final ObjectMapper objectMapper;

    public AvailabilityGatewayClient(
            @Value("${medibee.gateway-url}") String gatewayUrl,
            ObjectMapper objectMapper) {
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.client = RestClient.builder().baseUrl(gatewayUrl).requestFactory(factory).build();
        this.objectMapper = objectMapper;
    }

    @Cacheable(
            cacheNames = CacheConfig.SCHEDULABLE_DOCTORS,
            key = "'all'",
            unless = "#result == null || #result.errorMessage() != null || #result.doctors().isEmpty()")
    public DoctorsResult fetchDoctors() {
        try {
            SchedulableDoctorView[] body = client.get()
                    .uri("/api/v1/appointments/availability/doctors")
                    .retrieve()
                    .body(SchedulableDoctorView[].class);
            return new DoctorsResult(body == null ? List.of() : Arrays.asList(body), null);
        } catch (RestClientResponseException ex) {
            return new DoctorsResult(List.of(), extractMessage(ex, "Unable to load doctors at the moment."));
        } catch (RestClientException ex) {
            return new DoctorsResult(List.of(), "Appointment service is currently unavailable via the API Gateway.");
        }
    }

    public AvailabilityResult fetchAvailability(UUID doctorId, LocalDate date) {
        try {
            DoctorAvailabilityView body = client.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/api/v1/appointments/doctors/{doctorId}/availability")
                            .queryParam("date", date.toString())
                            .build(doctorId))
                    .retrieve()
                    .body(DoctorAvailabilityView.class);
            return new AvailabilityResult(body, null);
        } catch (RestClientResponseException ex) {
            return new AvailabilityResult(null, extractMessage(ex, "Could not retrieve doctor availability."));
        } catch (RestClientException ex) {
            return new AvailabilityResult(null, "Appointment service is currently unavailable via the API Gateway.");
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
