package com.medibee.patientmedicalservice.vitals;

import com.medibee.patientmedicalservice.prescription.PrescriptionResponse;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Response payload for recorded vital signs and patient-reported symptoms.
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
        String symptoms,
        List<String> symptomsList,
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
                v.getSymptoms(),
                PrescriptionResponse.splitLines(v.getSymptoms()),
                v.getNotes(),
                v.getRecordedAt(),
                v.getUpdatedAt());
    }
}
