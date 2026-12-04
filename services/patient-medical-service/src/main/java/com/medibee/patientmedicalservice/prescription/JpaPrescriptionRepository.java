package com.medibee.patientmedicalservice.prescription;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!local")
public class JpaPrescriptionRepository implements PrescriptionRepository {

    private final PrescriptionJpaRepository jpaRepository;

    public JpaPrescriptionRepository(PrescriptionJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Optional<Prescription> findById(UUID id) {
        return jpaRepository.findById(id).map(PrescriptionEntity::toDomain);
    }

    @Override
    public Optional<Prescription> findByAppointmentId(UUID appointmentId) {
        return jpaRepository.findByAppointmentId(appointmentId).map(PrescriptionEntity::toDomain);
    }

    @Override
    public List<Prescription> findByPatientIdentityId(UUID patientIdentityId) {
        return jpaRepository.findByPatientIdentityIdOrderByIssuedAtDesc(patientIdentityId)
                .stream()
                .map(PrescriptionEntity::toDomain)
                .toList();
    }

    @Override
    public Prescription save(Prescription prescription) {
        return jpaRepository.save(PrescriptionEntity.fromDomain(prescription)).toDomain();
    }
}
