-- Queue sessions, serial entries, and auditable queue events for feature/serial-queue.

CREATE TABLE IF NOT EXISTS queue_sessions (
    id UUID PRIMARY KEY,
    doctor_id UUID NOT NULL,
    session_date DATE NOT NULL,
    status VARCHAR(24) NOT NULL,
    next_serial INTEGER NOT NULL DEFAULT 1,
    created_by UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_queue_session_doctor_date UNIQUE (doctor_id, session_date),
    CONSTRAINT chk_queue_session_status CHECK (status IN ('OPEN', 'CLOSED'))
);

CREATE TABLE IF NOT EXISTS queue_entries (
    id UUID PRIMARY KEY,
    session_id UUID NOT NULL REFERENCES queue_sessions (id),
    appointment_id UUID NOT NULL UNIQUE REFERENCES appointments (id),
    booking_reference VARCHAR(32) NOT NULL,
    doctor_id UUID NOT NULL,
    patient_id UUID NOT NULL,
    slot_start TIME NOT NULL,
    slot_end TIME NOT NULL,
    serial_number INTEGER NOT NULL,
    status VARCHAR(24) NOT NULL,
    called_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_queue_entry_session_serial UNIQUE (session_id, serial_number),
    CONSTRAINT chk_queue_entry_status CHECK (status IN ('WAITING', 'SERVING', 'SKIPPED', 'COMPLETED'))
);

CREATE INDEX IF NOT EXISTS idx_queue_entries_session_status_serial
    ON queue_entries (session_id, status, serial_number);

CREATE TABLE IF NOT EXISTS queue_events (
    id UUID PRIMARY KEY,
    session_id UUID NOT NULL REFERENCES queue_sessions (id),
    entry_id UUID,
    appointment_id UUID,
    serial_number INTEGER,
    event_type VARCHAR(32) NOT NULL,
    actor_id UUID NOT NULL,
    actor_role VARCHAR(24) NOT NULL,
    details VARCHAR(250),
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_queue_event_type CHECK (
        event_type IN ('SESSION_CREATED', 'SERIAL_ISSUED', 'CALLED_NEXT', 'SKIPPED', 'COMPLETED')
    )
);

CREATE INDEX IF NOT EXISTS idx_queue_events_session_occurred
    ON queue_events (session_id, occurred_at DESC);
