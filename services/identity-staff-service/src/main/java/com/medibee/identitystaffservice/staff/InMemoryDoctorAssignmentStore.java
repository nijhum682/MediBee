package com.medibee.identitystaffservice.staff;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

@Repository
@Profile("local")
public class InMemoryDoctorAssignmentStore implements DoctorAssignmentStore {

    private final Map<UUID, DoctorAssistantAssignment> assignments = new ConcurrentHashMap<>();
    private final Object constraintLock = new Object();

    @Override
    public DoctorAssistantAssignment saveAndFlush(DoctorAssistantAssignment assignment) {
        synchronized (constraintLock) {
            if (assignment.isActive()) {
                for (DoctorAssistantAssignment existing : assignments.values()) {
                    if (!existing.isActive() || existing.getId().equals(assignment.getId())) {
                        continue;
                    }
                    if (existing.getActiveDoctorId() != null
                            && existing.getActiveDoctorId().equals(assignment.getActiveDoctorId())) {
                        throw new DataIntegrityViolationException(
                                "Doctor already has an active assistant assignment.");
                    }
                    if (existing.getActiveAssistantId() != null
                            && existing.getActiveAssistantId().equals(assignment.getActiveAssistantId())) {
                        throw new DataIntegrityViolationException(
                                "Assistant is already actively assigned to another doctor.");
                    }
                }
            }
            assignments.put(assignment.getId(), assignment);
            return assignment;
        }
    }

    @Override
    public Optional<DoctorAssistantAssignment> findActiveByDoctorId(UUID doctorId) {
        return assignments.values().stream()
                .filter(a -> a.isActive() && a.getDoctorId().equals(doctorId))
                .findFirst();
    }

    @Override
    public Optional<DoctorAssistantAssignment> findActiveByAssistantId(UUID assistantId) {
        return assignments.values().stream()
                .filter(a -> a.isActive() && a.getAssistantId().equals(assistantId))
                .findFirst();
    }

    @Override
    public List<DoctorAssistantAssignment> findAllActive() {
        return assignments.values().stream()
                .filter(DoctorAssistantAssignment::isActive)
                .sorted(Comparator.comparing(DoctorAssistantAssignment::getAssignedAt).reversed())
                .toList();
    }

    @Override
    public List<DoctorAssistantAssignment> findHistoryByDoctorId(UUID doctorId) {
        return assignments.values().stream()
                .filter(a -> a.getDoctorId().equals(doctorId))
                .sorted(Comparator.comparing(DoctorAssistantAssignment::getAssignedAt).reversed())
                .toList();
    }

    @Override
    public List<DoctorAssistantAssignment> findHistoryByAssistantId(UUID assistantId) {
        return assignments.values().stream()
                .filter(a -> a.getAssistantId().equals(assistantId))
                .sorted(Comparator.comparing(DoctorAssistantAssignment::getAssignedAt).reversed())
                .toList();
    }
}
