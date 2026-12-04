package com.medibee.appointmentqueueservice.domain;

/**
 * Lifecycle states of an appointment within appointment_db.
 */
public enum AppointmentStatus {
    BOOKED,
    ACCEPTED,
    REJECTED,
    CHECKED_IN,
    IN_QUEUE,
    COMPLETED,
    CANCELLED,
    NO_SHOW
}
