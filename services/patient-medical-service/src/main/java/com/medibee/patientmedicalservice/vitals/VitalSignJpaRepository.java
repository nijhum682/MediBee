package com.medibee.patientmedicalservice.vitals;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VitalSignJpaRepository extends JpaRepository<VitalSignEntity, UUID> {

    Optional<VitalSignEntity> findByAppointmentId(UUID appointmentId);

    List<VitalSignEntity> findByPatientIdentityIdOrderByRecordedAtDesc(UUID patientIdentityId);
}
