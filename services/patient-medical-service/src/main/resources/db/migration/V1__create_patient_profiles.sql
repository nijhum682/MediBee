-- Migration V1: Create patient_profiles table in medical_db
-- Owned exclusively by patient-medical-service (no cross-service FKs)

CREATE TABLE IF NOT EXISTS patient_profiles (
    id UUID PRIMARY KEY,
    identity_user_id UUID NOT NULL UNIQUE,
    full_name VARCHAR(120) NOT NULL,
    date_of_birth DATE,
    gender VARCHAR(20),
    blood_group VARCHAR(10),
    phone VARCHAR(30),
    address VARCHAR(255),
    emergency_contact_name VARCHAR(120),
    emergency_contact_phone VARCHAR(30),
    allergies VARCHAR(500),
    chronic_conditions VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_patient_profiles_identity_user_id
    ON patient_profiles (identity_user_id);
