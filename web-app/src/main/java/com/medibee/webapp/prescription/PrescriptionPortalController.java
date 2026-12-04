package com.medibee.webapp.prescription;

import com.medibee.webapp.prescription.PrescriptionForm.ItemRow;
import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Doctor e-prescription form and patient prescription viewer/PDF download routes.
 */
@Controller
public class PrescriptionPortalController {

    private static final String DEMO_DOCTOR_ID = "22222222-2222-2222-2222-222222222222";
    private static final String DEMO_PATIENT_ID = "11111111-1111-1111-1111-111111111111";
    private static final String DEMO_APPOINTMENT_ID = "44444444-4444-4444-4444-444444444444";

    private final RestClient client;

    public PrescriptionPortalController(@Value("${medibee.gateway-url}") String gatewayUrl) {
        var factory = new JdkClientHttpRequestFactory(
                java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(4));
        this.client = RestClient.builder().baseUrl(gatewayUrl).requestFactory(factory).build();
    }

    @GetMapping("/doctor/prescriptions")
    public String doctorPrescriptionPage(
            HttpSession session,
            @RequestParam(required = false) String appointmentId,
            Model model) {
        String targetAppointmentId = (appointmentId == null || appointmentId.isBlank())
                ? DEMO_APPOINTMENT_ID
                : appointmentId.trim();
        PrescriptionForm form = new PrescriptionForm();
        form.setAppointmentId(targetAppointmentId);

        String doctorId = resolveUserId(session, DEMO_DOCTOR_ID);
        Map<?, ?> existing = fetchByAppointment(doctorId, targetAppointmentId);
        if (existing != null) {
            form.setDiagnosisSummary(asString(existing.get("diagnosisSummary")));
            form.setFollowUp(asString(existing.get("followUp")));
            form.setGeneralInstructions(asString(existing.get("generalInstructions")));
            if (existing.get("investigations") instanceof List<?> inv && !inv.isEmpty()) {
                form.setInvestigations(String.join(", ", inv.stream().map(Object::toString).toList()));
            }
        }

        model.addAttribute("prescriptionForm", form);
        model.addAttribute("issuedPrescription", existing);
        return "doctor/prescriptions";
    }

    @PostMapping("/doctor/prescriptions")
    public String issuePrescription(
            HttpSession session,
            @ModelAttribute("prescriptionForm") PrescriptionForm form,
            Model model) {
        if (form.getAppointmentId() == null || form.getAppointmentId().isBlank()) {
            model.addAttribute("errorMessage", "Appointment ID is required.");
            return "doctor/prescriptions";
        }
        try {
            UUID.fromString(form.getAppointmentId().trim());
        } catch (IllegalArgumentException ex) {
            model.addAttribute("errorMessage", "Invalid Appointment ID format.");
            return "doctor/prescriptions";
        }

        List<Map<String, Object>> validItems = new ArrayList<>();
        if (form.getItems() != null) {
            for (ItemRow row : form.getItems()) {
                if (isBlank(row.getMedicineName()) && isBlank(row.getDosage())
                        && isBlank(row.getFrequency()) && isBlank(row.getDuration())) {
                    continue;
                }
                if (isBlank(row.getMedicineName()) || isBlank(row.getDosage())
                        || isBlank(row.getFrequency()) || isBlank(row.getDuration())) {
                    model.addAttribute("errorMessage", "Medicine name, dosage, frequency, and duration are required.");
                    return "doctor/prescriptions";
                }
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("medicineName", row.getMedicineName().trim());
                item.put("dosage", row.getDosage().trim());
                item.put("frequency", row.getFrequency().trim());
                item.put("duration", row.getDuration().trim());
                item.put("instructions", row.getInstructions());
                validItems.add(item);
            }
        }

        if (validItems.isEmpty()) {
            model.addAttribute("errorMessage", "Medicine name, dosage, frequency, and duration are required.");
            return "doctor/prescriptions";
        }

        String doctorId = resolveUserId(session, DEMO_DOCTOR_ID);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("diagnosisSummary", form.getDiagnosisSummary());
        payload.put("investigations", form.getInvestigations());
        payload.put("followUp", form.getFollowUp());
        payload.put("generalInstructions", form.getGeneralInstructions());
        payload.put("items", validItems);

        try {
            Map<?, ?> saved = client.put()
                    .uri("/api/v1/medical/appointments/{id}/prescription", form.getAppointmentId().trim())
                    .header("X-User-Id", doctorId)
                    .header("X-User-Role", "DOCTOR")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(Map.class);
            model.addAttribute("saved", true);
            model.addAttribute("issuedPrescription", saved);
        } catch (RestClientResponseException ex) {
            model.addAttribute("errorMessage", "Could not issue prescription (" + ex.getStatusCode().value() + ").");
        } catch (Exception ex) {
            model.addAttribute("errorMessage", "Medical service is unavailable right now.");
        }

        return "doctor/prescriptions";
    }

    @GetMapping("/patient/prescriptions/{prescriptionId}")
    public String viewPatientPrescription(
            HttpSession session,
            @PathVariable String prescriptionId,
            Model model) {
        String patientId = resolveUserId(session, DEMO_PATIENT_ID);
        try {
            Map<?, ?> prescription = client.get()
                    .uri("/api/v1/medical/prescriptions/{id}", prescriptionId)
                    .header("X-User-Id", patientId)
                    .header("X-User-Role", "PATIENT")
                    .retrieve()
                    .body(Map.class);
            model.addAttribute("prescription", prescription);
        } catch (RestClientResponseException ex) {
            model.addAttribute("errorMessage", "Unable to load prescription (" + ex.getStatusCode().value() + ").");
        } catch (Exception ex) {
            model.addAttribute("errorMessage", "Medical service is unavailable right now.");
        }
        return "patient/prescription";
    }

    @GetMapping("/patient/prescriptions/{prescriptionId}/pdf")
    public ResponseEntity<byte[]> downloadPatientPrescriptionPdf(
            HttpSession session,
            @PathVariable String prescriptionId) {
        String patientId = resolveUserId(session, DEMO_PATIENT_ID);
        try {
            byte[] pdf = client.get()
                    .uri("/api/v1/medical/prescriptions/{id}/pdf", prescriptionId)
                    .header("X-User-Id", patientId)
                    .header("X-User-Role", "PATIENT")
                    .retrieve()
                    .body(byte[].class);
            if (pdf == null) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_PDF)
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"prescription-" + prescriptionId + ".pdf\"")
                    .body(pdf);
        } catch (RestClientResponseException ex) {
            return ResponseEntity.status(ex.getStatusCode()).build();
        } catch (Exception ex) {
            return ResponseEntity.internalServerError().build();
        }
    }

    private Map<?, ?> fetchByAppointment(String doctorId, String appointmentId) {
        try {
            return client.get()
                    .uri("/api/v1/medical/appointments/{id}/prescription", appointmentId)
                    .header("X-User-Id", doctorId)
                    .header("X-User-Role", "DOCTOR")
                    .retrieve()
                    .body(Map.class);
        } catch (Exception ex) {
            return null;
        }
    }

    private String resolveUserId(HttpSession session, String fallback) {
        Object userId = session.getAttribute("MEDIBEE_USER_ID");
        return userId != null ? userId.toString() : fallback;
    }

    private String asString(Object value) {
        return value == null ? null : value.toString();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
