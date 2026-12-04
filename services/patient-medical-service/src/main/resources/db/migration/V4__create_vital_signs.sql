-- Migration V4: Create vital_signs table in medical_db
-- Owned exclusively by patient-medical-service (no cross-service FKs)

CREATE TABLE IF NOT EXISTS vital_signs (
    id UUID PRIMARY KEY,
    appointment_id UUID NOT NULL UNIQUE,
    patient_identity_id UUID NOT NULL,
    doctor_identity_id UUID NOT NULL,
    recorded_by_assistant_id UUID NOT NULL,
    systolic_bp INTEGER NOT NULL,
    diastolic_bp INTEGER NOT NULL,
    pulse_bpm INTEGER NOT NULL,
    temperature_celsius NUMERIC(4, 1) NOT NULL,
    weight_kg NUMERIC(5, 2) NOT NULL,
    notes VARCHAR(500),
    recorded_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_vital_signs_patient_identity_id
    ON vital_signs (patient_identity_id);
