package com.medibee.patientmedicalservice.prescription;

import com.medibee.patientmedicalservice.security.AuthenticatedUser;
import com.medibee.patientmedicalservice.security.RequestIdentityResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for issuing, viewing, and downloading electronic prescriptions as PDF.
 */
@RestController
@RequestMapping("/api/v1/medical")
public class PrescriptionController {

    private final PrescriptionService service;
    private final RequestIdentityResolver identityResolver;

    public PrescriptionController(
            PrescriptionService service,
            RequestIdentityResolver identityResolver) {
        this.service = service;
        this.identityResolver = identityResolver;
    }

    @PutMapping("/appointments/{appointmentId}/prescription")
    public PrescriptionResponse issuePrescription(
            HttpServletRequest request,
            @PathVariable UUID appointmentId,
            @Valid @RequestBody IssuePrescriptionRequest body) {
        AuthenticatedUser actor = identityResolver.resolve(request);
        return service.issuePrescription(actor, appointmentId, body);
    }

    @GetMapping("/appointments/{appointmentId}/prescription")
    public PrescriptionResponse getPrescriptionByAppointment(
            HttpServletRequest request,
            @PathVariable UUID appointmentId) {
        AuthenticatedUser actor = identityResolver.resolve(request);
        return service.getPrescriptionByAppointment(actor, appointmentId);
    }

    @GetMapping("/prescriptions/{prescriptionId}")
    public PrescriptionResponse getPrescriptionById(
            HttpServletRequest request,
            @PathVariable UUID prescriptionId) {
        AuthenticatedUser actor = identityResolver.resolve(request);
        return service.getPrescriptionById(actor, prescriptionId);
    }

    @GetMapping("/prescriptions/{prescriptionId}/pdf")
    public ResponseEntity<byte[]> downloadPrescriptionPdf(
            HttpServletRequest request,
            @PathVariable UUID prescriptionId) {
        AuthenticatedUser actor = identityResolver.resolve(request);
        byte[] pdfBytes = service.renderPrescriptionPdf(actor, prescriptionId);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"prescription-" + prescriptionId + ".pdf\"")
                .body(pdfBytes);
    }

    @GetMapping("/patients/{patientIdentityId}/prescriptions")
    public List<PrescriptionResponse> getPrescriptionsByPatient(
            HttpServletRequest request,
            @PathVariable UUID patientIdentityId) {
        AuthenticatedUser actor = identityResolver.resolve(request);
        return service.getPrescriptionsByPatient(actor, patientIdentityId);
    }
}
