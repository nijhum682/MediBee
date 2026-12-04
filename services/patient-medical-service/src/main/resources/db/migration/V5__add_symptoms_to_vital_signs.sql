-- Migration V5: Add patient-reported symptoms list to vital_signs
ALTER TABLE vital_signs
    ADD COLUMN IF NOT EXISTS symptoms VARCHAR(1000);
