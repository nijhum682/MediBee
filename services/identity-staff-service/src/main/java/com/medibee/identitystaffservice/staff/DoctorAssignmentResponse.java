package com.medibee.identitystaffservice.staff;

import java.time.Instant;
import java.util.UUID;

public record DoctorAssignmentResponse(
        UUID assignmentId,
        UUID doctorId,
        String doctorName,
        String doctorEmail,
        String doctorBmdcNumber,
        String doctorSpecialization,
        AccountStatus doctorStatus,
        UUID assistantId,
        String assistantName,
        String assistantEmail,
        String assistantDepartment,
        AccountStatus assistantStatus,
        boolean active,
        Instant assignedAt,
        Instant unassignedAt,
        String note) {

    public static DoctorAssignmentResponse from(
            DoctorAssistantAssignment assignment,
            StaffAccount doctor,
            StaffAccount assistant) {
        return new DoctorAssignmentResponse(
                assignment.getId(),
                doctor.getId(),
                doctor.getFullName(),
                doctor.getEmail(),
                doctor.getBmdcNumber(),
                doctor.getSpecialization(),
                doctor.getStatus(),
                assistant.getId(),
                assistant.getFullName(),
                assistant.getEmail(),
                assistant.getDepartment(),
                assistant.getStatus(),
                assignment.isActive(),
                assignment.getAssignedAt(),
                assignment.getUnassignedAt(),
                assignment.getNote());
    }
}
