package com.medibee.identitystaffservice.staff;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.data.jpa.repository.JpaRepository;

@Profile("postgres")
public interface DoctorAssignmentJpaRepository extends JpaRepository<DoctorAssistantAssignment, UUID> {
    Optional<DoctorAssistantAssignment> findByDoctorIdAndActiveTrue(UUID doctorId);

    Optional<DoctorAssistantAssignment> findByAssistantIdAndActiveTrue(UUID assistantId);

    List<DoctorAssistantAssignment> findAllByActiveTrueOrderByAssignedAtDesc();

    List<DoctorAssistantAssignment> findByDoctorIdOrderByAssignedAtDesc(UUID doctorId);

    List<DoctorAssistantAssignment> findByAssistantIdOrderByAssignedAtDesc(UUID assistantId);
}
