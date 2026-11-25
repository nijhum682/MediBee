package com.medibee.patientmedicalservice.vitals;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Response payload for recorded vital signs including formatted unit labels.
 */
public record VitalSignResponse(
        UUID id,
        UUID appointmentId,
        UUID patientIdentityId,
        UUID doctorIdentityId,
        UUID recordedByAssistantId,
        int systolicBp,
        int diastolicBp,
        String bloodPressureDisplay,
        int pulseBpm,
        BigDecimal temperatureCelsius,
        BigDecimal weightKg,
        String notes,
        Instant recordedAt,
        Instant updatedAt
) {
    public static VitalSignResponse from(VitalSign v) {
        return new VitalSignResponse(
                v.getId(),
                v.getAppointmentId(),
                v.getPatientIdentityId(),
                v.getDoctorIdentityId(),
                v.getRecordedByAssistantId(),
                v.getSystolicBp(),
                v.getDiastolicBp(),
                v.getSystolicBp() + "/" + v.getDiastolicBp() + " mmHg",
                v.getPulseBpm(),
                v.getTemperatureCelsius(),
                v.getWeightKg(),
                v.getNotes(),
                v.getRecordedAt(),
                v.getUpdatedAt());
    }
}
