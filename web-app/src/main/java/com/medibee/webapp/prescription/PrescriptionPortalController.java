package com.medibee.webapp.prescription;

import com.medibee.webapp.auth.AuthenticatedUser;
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
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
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
    private final VisitCompletionFacade visitCompletion;

    public PrescriptionPortalController(@Value("${medibee.gateway-url}") String gatewayUrl,
            VisitCompletionFacade visitCompletion) {
        this.visitCompletion = visitCompletion;
        var factory = new JdkClientHttpRequestFactory(
                java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(4));
        this.client = RestClient.builder().baseUrl(gatewayUrl).requestFactory(factory).build();
    }

    @GetMapping("/doctor/prescriptions")
    public String doctorPrescriptionPage(
            @AuthenticationPrincipal AuthenticatedUser user,
            HttpSession session,
            @RequestParam(required = false) String appointmentId,
            Model model) {
        String targetAppointmentId = (appointmentId == null || appointmentId.isBlank())
                ? DEMO_APPOINTMENT_ID
                : appointmentId.trim();
        PrescriptionForm form = new PrescriptionForm();
        form.setAppointmentId(targetAppointmentId);

        String doctorId = resolveUserId(user, session, DEMO_DOCTOR_ID);
        String token = user != null ? user.accessToken() : null;
        addVisitDetails(model, user, targetAppointmentId);
        Map<?, ?> existing = fetchByAppointment(doctorId, token, targetAppointmentId);
        if (existing != null) {
            form.setDiagnosisSummary(asString(existing.get("diagnosisSummary")));
            form.setFollowUp(asString(existing.get("followUp")));
            form.setGeneralInstructions(asString(existing.get("generalInstructions")));
            if (existing.get("items") instanceof List<?> rows && !rows.isEmpty()) {
                var medicines = new ArrayList<ItemRow>();
                for (Object value : rows) {
                    if (value instanceof Map<?, ?> item) {
                        var row = new ItemRow();
                        row.setMedicineName(asString(item.get("medicineName")));
                        row.setDosage(asString(item.get("dosage")));
                        row.setFrequency(asString(item.get("frequency")));
                        row.setDuration(asString(item.get("duration")));
                        row.setInstructions(asString(item.get("instructions")));
                        medicines.add(row);
                    }
                }
                if (!medicines.isEmpty()) form.setItems(medicines);
            }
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
            @AuthenticationPrincipal AuthenticatedUser user,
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

        String appointmentId = form.getAppointmentId().trim();
        String doctorId = resolveUserId(user, session, DEMO_DOCTOR_ID);
        String token = user != null ? user.accessToken() : null;
        addVisitDetails(model, user, appointmentId);
        List<Map<String, Object>> validItems = new ArrayList<>();
        if (form.getItems() != null) {
            for (ItemRow row : form.getItems()) {
                if (isBlank(row.getMedicineName()) && isBlank(row.getDosage())
                        && isBlank(row.getFrequency()) && isBlank(row.getDuration())) {
                    continue;
                }
                if (isBlank(row.getMedicineName()) || isBlank(row.getDosage())
                        || isBlank(row.getFrequency()) || isBlank(row.getDuration())) {
                    model.addAttribute("issuedPrescription", fetchByAppointment(doctorId, token, appointmentId));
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
            model.addAttribute("issuedPrescription", fetchByAppointment(doctorId, token, appointmentId));
            model.addAttribute("errorMessage", "Medicine name, dosage, frequency, and duration are required.");
            return "doctor/prescriptions";
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("diagnosisSummary", form.getDiagnosisSummary());
        payload.put("investigations", form.getInvestigations());
        payload.put("followUp", form.getFollowUp());
        payload.put("generalInstructions", form.getGeneralInstructions());
        payload.put("items", validItems);

        try {
            var spec = client.put()
                    .uri("/api/v1/medical/appointments/{id}/prescription", appointmentId)
                    .header("X-User-Id", doctorId)
                    .header("X-User-Role", "DOCTOR");
            if (token != null && !token.isBlank()) {
                spec = spec.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            }
            Map<?, ?> saved = spec.contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(Map.class);
            model.addAttribute("issuedPrescription", saved);
            try {
                visitCompletion.savePrescriptionNotes(UUID.fromString(appointmentId),
                        form.getGeneralInstructions());
                model.addAttribute("saved", true);
            } catch (org.springframework.web.client.RestClientException ex) {
                model.addAttribute("errorMessage", "Prescription issued. Could not save the consultation notes.");
            }
        } catch (RestClientResponseException ex) {
            model.addAttribute("issuedPrescription", fetchByAppointment(doctorId, token, appointmentId));
            model.addAttribute("errorMessage", "Could not issue prescription (" + ex.getStatusCode().value() + ").");
        } catch (Exception ex) {
            model.addAttribute("issuedPrescription", fetchByAppointment(doctorId, token, appointmentId));
            model.addAttribute("errorMessage", "Medical service is unavailable right now.");
        }

        return "doctor/prescriptions";
    }

    @GetMapping("/doctor/prescriptions/{appointmentId}/done")
    public String returnFromCompletionLink(@PathVariable UUID appointmentId, RedirectAttributes redirect) {
        redirect.addAttribute("appointmentId", appointmentId);
        return "redirect:/doctor/prescriptions";
    }

    @PostMapping("/doctor/prescriptions/{appointmentId}/done")
    public String completeVisit(@AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID appointmentId, RedirectAttributes redirect) {
        if (user == null) {
            return "redirect:/login";
        }
        var result = visitCompletion.complete(appointmentId);
        if (result == VisitCompletionFacade.Result.COMPLETED) {
            return "redirect:/doctor/dashboard";
        }
        String message = switch (result) {
            case PRESCRIPTION_REQUIRED -> "Save the visit prescription before marking it done.";
            default -> "Could not finish the visit. Check the queue and retry.";
        };
        redirect.addFlashAttribute("errorMessage", message);
        redirect.addAttribute("appointmentId", appointmentId);
        return "redirect:/doctor/prescriptions";
    }

    @GetMapping("/patient/prescriptions/{prescriptionId}")
    public String viewPatientPrescription(
            @AuthenticationPrincipal AuthenticatedUser user,
            HttpSession session,
            @PathVariable String prescriptionId,
            Model model) {
        String patientId = resolveUserId(user, session, DEMO_PATIENT_ID);
        try {
            Map<?, ?> prescription = client.get()
                    .uri("/api/v1/medical/prescriptions/{id}", prescriptionId)
                    .header("X-User-Id", patientId)
                    .header("X-User-Role", "PATIENT")
                    .headers(headers -> {
                        if (user != null && user.accessToken() != null) headers.setBearerAuth(user.accessToken());
                    })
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
            @AuthenticationPrincipal AuthenticatedUser user,
            HttpSession session,
            @PathVariable String prescriptionId) {
        String patientId = resolveUserId(user, session, DEMO_PATIENT_ID);
        try {
            byte[] pdf = client.get()
                    .uri("/api/v1/medical/prescriptions/{id}/pdf", prescriptionId)
                    .header("X-User-Id", patientId)
                    .header("X-User-Role", "PATIENT")
                    .headers(headers -> {
                        if (user != null && user.accessToken() != null) headers.setBearerAuth(user.accessToken());
                    })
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

    @GetMapping("/doctor/prescriptions/{id}/pdf")
    public ResponseEntity<byte[]> doctorPdf(@AuthenticationPrincipal AuthenticatedUser doctor,
            @PathVariable UUID id) {
        if (doctor == null || doctor.accessToken() == null || !"DOCTOR".equals(doctor.role())) {
            return ResponseEntity.status(403).build();
        }
        try {
            byte[] pdf = client.get().uri("/api/v1/medical/prescriptions/{id}/pdf", id)
                    .headers(headers -> headers.setBearerAuth(doctor.accessToken()))
                    .retrieve().body(byte[].class);
            return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=prescription-" + id + ".pdf")
                    .body(pdf);
        } catch (RestClientResponseException ex) {
            return ResponseEntity.status(ex.getStatusCode()).build();
        }
    }

    private void addVisitDetails(Model model, AuthenticatedUser doctor, String appointmentId) {
        if (doctor == null || doctor.accessToken() == null) return;
        try {
            var reference = client.get().uri("/api/v1/appointments/{id}/reference", appointmentId)
                    .headers(headers -> headers.setBearerAuth(doctor.accessToken()))
                    .retrieve().body(Map.class);
            if (reference == null || !doctor.id().toString().equals(reference.get("doctorId"))) {
                model.addAttribute("visitUnavailable", true);
                return;
            }
            model.addAttribute("visitReference", reference.get("bookingReference"));
            var symptoms = client.get().uri("/api/v1/medical/appointments/{id}/symptoms", appointmentId)
                    .headers(headers -> headers.setBearerAuth(doctor.accessToken()))
                    .retrieve().body(Map.class);
            if (symptoms != null && symptoms.get("notes") instanceof String notes) {
                model.addAttribute("visitSymptoms", notes.lines().filter(line -> !line.isBlank()).toList());
            }
            var patient = client.get().uri("/api/v1/medical/patients/{id}", reference.get("patientId"))
                    .headers(headers -> headers.setBearerAuth(doctor.accessToken()))
                    .retrieve().body(Map.class);
            if (patient != null) model.addAttribute("visitPatientName", patient.get("fullName"));
        } catch (RestClientResponseException ex) {
            if (!model.containsAttribute("visitReference")) model.addAttribute("visitUnavailable", true);
        } catch (org.springframework.web.client.RestClientException ex) {
            model.addAttribute("visitDetailsError", "Some visit details are temporarily unavailable.");
        }
    }

    private Map<?, ?> fetchByAppointment(String doctorId, String token, String appointmentId) {
        try {
            var spec = client.get()
                    .uri("/api/v1/medical/appointments/{id}/prescription", appointmentId)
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

    private String resolveUserId(AuthenticatedUser user, HttpSession session, String fallback) {
        if (user != null && user.id() != null) {
            return user.id().toString();
        }
        return resolveUserId(session, fallback);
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
