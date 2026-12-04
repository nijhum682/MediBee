package com.medibee.patientmedicalservice.vitals;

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
 * REST endpoints for recording and viewing visit vital signs.
 */
@RestController
@RequestMapping("/api/v1/medical")
public class VitalSignController {

    private final VitalSignService service;
    private final RequestIdentityResolver identityResolver;

    public VitalSignController(
            VitalSignService service,
            RequestIdentityResolver identityResolver) {
        this.service = service;
        this.identityResolver = identityResolver;
    }

    @PutMapping("/appointments/{appointmentId}/vitals")
    public VitalSignResponse recordVitals(
            HttpServletRequest request,
            @PathVariable UUID appointmentId,
            @Valid @RequestBody UpsertVitalSignRequest body) {
        AuthenticatedUser actor = identityResolver.resolve(request);
        return service.recordVitals(actor, appointmentId, body);
    }

    @GetMapping("/appointments/{appointmentId}/vitals")
    public VitalSignResponse getVitalsByAppointment(
            HttpServletRequest request,
            @PathVariable UUID appointmentId) {
        AuthenticatedUser actor = identityResolver.resolve(request);
        return service.getVitalsByAppointment(actor, appointmentId);
    }

    @GetMapping("/patients/{patientIdentityId}/vitals")
    public List<VitalSignResponse> getVitalsByPatient(
            HttpServletRequest request,
            @PathVariable UUID patientIdentityId) {
        AuthenticatedUser actor = identityResolver.resolve(request);
        return service.getVitalsByPatient(actor, patientIdentityId);
    }
}
