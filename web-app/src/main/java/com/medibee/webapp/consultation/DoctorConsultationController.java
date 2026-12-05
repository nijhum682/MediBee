package com.medibee.webapp.consultation;

import com.medibee.webapp.auth.AuthenticatedUser;
import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
 * Doctor consultation notes and patient history view backed by patient-medical-service via API Gateway.
 */
@Controller
@RequestMapping("/doctor")
public class DoctorConsultationController {

    private static final String DEMO_DOCTOR_ID = "22222222-2222-2222-2222-222222222222";
    private static final String DEMO_PATIENT_ID = "11111111-1111-1111-1111-111111111111";
    private static final String DEMO_APPOINTMENT_ID = "44444444-4444-4444-4444-444444444444";

    private final RestClient client;

    public DoctorConsultationController(@Value("${medibee.gateway-url}") String gatewayUrl) {
        var factory = new JdkClientHttpRequestFactory(
                java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.client = RestClient.builder().baseUrl(gatewayUrl).requestFactory(factory).build();
    }

    @GetMapping("/consultations")
    public String consultationsPage(
            @AuthenticationPrincipal AuthenticatedUser user,
            HttpSession session,
            @RequestParam(required = false) String appointmentId,
            @RequestParam(required = false) String patientId,
            Model model) {
        String targetAppointmentId = (appointmentId == null || appointmentId.isBlank())
                ? DEMO_APPOINTMENT_ID
                : appointmentId.trim();
        String targetPatientId = (patientId == null || patientId.isBlank())
                ? DEMO_PATIENT_ID
                : patientId.trim();
        String doctorId = resolveDoctorId(user, session);
        String token = user != null ? user.accessToken() : null;

        ConsultationForm form = new ConsultationForm();
        form.setAppointmentId(targetAppointmentId);

        Map<?, ?> existing = fetchConsultation(doctorId, token, targetAppointmentId);
        if (existing != null) {
            form.setChiefComplaint(asString(existing.get("chiefComplaint")));
            form.setClinicalNotes(asString(existing.get("clinicalNotes")));
            form.setAssessment(asString(existing.get("assessment")));
            form.setFollowUpInstructions(asString(existing.get("followUpInstructions")));
            String status = asString(existing.get("visitStatus"));
            if (status != null) {
                form.setVisitStatus(status);
            }
        }

        model.addAttribute("consultationForm", form);
        model.addAttribute("selectedAppointmentId", targetAppointmentId);
        model.addAttribute("history", fetchPatientConsultations(doctorId, token, targetPatientId));
        try {
            var vitals = client.get()
                    .uri("/api/v1/medical/appointments/{id}/vitals", targetAppointmentId)
                    .header("X-User-Id", doctorId).header("X-User-Role", "DOCTOR")
                    .headers(headers -> {
                        if (token != null) headers.setBearerAuth(token);
                    })
                    .retrieve().body(Map.class);
            model.addAttribute("intake", vitals);
        } catch (org.springframework.web.client.RestClientException ex) {
            model.addAttribute("intakeUnavailable", true);
        }
        if (token != null && appointmentId != null && !appointmentId.isBlank()) {
            try {
                var symptoms = client.get()
                        .uri("/api/v1/medical/appointments/{id}/symptoms", targetAppointmentId)
                        .headers(headers -> headers.setBearerAuth(token))
                        .retrieve().body(Map.class);
                if (symptoms != null && symptoms.get("notes") instanceof String notes) {
                    model.addAttribute("assistantSymptoms", notes.lines().filter(line -> !line.isBlank()).toList());
                }
            } catch (org.springframework.web.client.RestClientException ex) {
                model.addAttribute("symptomsUnavailable", true);
            }
        }
        return "doctor/consultations";
    }

    @PostMapping("/consultations")
    public String saveConsultation(
            @AuthenticationPrincipal AuthenticatedUser user,
            HttpSession session,
            @ModelAttribute("consultationForm") ConsultationForm form,
            Model model) {
        String doctorId = resolveDoctorId(user, session);
        String token = user != null ? user.accessToken() : null;
        if (form.getAppointmentId() == null || form.getAppointmentId().isBlank()) {
            model.addAttribute("errorMessage", "Appointment ID is required.");
            model.addAttribute("history", List.of());
            return "doctor/consultations";
        }
        try {
            UUID.fromString(form.getAppointmentId().trim());
        } catch (IllegalArgumentException ex) {
            model.addAttribute("errorMessage", "Invalid Appointment ID format.");
            model.addAttribute("history", List.of());
            return "doctor/consultations";
        }
        if (form.getChiefComplaint() == null || form.getChiefComplaint().isBlank()
                || form.getClinicalNotes() == null || form.getClinicalNotes().isBlank()) {
            model.addAttribute("errorMessage", "Chief complaint and clinical notes are required.");
            model.addAttribute("history", fetchPatientConsultations(doctorId, token, DEMO_PATIENT_ID));
            return "doctor/consultations";
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("chiefComplaint", form.getChiefComplaint().trim());
        payload.put("clinicalNotes", form.getClinicalNotes().trim());
        payload.put("assessment", form.getAssessment());
        payload.put("followUpInstructions", form.getFollowUpInstructions());
        payload.put("visitStatus", form.getVisitStatus());

        try {
            var spec = client.put()
                    .uri("/api/v1/medical/appointments/{id}/consultation", form.getAppointmentId().trim())
                    .header("X-User-Id", doctorId)
                    .header("X-User-Role", "DOCTOR");
            if (token != null && !token.isBlank()) {
                spec = spec.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            }
            Map<?, ?> saved = spec.contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(Map.class);
            model.addAttribute("saved", true);
            model.addAttribute("selectedAppointmentId", form.getAppointmentId().trim());
            String patientId = saved != null && saved.get("patientIdentityId") != null
                    ? saved.get("patientIdentityId").toString()
                    : DEMO_PATIENT_ID;
            model.addAttribute("history", fetchPatientConsultations(doctorId, token, patientId));
        } catch (RestClientResponseException ex) {
            model.addAttribute("errorMessage", "Could not save consultation (" + ex.getStatusCode().value() + ").");
            model.addAttribute("history", List.of());
        } catch (Exception ex) {
            model.addAttribute("errorMessage", "Medical service is unavailable right now.");
            model.addAttribute("history", List.of());
        }

        return "doctor/consultations";
    }

    private Map<?, ?> fetchConsultation(String doctorId, String token, String appointmentId) {
        try {
            var spec = client.get()
                    .uri("/api/v1/medical/appointments/{id}/consultation", appointmentId)
                    .header("X-User-Id", doctorId)
                    .header("X-User-Role", "DOCTOR");
            if (token != null && !token.isBlank()) {
                spec = spec.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            }
            return spec.retrieve().body(Map.class);
        } catch (Exception ex) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> fetchPatientConsultations(String doctorId, String token, String patientId) {
        try {
            var spec = client.get()
                    .uri("/api/v1/medical/patients/{id}/consultations", patientId)
                    .header("X-User-Id", doctorId)
                    .header("X-User-Role", "DOCTOR");
            if (token != null && !token.isBlank()) {
                spec = spec.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            }
            List<Map<String, Object>> list = spec.retrieve().body(List.class);
            return list != null ? list : List.of();
        } catch (Exception ex) {
            return List.of();
        }
    }

    private String resolveDoctorId(AuthenticatedUser user, HttpSession session) {
        if (user != null && user.id() != null) {
            return user.id().toString();
        }
        Object userId = session.getAttribute("MEDIBEE_USER_ID");
        return userId != null ? userId.toString() : DEMO_DOCTOR_ID;
    }

    private String asString(Object value) {
        return value == null ? null : value.toString();
    }
}
