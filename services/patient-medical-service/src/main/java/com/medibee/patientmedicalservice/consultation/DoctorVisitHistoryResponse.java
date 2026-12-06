package com.medibee.patientmedicalservice.consultation;

import java.time.Instant;
import java.util.UUID;

/**
 * Doctor's completed visit history item with optional linked prescription ID.
 */
public record DoctorVisitHistoryResponse(
        UUID consultationId,
        UUID appointmentId,
        UUID patientIdentityId,
        UUID doctorIdentityId,
        String chiefComplaint,
        String assessment,
        String visitStatus,
        UUID prescriptionId,
        Instant updatedAt) {
}
