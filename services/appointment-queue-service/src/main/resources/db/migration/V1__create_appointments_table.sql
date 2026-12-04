-- Schema migration for appointment_db (owned by appointment-queue-service)
-- Stores only UUID references for doctor_id and patient_id (no cross-service joins/FKs).

CREATE TABLE IF NOT EXISTS appointments (
    id UUID PRIMARY KEY,
    doctor_id UUID NOT NULL,
    patient_id UUID NOT NULL,
    appointment_date DATE NOT NULL,
    slot_start TIME NOT NULL,
    slot_end TIME NOT NULL,
    time_zone VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_appointments_slot_order CHECK (slot_end > slot_start),
    CONSTRAINT chk_appointments_status CHECK (
        status IN ('BOOKED', 'CHECKED_IN', 'IN_QUEUE', 'COMPLETED', 'CANCELLED', 'NO_SHOW')
    )
);

CREATE INDEX IF NOT EXISTS idx_appointments_doctor_date
    ON appointments (doctor_id, appointment_date);

CREATE UNIQUE INDEX IF NOT EXISTS uq_appointments_active_slot
    ON appointments (doctor_id, appointment_date, slot_start)
    WHERE status <> 'CANCELLED';
