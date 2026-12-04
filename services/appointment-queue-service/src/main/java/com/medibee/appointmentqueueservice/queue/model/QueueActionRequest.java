package com.medibee.appointmentqueueservice.queue.model;

import jakarta.validation.constraints.Size;

/**
 * Optional reason/note supplied on queue skip or complete transitions.
 */
public record QueueActionRequest(
        @Size(max = 250, message = "reason must be at most 250 characters") String reason) {
}
