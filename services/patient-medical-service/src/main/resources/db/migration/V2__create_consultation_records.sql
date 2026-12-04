-- Migration V2: Create consultation_records table in medical_db
-- Owned exclusively by patient-medical-service (no cross-service FKs)

CREATE TABLE IF NOT EXISTS consultation_records (
    id UUID PRIMARY KEY,
    appointment_id UUID NOT NULL UNIQUE,
    patient_identity_id UUID NOT NULL,
    doctor_identity_id UUID NOT NULL,
    chief_complaint VARCHAR(500) NOT NULL,
    clinical_notes VARCHAR(2000) NOT NULL,
    assessment VARCHAR(1000),
    follow_up_instructions VARCHAR(1000),
    visit_status VARCHAR(30) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_consultation_records_patient_identity_id
    ON consultation_records (patient_identity_id);

CREATE INDEX IF NOT EXISTS idx_consultation_records_doctor_identity_id
    ON consultation_records (doctor_identity_id);
