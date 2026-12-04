package com.medibee.appointmentqueueservice.checkin.port;

import java.util.Optional;
import java.util.UUID;

/**
 * Port for looking up an assistant's active assigned doctor from identity-staff-service.
 */
public interface DoctorAssignmentClient {

    Optional<UUID> findAssignedDoctorId(UUID assistantId);

    default boolean isAssistantAssignedToDoctor(UUID assistantId, UUID doctorId) {
        return findAssignedDoctorId(assistantId)
                .map(assigned -> assigned.equals(doctorId))
                .orElse(false);
    }
}
