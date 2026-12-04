-- Add check-in timestamp and staff UUID tracking for feature/patient-check-in.

ALTER TABLE appointments
    ADD COLUMN IF NOT EXISTS checked_in_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS checked_in_by UUID;

CREATE INDEX IF NOT EXISTS idx_appointments_date_status
    ON appointments (appointment_date, status, slot_start);
