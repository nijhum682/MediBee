package com.medibee.patientmedicalservice.prescription;

import java.util.UUID;

/**
 * Individual prescribed medicine item.
 */
public record PrescriptionItem(
        UUID id,
        String medicineName,
        String dosage,
        String frequency,
        String duration,
        String instructions,
        int sortOrder
) {
}
