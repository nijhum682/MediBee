package com.medibee.patientmedicalservice.consultation;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!local")
public class JpaConsultationRepository implements ConsultationRepository {

    private final ConsultationJpaRepository jpaRepository;

    public JpaConsultationRepository(ConsultationJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Optional<ConsultationRecord> findByAppointmentId(UUID appointmentId) {
        return jpaRepository.findByAppointmentId(appointmentId).map(ConsultationEntity::toDomain);
    }

    @Override
    public List<ConsultationRecord> findByPatientIdentityId(UUID patientIdentityId) {
        return jpaRepository.findByPatientIdentityIdOrderByCreatedAtDesc(patientIdentityId)
                .stream()
                .map(ConsultationEntity::toDomain)
                .toList();
    }

    @Override
    public List<ConsultationRecord> findByDoctorIdentityId(UUID doctorIdentityId) {
        return jpaRepository.findByDoctorIdentityIdOrderByUpdatedAtDesc(doctorIdentityId)
                .stream()
                .map(ConsultationEntity::toDomain)
                .toList();
    }

    @Override
    public ConsultationRecord save(ConsultationRecord record) {
        return jpaRepository.save(ConsultationEntity.fromDomain(record)).toDomain();
    }
}
