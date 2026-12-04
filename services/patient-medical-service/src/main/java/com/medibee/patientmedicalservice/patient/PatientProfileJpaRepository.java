package com.medibee.patientmedicalservice.patient;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository active when JPA/PostgreSQL is enabled.
 */
public interface PatientProfileJpaRepository extends JpaRepository<PatientProfileEntity, UUID> {

    Optional<PatientProfileEntity> findByIdentityUserId(UUID identityUserId);
}
