ALTER TABLE appointments DROP CONSTRAINT chk_appointments_status;
ALTER TABLE appointments ADD CONSTRAINT chk_appointments_status CHECK (
    status IN ('BOOKED', 'ACCEPTED', 'CHECKED_IN', 'IN_QUEUE', 'COMPLETED', 'CANCELLED', 'NO_SHOW')
);
