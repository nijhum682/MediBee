package com.medibee.webapp.consultation;

import com.medibee.webapp.appointments.StaffSessionHelper;
import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.core.Authentication;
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
    private final StaffSessionHelper staffSessionHelper;

    public DoctorConsultationController(@Value("${medibee.gateway-url}") String gatewayUrl) {
        this(gatewayUrl, null);
    }

    @Autowired
    public DoctorConsultationController(
            @Value("${medibee.gateway-url}") String gatewayUrl,
            StaffSessionHelper staffSessionHelper) {
        var factory = new JdkClientHttpRequestFactory(
                java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.client = RestClient.builder().baseUrl(gatewayUrl).requestFactory(factory).build();
        this.staffSessionHelper = staffSessionHelper;
    }

    @GetMapping("/consultations")
    public String consultationsPage(
            Authentication authentication,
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
        String doctorId = resolveDoctorId(authentication, session);

        ConsultationForm form = new ConsultationForm();
        form.setAppointmentId(targetAppointmentId);

        Map<?, ?> existing = fetchConsultation(doctorId, targetAppointmentId);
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
        model.addAttribute("history", fetchPatientConsultations(doctorId, targetPatientId));
        loadIntakeAndSymptoms(doctorId, targetAppointmentId, model);
        return "doctor/consultations";
    }

    @PostMapping("/consultations")
    public String saveConsultation(
            Authentication authentication,
            HttpSession session,
            @ModelAttribute("consultationForm") ConsultationForm form,
            Model model) {
        String doctorId = resolveDoctorId(authentication, session);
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
            model.addAttribute("history", fetchPatientConsultations(doctorId, DEMO_PATIENT_ID));
            return "doctor/consultations";
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("chiefComplaint", form.getChiefComplaint().trim());
        payload.put("clinicalNotes", form.getClinicalNotes().trim());
        payload.put("assessment", form.getAssessment());
        payload.put("followUpInstructions", form.getFollowUpInstructions());
        payload.put("visitStatus", form.getVisitStatus());

        try {
            Map<?, ?> saved = client.put()
                    .uri("/api/v1/medical/appointments/{id}/consultation", form.getAppointmentId().trim())
                    .header("X-User-Id", doctorId)
                    .header("X-User-Role", "DOCTOR")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(Map.class);
            model.addAttribute("saved", true);
            String patientId = saved != null && saved.get("patientIdentityId") != null
                    ? saved.get("patientIdentityId").toString()
                    : DEMO_PATIENT_ID;
            model.addAttribute("history", fetchPatientConsultations(doctorId, patientId));
        } catch (RestClientResponseException ex) {
            model.addAttribute("errorMessage", "Could not save consultation (" + ex.getStatusCode().value() + ").");
            model.addAttribute("history", List.of());
        } catch (Exception ex) {
            model.addAttribute("errorMessage", "Medical service is unavailable right now.");
            model.addAttribute("history", List.of());
        }

        return "doctor/consultations";
    }

    private Map<?, ?> fetchConsultation(String doctorId, String appointmentId) {
        try {
            return client.get()
                    .uri("/api/v1/medical/appointments/{id}/consultation", appointmentId)
                    .header("X-User-Id", doctorId)
                    .header("X-User-Role", "DOCTOR")
                    .retrieve()
                    .body(Map.class);
        } catch (Exception ex) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> fetchPatientConsultations(String doctorId, String patientId) {
        try {
            List<Map<String, Object>> list = client.get()
                    .uri("/api/v1/medical/patients/{id}/consultations", patientId)
                    .header("X-User-Id", doctorId)
                    .header("X-User-Role", "DOCTOR")
                    .retrieve()
                    .body(List.class);
            return list != null ? list : List.of();
        } catch (Exception ex) {
            return List.of();
        }
    }

    private void loadIntakeAndSymptoms(String doctorId, String appointmentId, Model model) {
        Map<?, ?> vitals = null;
        try {
            vitals = client.get()
                    .uri("/api/v1/medical/appointments/{id}/vitals", appointmentId)
                    .header("X-User-Id", doctorId)
                    .header("X-User-Role", "DOCTOR")
                    .retrieve()
                    .body(Map.class);
            model.addAttribute("intake", vitals);
        } catch (Exception ex) {
            model.addAttribute("intakeUnavailable", true);
        }

        List<String> symptoms = List.of();
        if (vitals != null && vitals.get("symptomsList") instanceof List<?> rawList && !rawList.isEmpty()) {
            symptoms = rawList.stream().map(Object::toString).toList();
        } else {
            try {
                Map<?, ?> symptomRes = client.get()
                        .uri("/api/v1/medical/appointments/{id}/symptoms", appointmentId)
                        .header("X-User-Id", doctorId)
                        .header("X-User-Role", "DOCTOR")
                        .retrieve()
                        .body(Map.class);
                if (symptomRes != null && symptomRes.get("notes") instanceof String notes && !notes.isBlank()) {
                    symptoms = Arrays.stream(notes.split("\\r?\\n"))
                            .map(String::trim)
                            .filter(s -> !s.isBlank())
                            .toList();
                }
            } catch (Exception ignored) {
                // Keep empty if /symptoms is unavailable
            }
        }
        model.addAttribute("assistantSymptoms", symptoms);
    }

    private String resolveDoctorId(Authentication authentication, HttpSession session) {
        if (staffSessionHelper != null) {
            var resolved = staffSessionHelper.resolveQueueOperator(authentication, session);
            if (resolved.isPresent()) {
                return resolved.get().staffId().toString();
            }
        }
        Object userId = session.getAttribute("MEDIBEE_USER_ID");
        return userId != null ? userId.toString() : DEMO_DOCTOR_ID;
    }

    private String asString(Object value) {
        return value == null ? null : value.toString();
    }
}
