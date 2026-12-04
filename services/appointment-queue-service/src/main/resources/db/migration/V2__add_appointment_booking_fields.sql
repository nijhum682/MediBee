-- Add booking reference, visit reason, and cancellation tracking for feature/appointment-booking.

ALTER TABLE appointments
    ADD COLUMN IF NOT EXISTS booking_reference VARCHAR(32) NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS reason VARCHAR(250),
    ADD COLUMN IF NOT EXISTS cancelled_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS cancellation_reason VARCHAR(250);

CREATE UNIQUE INDEX IF NOT EXISTS uq_appointments_booking_reference
    ON appointments (booking_reference);

CREATE INDEX IF NOT EXISTS idx_appointments_patient_date
    ON appointments (patient_id, appointment_date DESC, slot_start DESC);
