package com.medibee.webapp.prescription;

import com.medibee.webapp.appointments.PatientSessionHelper;
import com.medibee.webapp.appointments.QueueGatewayClient;
import com.medibee.webapp.appointments.QueueGatewayClient.BoardResult;
import com.medibee.webapp.appointments.QueueGatewayClient.EntryActionResult;
import com.medibee.webapp.appointments.QueueGatewayClient.QueueEntryView;
import com.medibee.webapp.appointments.StaffSessionHelper;
import com.medibee.webapp.patient.PatientClinicalFacade;
import com.medibee.webapp.prescription.PrescriptionForm.ItemRow;
import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import java.time.LocalDate;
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
import org.springframework.security.core.Authentication;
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
 * Doctor e-prescription issuance (with queue completion) and patient prescription viewer/PDF routes.
 */
@Controller
public class PrescriptionPortalController {

    private static final String DEMO_DOCTOR_ID = "22222222-2222-2222-2222-222222222222";
    private static final String DEMO_PATIENT_ID = "11111111-1111-1111-1111-111111111111";
    private static final String DEMO_APPOINTMENT_ID = "44444444-4444-4444-4444-444444444444";

    private final RestClient client;
    private final QueueGatewayClient queueGatewayClient;
    private final PatientClinicalFacade patientClinicalFacade;
    private final PatientSessionHelper patientSessionHelper;
    private final StaffSessionHelper staffSessionHelper;

    public PrescriptionPortalController(
            @Value("${medibee.gateway-url}") String gatewayUrl,
            QueueGatewayClient queueGatewayClient,
            PatientClinicalFacade patientClinicalFacade,
            PatientSessionHelper patientSessionHelper,
            StaffSessionHelper staffSessionHelper) {
        var factory = new JdkClientHttpRequestFactory(
                java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(4));
        this.client = RestClient.builder().baseUrl(gatewayUrl).requestFactory(factory).build();
        this.queueGatewayClient = queueGatewayClient;
        this.patientClinicalFacade = patientClinicalFacade;
        this.patientSessionHelper = patientSessionHelper;
        this.staffSessionHelper = staffSessionHelper;
    }

    @GetMapping("/doctor/prescriptions")
    public String doctorPrescriptionPage(
            Authentication authentication,
            HttpSession session,
            @RequestParam(required = false) String appointmentId,
            @RequestParam(required = false) String entryId,
            Model model) {
        String doctorId = resolveDoctorId(authentication, session);
        String targetAppointmentId = (appointmentId == null || appointmentId.isBlank())
                ? DEMO_APPOINTMENT_ID
                : appointmentId.trim();

        PrescriptionForm form = new PrescriptionForm();
        form.setAppointmentId(targetAppointmentId);
        form.setEntryId(entryId);

        Map<?, ?> existing = fetchByAppointment(doctorId, targetAppointmentId);
        if (existing != null) {
            form.setDiagnosisSummary(asString(existing.get("diagnosisSummary")));
            form.setFollowUp(asString(existing.get("followUp")));
            form.setGeneralInstructions(asString(existing.get("generalInstructions")));
            if (existing.get("investigations") instanceof List<?> inv && !inv.isEmpty()) {
                form.setInvestigations(String.join(", ", inv.stream().map(Object::toString).toList()));
            }
        }

        populateDoctorContext(model, doctorId, targetAppointmentId, existing);
        model.addAttribute("prescriptionForm", form);
        return "doctor/prescriptions";
    }

