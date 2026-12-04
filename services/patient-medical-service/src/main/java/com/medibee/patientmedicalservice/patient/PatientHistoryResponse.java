package com.medibee.patientmedicalservice.patient;

import java.util.List;
import java.util.UUID;

/**
 * Patient clinical history summary. Visits and prescriptions lists will be populated
 * by consultation-records and e-prescription features.
 */
public record PatientHistoryResponse(
        UUID identityUserId,
        PatientProfileResponse profile,
        List<Object> visits,
        List<Object> prescriptions
) {
}
