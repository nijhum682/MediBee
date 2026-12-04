package com.medibee.appointmentqueueservice.queue.model;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Optional request body to open or retrieve a doctor's queue session.
 */
public record CreateQueueSessionRequest(UUID doctorId, LocalDate date) {
}
