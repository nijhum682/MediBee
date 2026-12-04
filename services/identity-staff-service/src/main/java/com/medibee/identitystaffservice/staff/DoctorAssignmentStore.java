package com.medibee.identitystaffservice.staff;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DoctorAssignmentStore {
    DoctorAssistantAssignment saveAndFlush(DoctorAssistantAssignment assignment);

    Optional<DoctorAssistantAssignment> findActiveByDoctorId(UUID doctorId);

    Optional<DoctorAssistantAssignment> findActiveByAssistantId(UUID assistantId);

    List<DoctorAssistantAssignment> findAllActive();

    List<DoctorAssistantAssignment> findHistoryByDoctorId(UUID doctorId);

    List<DoctorAssistantAssignment> findHistoryByAssistantId(UUID assistantId);
}
