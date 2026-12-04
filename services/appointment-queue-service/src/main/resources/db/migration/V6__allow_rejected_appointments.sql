ALTER TABLE appointments DROP CONSTRAINT chk_appointments_status;
ALTER TABLE appointments ADD CONSTRAINT chk_appointments_status CHECK (
    status IN ('BOOKED', 'ACCEPTED', 'REJECTED', 'CHECKED_IN', 'IN_QUEUE', 'COMPLETED', 'CANCELLED', 'NO_SHOW')
);

DROP INDEX uq_appointments_active_slot;
CREATE UNIQUE INDEX uq_appointments_active_slot
    ON appointments (doctor_id, appointment_date, slot_start)
    WHERE status NOT IN ('CANCELLED', 'REJECTED');
