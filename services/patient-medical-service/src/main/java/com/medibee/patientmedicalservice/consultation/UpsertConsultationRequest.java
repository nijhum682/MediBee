package com.medibee.patientmedicalservice.consultation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request payload for creating or updating a doctor's consultation record.
 */
public record UpsertConsultationRequest(
        @NotBlank(message = "Chief complaint is required")
        @Size(max = 500, message = "Chief complaint must not exceed 500 characters")
        String chiefComplaint,

        @NotBlank(message = "Clinical notes are required")
        @Size(max = 2000, message = "Clinical notes must not exceed 2000 characters")
        String clinicalNotes,

        @Size(max = 1000, message = "Assessment must not exceed 1000 characters")
        String assessment,

        @Size(max = 1000, message = "Follow-up instructions must not exceed 1000 characters")
        String followUpInstructions,

        @Pattern(
                regexp = "^(IN_PROGRESS|COMPLETED)?$",
                message = "Visit status must be IN_PROGRESS or COMPLETED")
        String visitStatus
) {
}
