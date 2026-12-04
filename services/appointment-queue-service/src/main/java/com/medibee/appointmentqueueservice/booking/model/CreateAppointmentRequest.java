package com.medibee.appointmentqueueservice.booking.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Request payload to create an appointment booking for an available slot.
 */
public record CreateAppointmentRequest(
        @NotNull(message = "doctorId is required") UUID doctorId,
        @NotNull(message = "date is required") LocalDate date,
        @NotBlank(message = "startTime is required") String startTime,
        @Size(max = 250, message = "reason must be at most 250 characters") String reason) {
}
