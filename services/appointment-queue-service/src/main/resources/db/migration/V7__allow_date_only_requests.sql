ALTER TABLE appointments ALTER COLUMN slot_start DROP NOT NULL;
ALTER TABLE appointments ALTER COLUMN slot_end DROP NOT NULL;
ALTER TABLE appointments ADD CONSTRAINT chk_appointment_slot_pair CHECK (
    (slot_start IS NOT NULL AND slot_end IS NOT NULL)
    OR (slot_start IS NULL AND slot_end IS NULL AND status IN ('BOOKED', 'REJECTED', 'CANCELLED'))
);
