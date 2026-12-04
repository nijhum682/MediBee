package com.medibee.patientmedicalservice.prescription;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Request payload for issuing or updating an electronic prescription.
 */
public record IssuePrescriptionRequest(
        @Size(max = 500, message = "Diagnosis summary must not exceed 500 characters")
        String diagnosisSummary,

        @Size(max = 1000, message = "Investigations must not exceed 1000 characters")
        String investigations,

        @Size(max = 255, message = "Follow-up must not exceed 255 characters")
        String followUp,

        @Size(max = 1000, message = "General instructions must not exceed 1000 characters")
        String generalInstructions,

        @NotEmpty(message = "At least one medicine item is required")
        @Valid
        List<PrescriptionItemRequest> items
) {
    public record PrescriptionItemRequest(
            @NotBlank(message = "Medicine name is required")
            @Size(max = 150, message = "Medicine name must not exceed 150 characters")
            String medicineName,

            @NotBlank(message = "Dosage is required")
            @Size(max = 100, message = "Dosage must not exceed 100 characters")
            String dosage,

            @NotBlank(message = "Frequency is required")
            @Size(max = 100, message = "Frequency must not exceed 100 characters")
            String frequency,

            @NotBlank(message = "Duration is required")
            @Size(max = 100, message = "Duration must not exceed 100 characters")
            String duration,

            @Size(max = 500, message = "Instructions must not exceed 500 characters")
            String instructions
    ) {
    }
}
