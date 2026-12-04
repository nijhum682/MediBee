package com.medibee.identitystaffservice.staff;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("postgres")
public class JpaDoctorAssignmentStore implements DoctorAssignmentStore {

    private final DoctorAssignmentJpaRepository repository;

    public JpaDoctorAssignmentStore(DoctorAssignmentJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public DoctorAssistantAssignment saveAndFlush(DoctorAssistantAssignment assignment) {
        return repository.saveAndFlush(assignment);
    }

    @Override
    public Optional<DoctorAssistantAssignment> findActiveByDoctorId(UUID doctorId) {
        return repository.findByDoctorIdAndActiveTrue(doctorId);
    }

    @Override
    public Optional<DoctorAssistantAssignment> findActiveByAssistantId(UUID assistantId) {
        return repository.findByAssistantIdAndActiveTrue(assistantId);
    }

    @Override
    public List<DoctorAssistantAssignment> findAllActive() {
        return repository.findAllByActiveTrueOrderByAssignedAtDesc();
    }

    @Override
    public List<DoctorAssistantAssignment> findHistoryByDoctorId(UUID doctorId) {
        return repository.findByDoctorIdOrderByAssignedAtDesc(doctorId);
    }

    @Override
    public List<DoctorAssistantAssignment> findHistoryByAssistantId(UUID assistantId) {
        return repository.findByAssistantIdOrderByAssignedAtDesc(assistantId);
    }
}
