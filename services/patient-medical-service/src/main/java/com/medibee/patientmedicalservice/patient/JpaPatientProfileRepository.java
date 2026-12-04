package com.medibee.patientmedicalservice.patient;

import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

/**
 * PostgreSQL/JPA-backed implementation of PatientProfileRepository.
 */
@Repository
@Profile("!local")
public class JpaPatientProfileRepository implements PatientProfileRepository {

    private final PatientProfileJpaRepository jpaRepository;

    public JpaPatientProfileRepository(PatientProfileJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Optional<PatientProfile> findByIdentityUserId(UUID identityUserId) {
        return jpaRepository.findByIdentityUserId(identityUserId).map(PatientProfileEntity::toDomain);
    }

    @Override
    public PatientProfile save(PatientProfile profile) {
        PatientProfileEntity saved = jpaRepository.save(PatientProfileEntity.fromDomain(profile));
        return saved.toDomain();
    }
}
