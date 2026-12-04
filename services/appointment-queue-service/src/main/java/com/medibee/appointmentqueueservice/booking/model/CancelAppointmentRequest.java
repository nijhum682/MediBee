package com.medibee.appointmentqueueservice.booking.model;

import jakarta.validation.constraints.Size;

/**
 * Optional reason payload when a patient cancels an appointment.
 */
public record CancelAppointmentRequest(
        @Size(max = 250, message = "reason must be at most 250 characters") String reason) {
}
