package com.medibee.webapp.vitals;

import com.medibee.webapp.auth.AuthenticatedUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Assistant vitals entry and visit summary portal backed by patient-medical-service via API Gateway.
 */
@Controller
@RequestMapping("/assistant")
public class AssistantVitalsController {

    private static final String DEMO_ASSISTANT_ID = "33333333-3333-3333-3333-333333333333";
    private static final String DEMO_APPOINTMENT_ID = "44444444-4444-4444-4444-444444444444";

    private final RestClient client;

    public AssistantVitalsController(@Value("${medibee.gateway-url}") String gatewayUrl) {
        var factory = new JdkClientHttpRequestFactory(
                java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.client = RestClient.builder().baseUrl(gatewayUrl).requestFactory(factory).build();
    }

    @GetMapping("/vitals")
    public String vitalsPage(
            @AuthenticationPrincipal AuthenticatedUser user,
            HttpSession session,
            @RequestParam(required = false) String appointmentId,
            Model model) {
        String targetAppointmentId = (appointmentId == null || appointmentId.isBlank())
                ? DEMO_APPOINTMENT_ID
                : appointmentId.trim();
        VitalSignForm form = new VitalSignForm();
        form.setAppointmentId(targetAppointmentId);

        String assistantId = user != null ? user.id().toString() : resolveAssistantId(session);
        Map<?, ?> existing = fetchVitals(assistantId, targetAppointmentId, user);
        if (existing != null) {
            form.setSystolicBp(asInt(existing.get("systolicBp")));
            form.setDiastolicBp(asInt(existing.get("diastolicBp")));
            form.setPulseBpm(asInt(existing.get("pulseBpm")));
            if (existing.get("temperatureCelsius") != null) {
                form.setTemperatureCelsius(new java.math.BigDecimal(existing.get("temperatureCelsius").toString()));
            }
            if (existing.get("weightKg") != null) {
                form.setWeightKg(new java.math.BigDecimal(existing.get("weightKg").toString()));
            }
            form.setNotes(existing.get("notes") != null ? existing.get("notes").toString() : null);
        }

        model.addAttribute("vitalForm", form);
        model.addAttribute("visitVitals", existing);
        return "assistant/vitals";
    }

    @PostMapping("/vitals")
    public String submitVitals(
            @AuthenticationPrincipal AuthenticatedUser user,
            HttpSession session,
            @ModelAttribute("vitalForm") VitalSignForm form,
            Model model) {
        if (form.getAppointmentId() == null || form.getAppointmentId().isBlank()) {
            model.addAttribute("errorMessage", "Appointment ID is required.");
            return "assistant/vitals";
        }
        try {
            UUID.fromString(form.getAppointmentId().trim());
        } catch (IllegalArgumentException ex) {
            model.addAttribute("errorMessage", "Invalid Appointment ID format.");
            return "assistant/vitals";
        }
        if (form.getSystolicBp() == null || form.getDiastolicBp() == null || form.getPulseBpm() == null
                || form.getTemperatureCelsius() == null || form.getWeightKg() == null) {
            model.addAttribute("errorMessage", "All vital sign measurements (BP, pulse, temperature, weight) are required.");
            return "assistant/vitals";
        }

        String assistantId = user != null ? user.id().toString() : resolveAssistantId(session);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("systolicBp", form.getSystolicBp());
        payload.put("diastolicBp", form.getDiastolicBp());
        payload.put("pulseBpm", form.getPulseBpm());
        payload.put("temperatureCelsius", form.getTemperatureCelsius());
        payload.put("weightKg", form.getWeightKg());
        payload.put("notes", form.getNotes());

        try {
            Map<?, ?> saved = client.put()
                    .uri("/api/v1/medical/appointments/{id}/vitals", form.getAppointmentId().trim())
                    .header("X-User-Id", assistantId)
                    .header("X-User-Role", "ASSISTANT")
                    .headers(headers -> {
                        if (user != null && user.accessToken() != null) headers.setBearerAuth(user.accessToken());
                    })
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(Map.class);
            model.addAttribute("saved", true);
            model.addAttribute("visitVitals", saved);
        } catch (RestClientResponseException ex) {
            model.addAttribute("errorMessage", "Could not save vitals (" + ex.getStatusCode().value() + "). Please verify values and authorization.");
        } catch (Exception ex) {
            model.addAttribute("errorMessage", "Medical service is unavailable right now.");
        }

        return "assistant/vitals";
    }

    private Map<?, ?> fetchVitals(String assistantId, String appointmentId, AuthenticatedUser user) {
        try {
            return client.get()
                    .uri("/api/v1/medical/appointments/{id}/vitals", appointmentId)
                    .header("X-User-Id", assistantId)
                    .header("X-User-Role", "ASSISTANT")
                    .headers(headers -> {
                        if (user != null && user.accessToken() != null) headers.setBearerAuth(user.accessToken());
                    })
                    .retrieve()
                    .body(Map.class);
        } catch (Exception ex) {
            return null;
        }
    }

    private String resolveAssistantId(HttpSession session) {
        Object userId = session.getAttribute("MEDIBEE_USER_ID");
        return userId != null ? userId.toString() : DEMO_ASSISTANT_ID;
    }

    private Integer asInt(Object value) {
        return value instanceof Number n ? n.intValue() : null;
    }
}
