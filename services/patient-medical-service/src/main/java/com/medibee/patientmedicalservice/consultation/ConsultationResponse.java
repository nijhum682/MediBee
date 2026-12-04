package com.medibee.patientmedicalservice.consultation;

import java.time.Instant;
import java.util.UUID;

/**
 * Response representation of a consultation visit record.
 */
public record ConsultationResponse(
        UUID id,
        UUID appointmentId,
        UUID patientIdentityId,
        UUID doctorIdentityId,
        String chiefComplaint,
        String clinicalNotes,
        String assessment,
        String followUpInstructions,
        String visitStatus,
        Instant createdAt,
        Instant updatedAt
) {
    public static ConsultationResponse from(ConsultationRecord record) {
        return new ConsultationResponse(
                record.getId(),
                record.getAppointmentId(),
                record.getPatientIdentityId(),
                record.getDoctorIdentityId(),
                record.getChiefComplaint(),
                record.getClinicalNotes(),
                record.getAssessment(),
                record.getFollowUpInstructions(),
                record.getVisitStatus(),
                record.getCreatedAt(),
                record.getUpdatedAt());
    }
}
