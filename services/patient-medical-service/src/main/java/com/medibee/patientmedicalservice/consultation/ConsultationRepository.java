package com.medibee.patientmedicalservice.consultation;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence abstraction for consultation visit records.
 */
public interface ConsultationRepository {

    Optional<ConsultationRecord> findByAppointmentId(UUID appointmentId);

    List<ConsultationRecord> findByPatientIdentityId(UUID patientIdentityId);

    List<ConsultationRecord> findByDoctorIdentityId(UUID doctorIdentityId);

    ConsultationRecord save(ConsultationRecord record);
}
