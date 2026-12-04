package com.medibee.patientmedicalservice.patient;

import java.util.Optional;
import java.util.UUID;

/**
 * Persistence abstraction for patient profiles (Dependency Inversion Principle).
 */
public interface PatientProfileRepository {

    Optional<PatientProfile> findByIdentityUserId(UUID identityUserId);

    PatientProfile save(PatientProfile profile);
}
