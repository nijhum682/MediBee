package com.medibee.appointmentqueueservice.checkin.model;

import java.util.UUID;

/**
 * Active 1-to-1 doctor assignment retrieved from identity-staff-service.
 */
public record AssistantAssignmentSnapshot(
        UUID assistantId,
        UUID doctorId,
        boolean active) {
}
