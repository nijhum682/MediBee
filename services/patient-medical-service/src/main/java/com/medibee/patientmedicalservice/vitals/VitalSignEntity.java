package com.medibee.patientmedicalservice.vitals;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "vital_signs")
public class VitalSignEntity {

    @Id
    private UUID id;

    @Column(name = "appointment_id", nullable = false, unique = true)
    private UUID appointmentId;

    @Column(name = "patient_identity_id", nullable = false)
    private UUID patientIdentityId;

    @Column(name = "doctor_identity_id", nullable = false)
    private UUID doctorIdentityId;

    @Column(name = "recorded_by_assistant_id", nullable = false)
    private UUID recordedByAssistantId;

    @Column(name = "systolic_bp", nullable = false)
    private int systolicBp;

    @Column(name = "diastolic_bp", nullable = false)
    private int diastolicBp;

    @Column(name = "pulse_bpm", nullable = false)
    private int pulseBpm;

    @Column(name = "temperature_celsius", nullable = false, precision = 4, scale = 1)
    private BigDecimal temperatureCelsius;

    @Column(name = "weight_kg", nullable = false, precision = 5, scale = 2)
    private BigDecimal weightKg;

    @Column(length = 1000)
    private String symptoms;

    @Column(length = 500)
    private String notes;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected VitalSignEntity() {
    }

    public static VitalSignEntity fromDomain(VitalSign v) {
        VitalSignEntity entity = new VitalSignEntity();
        entity.id = v.getId();
        entity.appointmentId = v.getAppointmentId();
        entity.patientIdentityId = v.getPatientIdentityId();
        entity.doctorIdentityId = v.getDoctorIdentityId();
        entity.recordedByAssistantId = v.getRecordedByAssistantId();
        entity.systolicBp = v.getSystolicBp();
        entity.diastolicBp = v.getDiastolicBp();
        entity.pulseBpm = v.getPulseBpm();
        entity.temperatureCelsius = v.getTemperatureCelsius();
        entity.weightKg = v.getWeightKg();
        entity.symptoms = v.getSymptoms();
        entity.notes = v.getNotes();
        entity.recordedAt = v.getRecordedAt();
        entity.updatedAt = v.getUpdatedAt();
        return entity;
    }

    public VitalSign toDomain() {
        return new VitalSign(
                id,
                appointmentId,
                patientIdentityId,
                doctorIdentityId,
                recordedByAssistantId,
                systolicBp,
                diastolicBp,
                pulseBpm,
                temperatureCelsius,
                weightKg,
                symptoms,
                notes,
                recordedAt,
                updatedAt);
    }
}
