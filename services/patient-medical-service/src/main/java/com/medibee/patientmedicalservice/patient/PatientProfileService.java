package com.medibee.patientmedicalservice.patient;

import com.medibee.patientmedicalservice.consultation.ConsultationRepository;
import com.medibee.patientmedicalservice.consultation.ConsultationResponse;
import com.medibee.patientmedicalservice.identity.IdentityVerificationClient;
import com.medibee.patientmedicalservice.prescription.PrescriptionRepository;
import com.medibee.patientmedicalservice.prescription.PrescriptionResponse;
import com.medibee.patientmedicalservice.patient.MedicalExceptions.BadRequestException;
import com.medibee.patientmedicalservice.patient.MedicalExceptions.ForbiddenException;
import com.medibee.patientmedicalservice.patient.MedicalExceptions.NotFoundException;
import com.medibee.patientmedicalservice.security.AuthenticatedUser;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Business rules and resource-level authorization for patient profiles.
 */
@Service
public class PatientProfileService {

    private final PatientProfileRepository repository;
    private final IdentityVerificationClient identityVerificationClient;
    private final ConsultationRepository consultationRepository;
    private final PrescriptionRepository prescriptionRepository;

    public PatientProfileService(
            PatientProfileRepository repository,
            IdentityVerificationClient identityVerificationClient,
            ConsultationRepository consultationRepository,
            PrescriptionRepository prescriptionRepository) {
        this.repository = repository;
        this.identityVerificationClient = identityVerificationClient;
        this.consultationRepository = consultationRepository;
        this.prescriptionRepository = prescriptionRepository;
    }

    public PatientProfileResponse getOwnProfile(AuthenticatedUser actor) {
        requirePatientRole(actor);
        PatientProfile profile = findOrInitializeOwnProfile(actor.userId())
                .orElseThrow(() -> new NotFoundException("Patient profile not found"));
        return PatientProfileResponse.from(profile);
    }

    public PatientProfileResponse getProfileByIdentityUserId(AuthenticatedUser actor, UUID targetIdentityUserId) {
        if (!actor.isPatient() && !actor.isDoctor() && !actor.isAdmin()) {
            throw new ForbiddenException("Access denied for role: " + actor.role());
        }
        if (actor.isPatient() && !actor.userId().equals(targetIdentityUserId)) {
            throw new ForbiddenException("Patients may only access their own profile");
        }
        if (!identityVerificationClient.verifyPatientIdentity(targetIdentityUserId)) {
            throw new BadRequestException("Invalid or inactive patient identity ID");
        }
        PatientProfile profile = repository.findByIdentityUserId(targetIdentityUserId)
                .orElseThrow(() -> new NotFoundException("Patient profile not found"));
        return PatientProfileResponse.from(profile);
    }

    public PatientProfileResponse upsertOwnProfile(AuthenticatedUser actor, UpsertPatientProfileRequest request) {
        requirePatientRole(actor);
        if (!identityVerificationClient.verifyPatientIdentity(actor.userId())) {
            throw new BadRequestException("Invalid or inactive patient identity ID");
        }

        Instant now = Instant.now();
        PatientProfile profile = repository.findByIdentityUserId(actor.userId())
                .orElseGet(() -> {
                    PatientProfile created = new PatientProfile();
                    created.setId(UUID.randomUUID());
                    created.setIdentityUserId(actor.userId());
                    created.setCreatedAt(now);
                    return created;
                });

        profile.setFullName(request.fullName().trim());
        profile.setDateOfBirth(request.dateOfBirth());
        profile.setGender(normalizeBlankToNull(request.gender()));
        profile.setBloodGroup(normalizeBlankToNull(request.bloodGroup()));
        profile.setPhone(normalizeBlankToNull(request.phone()));
        profile.setAddress(normalizeBlankToNull(request.address()));
        profile.setEmergencyContactName(normalizeBlankToNull(request.emergencyContactName()));
        profile.setEmergencyContactPhone(normalizeBlankToNull(request.emergencyContactPhone()));
        profile.setAllergies(normalizeBlankToNull(request.allergies()));
        profile.setChronicConditions(normalizeBlankToNull(request.chronicConditions()));
        profile.setUpdatedAt(now);

        return PatientProfileResponse.from(repository.save(profile));
    }

    public PatientHistoryResponse getOwnHistory(AuthenticatedUser actor) {
        requirePatientRole(actor);
        PatientProfileResponse profile = findOrInitializeOwnProfile(actor.userId())
                .map(PatientProfileResponse::from)
                .orElse(null);
        List<Object> visits = consultationRepository.findByPatientIdentityId(actor.userId()).stream()
                .map(ConsultationResponse::from)
                .map(Object.class::cast)
                .toList();
        List<Object> prescriptions = prescriptionRepository.findByPatientIdentityId(actor.userId()).stream()
                .map(PrescriptionResponse::from)
                .map(Object.class::cast)
                .toList();
        return new PatientHistoryResponse(actor.userId(), profile, visits, prescriptions);
    }

    private java.util.Optional<PatientProfile> findOrInitializeOwnProfile(UUID identityUserId) {
        return repository.findByIdentityUserId(identityUserId)
                .or(() -> identityVerificationClient.fetchPatientIdentity(identityUserId)
                        .map(summary -> {
                            Instant now = Instant.now();
                            PatientProfile initialized = new PatientProfile();
                            initialized.setId(UUID.randomUUID());
                            initialized.setIdentityUserId(identityUserId);
                            initialized.setFullName(summary.fullName());
                            initialized.setCreatedAt(now);
                            initialized.setUpdatedAt(now);
                            return repository.save(initialized);
                        }));
    }

    private void requirePatientRole(AuthenticatedUser actor) {
        if (!actor.isPatient()) {
            throw new ForbiddenException("Only patients can manage their own patient profile");
        }
    }

    private String normalizeBlankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
