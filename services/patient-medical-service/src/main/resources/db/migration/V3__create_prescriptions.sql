-- Migration V3: Create prescriptions and prescription_items tables in medical_db
-- Owned exclusively by patient-medical-service (1:M relationship, no cross-service FKs)

CREATE TABLE IF NOT EXISTS prescriptions (
    id UUID PRIMARY KEY,
    appointment_id UUID NOT NULL UNIQUE,
    patient_identity_id UUID NOT NULL,
    doctor_identity_id UUID NOT NULL,
    diagnosis_summary VARCHAR(500),
    investigations VARCHAR(1000),
    follow_up VARCHAR(255),
    general_instructions VARCHAR(1000),
    issued_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE IF NOT EXISTS prescription_items (
    id UUID PRIMARY KEY,
    prescription_id UUID NOT NULL REFERENCES prescriptions(id) ON DELETE CASCADE,
    medicine_name VARCHAR(150) NOT NULL,
    dosage VARCHAR(100) NOT NULL,
    frequency VARCHAR(100) NOT NULL,
    duration VARCHAR(100) NOT NULL,
    instructions VARCHAR(500),
    sort_order INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_prescriptions_patient_identity_id
    ON prescriptions (patient_identity_id);

CREATE INDEX IF NOT EXISTS idx_prescription_items_prescription_id
    ON prescription_items (prescription_id);