    @PostMapping("/doctor/prescriptions")
    public String issuePrescriptionAndComplete(
            Authentication authentication,
            HttpSession session,
            @ModelAttribute("prescriptionForm") PrescriptionForm form,
            Model model) {
        String doctorId = resolveDoctorId(authentication, session);
        String targetAppointmentId = form.getAppointmentId() == null ? "" : form.getAppointmentId().trim();

        if (targetAppointmentId.isEmpty()) {
            model.addAttribute("errorMessage", "Appointment ID is required.");
            populateDoctorContext(model, doctorId, DEMO_APPOINTMENT_ID, null);
            return "doctor/prescriptions";
        }
        try {
            UUID.fromString(targetAppointmentId);
        } catch (IllegalArgumentException ex) {
            model.addAttribute("errorMessage", "Invalid Appointment ID format.");
            populateDoctorContext(model, doctorId, DEMO_APPOINTMENT_ID, null);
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
                    populateDoctorContext(model, doctorId, targetAppointmentId, null);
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
            populateDoctorContext(model, doctorId, targetAppointmentId, null);
            return "doctor/prescriptions";
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("diagnosisSummary", form.getDiagnosisSummary());
        payload.put("investigations", form.getInvestigations());
        payload.put("followUp", form.getFollowUp());
        payload.put("generalInstructions", form.getGeneralInstructions());
        payload.put("items", validItems);

        Map<?, ?> saved;
        try {
            saved = client.put()
                    .uri("/api/v1/medical/appointments/{id}/prescription", targetAppointmentId)
                    .header("X-User-Id", doctorId)
                    .header("X-User-Role", "DOCTOR")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(Map.class);
        } catch (RestClientResponseException ex) {
            model.addAttribute("errorMessage",
                    "Prescription save failed (" + ex.getStatusCode().value() + "). Visit remains open; you can retry safely.");
            populateDoctorContext(model, doctorId, targetAppointmentId, null);
            return "doctor/prescriptions";
        } catch (Exception ex) {
            model.addAttribute("errorMessage",
                    "Medical service is unavailable right now. Visit remains open; you can retry safely.");
            populateDoctorContext(model, doctorId, targetAppointmentId, null);
            return "doctor/prescriptions";
        }

        UUID queueEntryId = resolveQueueEntryId(doctorId, targetAppointmentId, form.getEntryId());
        if (queueEntryId != null) {
            EntryActionResult completion = queueGatewayClient.completeEntry(
                    UUID.fromString(doctorId), "DOCTOR", queueEntryId, "Prescription issued");
            if (completion.errorMessage() != null) {
                model.addAttribute("warningMessage",
                        "Prescription saved, but queue completion failed (" + completion.errorMessage()
                                + "). Retrying Done will update the existing prescription without creating duplicates.");
            } else {
                model.addAttribute("completedVisit", true);
            }
        }

        model.addAttribute("saved", true);
        populateDoctorContext(model, doctorId, targetAppointmentId, saved);
        return "doctor/prescriptions";
    }

    @GetMapping("/patient/prescriptions")
    public String listPatientPrescriptions(Authentication authentication, HttpSession session, Model model) {
        UUID patientId = resolvePatientId(authentication, session);
        model.addAttribute("prescriptions", patientClinicalFacade.listOwnPrescriptions(patientId));
        return "patient/prescriptions-list";
    }

    @GetMapping("/patient/prescriptions/{prescriptionId}")
    public String viewPatientPrescription(
            Authentication authentication,
            HttpSession session,
            @PathVariable String prescriptionId,
            Model model) {
        String patientId = resolvePatientId(authentication, session).toString();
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
            Authentication authentication,
            HttpSession session,
            @PathVariable String prescriptionId) {
        String patientId = resolvePatientId(authentication, session).toString();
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

    private void populateDoctorContext(Model model, String doctorId, String appointmentId, Map<?, ?> issued) {
        model.addAttribute("issuedPrescription", issued);
        model.addAttribute("visitVitals", fetchVitals(doctorId, appointmentId));

        List<QueueEntryView> upcoming = new ArrayList<>();
        List<QueueEntryView> previous = new ArrayList<>();
        try {
            BoardResult board = queueGatewayClient.fetchCurrentBoard(
                    UUID.fromString(doctorId), "DOCTOR", LocalDate.now());
            if (board.board() != null && board.board().entries() != null) {
                for (QueueEntryView entry : board.board().entries()) {
                    if ("COMPLETED".equalsIgnoreCase(entry.status())) {
                        previous.add(entry);
                    } else {
                        upcoming.add(entry);
                    }
                }
            }
        } catch (Exception ignored) {
        }
        model.addAttribute("upcomingPatients", upcoming);
        model.addAttribute("previousPatients", previous);
    }

    private UUID resolveQueueEntryId(String doctorId, String appointmentId, String explicitEntryId) {
        if (explicitEntryId != null && !explicitEntryId.isBlank()) {
            try {
                return UUID.fromString(explicitEntryId.trim());
            } catch (IllegalArgumentException ignored) {
            }
        }
        try {
            BoardResult board = queueGatewayClient.fetchCurrentBoard(
                    UUID.fromString(doctorId), "DOCTOR", LocalDate.now());
            if (board.board() != null && board.board().entries() != null) {
                return board.board().entries().stream()
                        .filter(e -> appointmentId.equals(e.appointmentId().toString())
                                && !"COMPLETED".equalsIgnoreCase(e.status()))
                        .map(QueueEntryView::entryId)
                        .findFirst()
                        .orElse(null);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private Map<?, ?> fetchVitals(String doctorId, String appointmentId) {
        try {
            return client.get()
                    .uri("/api/v1/medical/appointments/{id}/vitals", appointmentId)
                    .header("X-User-Id", doctorId)
                    .header("X-User-Role", "DOCTOR")
                    .retrieve()
                    .body(Map.class);
        } catch (Exception ex) {
            return null;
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

    private String resolveDoctorId(Authentication authentication, HttpSession session) {
        return staffSessionHelper.resolveQueueOperator(authentication, session)
                .map(p -> p.staffId().toString())
                .orElseGet(() -> {
                    Object userId = session.getAttribute("MEDIBEE_USER_ID");
                    return userId != null ? userId.toString() : DEMO_DOCTOR_ID;
                });
    }

    private UUID resolvePatientId(Authentication authentication, HttpSession session) {
        return patientSessionHelper.resolvePatientId(authentication, session)
                .orElseGet(() -> {
                    Object userId = session.getAttribute("MEDIBEE_USER_ID");
                    return userId != null ? UUID.fromString(userId.toString()) : UUID.fromString(DEMO_PATIENT_ID);
                });
    }

    private String asString(Object value) {
        return value == null ? null : value.toString();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
