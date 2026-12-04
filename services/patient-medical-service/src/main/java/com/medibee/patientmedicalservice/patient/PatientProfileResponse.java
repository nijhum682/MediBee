package com.medibee.patientmedicalservice.patient;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Response representation of a patient profile.
 */
public record PatientProfileResponse(
        UUID id,
        UUID identityUserId,
        String fullName,
        LocalDate dateOfBirth,
        String gender,
        String bloodGroup,
        String phone,
        String address,
        String emergencyContactName,
        String emergencyContactPhone,
        String allergies,
        String chronicConditions,
        Instant createdAt,
        Instant updatedAt
) {
    public static PatientProfileResponse from(PatientProfile profile) {
        return new PatientProfileResponse(
                profile.getId(),
                profile.getIdentityUserId(),
                profile.getFullName(),
                profile.getDateOfBirth(),
                profile.getGender(),
                profile.getBloodGroup(),
                profile.getPhone(),
                profile.getAddress(),
                profile.getEmergencyContactName(),
                profile.getEmergencyContactPhone(),
                profile.getAllergies(),
                profile.getChronicConditions(),
                profile.getCreatedAt(),
                profile.getUpdatedAt());
    }
}
