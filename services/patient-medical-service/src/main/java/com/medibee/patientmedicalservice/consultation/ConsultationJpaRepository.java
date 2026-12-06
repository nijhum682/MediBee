package com.medibee.patientmedicalservice.consultation;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConsultationJpaRepository extends JpaRepository<ConsultationEntity, UUID> {

    Optional<ConsultationEntity> findByAppointmentId(UUID appointmentId);

    List<ConsultationEntity> findByPatientIdentityIdOrderByCreatedAtDesc(UUID patientIdentityId);

    List<ConsultationEntity> findByDoctorIdentityIdOrderByUpdatedAtDesc(UUID doctorIdentityId);
}
