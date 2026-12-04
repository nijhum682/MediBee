package com.medibee.patientmedicalservice.consultation;

import com.medibee.patientmedicalservice.security.AuthenticatedUser;
import com.medibee.patientmedicalservice.security.RequestIdentityResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for consultation visits and authorized patient medical history.
 */
@RestController
@RequestMapping("/api/v1/medical")
public class ConsultationController {

    private final ConsultationService service;
    private final RequestIdentityResolver identityResolver;

    public ConsultationController(
            ConsultationService service,
            RequestIdentityResolver identityResolver) {
        this.service = service;
        this.identityResolver = identityResolver;
    }

    @PutMapping("/appointments/{appointmentId}/consultation")
    public ConsultationResponse upsertConsultation(
            HttpServletRequest request,
            @PathVariable UUID appointmentId,
            @Valid @RequestBody UpsertConsultationRequest body) {
        AuthenticatedUser actor = identityResolver.resolve(request);
        return service.upsertConsultation(actor, appointmentId, body);
    }

    @GetMapping("/appointments/{appointmentId}/consultation")
    public ConsultationResponse getConsultationByAppointment(
            HttpServletRequest request,
            @PathVariable UUID appointmentId) {
        AuthenticatedUser actor = identityResolver.resolve(request);
        return service.getConsultationByAppointment(actor, appointmentId);
    }

    @GetMapping("/patients/{patientIdentityId}/consultations")
    public List<ConsultationResponse> getConsultationsByPatient(
            HttpServletRequest request,
            @PathVariable UUID patientIdentityId) {
        AuthenticatedUser actor = identityResolver.resolve(request);
        return service.getConsultationsByPatient(actor, patientIdentityId);
    }

    @GetMapping("/doctors/me/consultations")
    public List<DoctorVisitHistoryResponse> getMyCompletedConsultations(HttpServletRequest request) {
        AuthenticatedUser actor = identityResolver.resolve(request);
        return service.getDoctorCompletedVisits(actor);
    }
}
