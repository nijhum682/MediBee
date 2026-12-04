package com.medibee.patientmedicalservice.vitals;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VitalSignRepository {

    Optional<VitalSign> findByAppointmentId(UUID appointmentId);

    List<VitalSign> findByPatientIdentityId(UUID patientIdentityId);

    VitalSign save(VitalSign vitalSign);
}
