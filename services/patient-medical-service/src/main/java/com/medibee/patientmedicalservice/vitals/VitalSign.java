package com.medibee.patientmedicalservice.vitals;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Domain model for patient vital signs recorded against an authorized visit.
 */
public class VitalSign {

    private UUID id;
    private UUID appointmentId;
    private UUID patientIdentityId;
    private UUID doctorIdentityId;
    private UUID recordedByAssistantId;
    private int systolicBp;
    private int diastolicBp;
    private int pulseBpm;
    private BigDecimal temperatureCelsius;
    private BigDecimal weightKg;
    private String symptoms;
    private String notes;
    private Instant recordedAt;
    private Instant updatedAt;

    public VitalSign() {
    }

    public VitalSign(
            UUID id,
            UUID appointmentId,
            UUID patientIdentityId,
            UUID doctorIdentityId,
            UUID recordedByAssistantId,
            int systolicBp,
            int diastolicBp,
            int pulseBpm,
            BigDecimal temperatureCelsius,
            BigDecimal weightKg,
            String notes,
            Instant recordedAt,
            Instant updatedAt) {
        this(id, appointmentId, patientIdentityId, doctorIdentityId, recordedByAssistantId,
                systolicBp, diastolicBp, pulseBpm, temperatureCelsius, weightKg, null, notes, recordedAt, updatedAt);
    }

    public VitalSign(
            UUID id,
            UUID appointmentId,
            UUID patientIdentityId,
            UUID doctorIdentityId,
            UUID recordedByAssistantId,
            int systolicBp,
            int diastolicBp,
            int pulseBpm,
            BigDecimal temperatureCelsius,
            BigDecimal weightKg,
            String symptoms,
            String notes,
            Instant recordedAt,
            Instant updatedAt) {
        this.id = id;
        this.appointmentId = appointmentId;
        this.patientIdentityId = patientIdentityId;
        this.doctorIdentityId = doctorIdentityId;
        this.recordedByAssistantId = recordedByAssistantId;
        this.systolicBp = systolicBp;
        this.diastolicBp = diastolicBp;
        this.pulseBpm = pulseBpm;
        this.temperatureCelsius = temperatureCelsius;
        this.weightKg = weightKg;
        this.symptoms = symptoms;
        this.notes = notes;
        this.recordedAt = recordedAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getAppointmentId() { return appointmentId; }
    public void setAppointmentId(UUID appointmentId) { this.appointmentId = appointmentId; }

    public UUID getPatientIdentityId() { return patientIdentityId; }
    public void setPatientIdentityId(UUID patientIdentityId) { this.patientIdentityId = patientIdentityId; }

    public UUID getDoctorIdentityId() { return doctorIdentityId; }
    public void setDoctorIdentityId(UUID doctorIdentityId) { this.doctorIdentityId = doctorIdentityId; }

    public UUID getRecordedByAssistantId() { return recordedByAssistantId; }
    public void setRecordedByAssistantId(UUID recordedByAssistantId) { this.recordedByAssistantId = recordedByAssistantId; }

    public int getSystolicBp() { return systolicBp; }
    public void setSystolicBp(int systolicBp) { this.systolicBp = systolicBp; }

    public int getDiastolicBp() { return diastolicBp; }
    public void setDiastolicBp(int diastolicBp) { this.diastolicBp = diastolicBp; }

    public int getPulseBpm() { return pulseBpm; }
    public void setPulseBpm(int pulseBpm) { this.pulseBpm = pulseBpm; }

    public BigDecimal getTemperatureCelsius() { return temperatureCelsius; }
    public void setTemperatureCelsius(BigDecimal temperatureCelsius) { this.temperatureCelsius = temperatureCelsius; }

    public BigDecimal getWeightKg() { return weightKg; }
    public void setWeightKg(BigDecimal weightKg) { this.weightKg = weightKg; }

    public String getSymptoms() { return symptoms; }
    public void setSymptoms(String symptoms) { this.symptoms = symptoms; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public Instant getRecordedAt() { return recordedAt; }
    public void setRecordedAt(Instant recordedAt) { this.recordedAt = recordedAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
