package com.medibee.patientmedicalservice.patient;

import com.medibee.patientmedicalservice.security.AuthenticatedUser;
import com.medibee.patientmedicalservice.security.RequestIdentityResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for patient profile and clinical history under /api/v1/medical/patients.
 */
@RestController
@RequestMapping("/api/v1/medical/patients")
public class PatientProfileController {

    private final PatientProfileService service;
    private final RequestIdentityResolver identityResolver;

    public PatientProfileController(
            PatientProfileService service,
            RequestIdentityResolver identityResolver) {
        this.service = service;
        this.identityResolver = identityResolver;
    }

    @GetMapping("/me")
    public PatientProfileResponse getOwnProfile(HttpServletRequest request) {
        AuthenticatedUser actor = identityResolver.resolve(request);
        return service.getOwnProfile(actor);
    }

    @PutMapping("/me")
    public PatientProfileResponse upsertOwnProfile(
            HttpServletRequest request,
            @Valid @RequestBody UpsertPatientProfileRequest body) {
        AuthenticatedUser actor = identityResolver.resolve(request);
        return service.upsertOwnProfile(actor, body);
    }

    @GetMapping("/{identityUserId}")
    public PatientProfileResponse getProfileByIdentityUserId(
            HttpServletRequest request,
            @PathVariable UUID identityUserId) {
        AuthenticatedUser actor = identityResolver.resolve(request);
        return service.getProfileByIdentityUserId(actor, identityUserId);
    }

    @GetMapping("/me/history")
    public PatientHistoryResponse getOwnHistory(HttpServletRequest request) {
        AuthenticatedUser actor = identityResolver.resolve(request);
        return service.getOwnHistory(actor);
    }
}
