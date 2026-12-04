package com.medibee.patientmedicalservice.prescription;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrescriptionJpaRepository extends JpaRepository<PrescriptionEntity, UUID> {

    Optional<PrescriptionEntity> findByAppointmentId(UUID appointmentId);

    List<PrescriptionEntity> findByPatientIdentityIdOrderByIssuedAtDesc(UUID patientIdentityId);
}
