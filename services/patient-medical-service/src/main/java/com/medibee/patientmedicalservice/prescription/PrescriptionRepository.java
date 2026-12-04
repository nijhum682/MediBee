package com.medibee.patientmedicalservice.prescription;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence abstraction for electronic prescriptions.
 */
public interface PrescriptionRepository {

    Optional<Prescription> findById(UUID id);

    Optional<Prescription> findByAppointmentId(UUID appointmentId);

    List<Prescription> findByPatientIdentityId(UUID patientIdentityId);

    Prescription save(Prescription prescription);
}
