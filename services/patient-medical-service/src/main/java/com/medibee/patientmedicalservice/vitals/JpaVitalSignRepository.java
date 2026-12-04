package com.medibee.patientmedicalservice.vitals;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!local")
public class JpaVitalSignRepository implements VitalSignRepository {

    private final VitalSignJpaRepository jpaRepository;

    public JpaVitalSignRepository(VitalSignJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Optional<VitalSign> findByAppointmentId(UUID appointmentId) {
        return jpaRepository.findByAppointmentId(appointmentId).map(VitalSignEntity::toDomain);
    }

    @Override
    public List<VitalSign> findByPatientIdentityId(UUID patientIdentityId) {
        return jpaRepository.findByPatientIdentityIdOrderByRecordedAtDesc(patientIdentityId)
                .stream()
                .map(VitalSignEntity::toDomain)
                .toList();
    }

    @Override
    public VitalSign save(VitalSign vitalSign) {
        return jpaRepository.save(VitalSignEntity.fromDomain(vitalSign)).toDomain();
    }
}
