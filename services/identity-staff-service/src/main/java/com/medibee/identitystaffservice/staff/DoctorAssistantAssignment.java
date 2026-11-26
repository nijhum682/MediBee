package com.medibee.identitystaffservice.staff;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "doctor_assistant_assignments")
public class DoctorAssistantAssignment {

    @Id
    private UUID id;

    @Column(name = "doctor_id", nullable = false)
    private UUID doctorId;

    @Column(name = "assistant_id", nullable = false)
    private UUID assistantId;

    @Column(name = "active_doctor_id", unique = true)
    private UUID activeDoctorId;

    @Column(name = "active_assistant_id", unique = true)
    private UUID activeAssistantId;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "assigned_at", nullable = false)
    private Instant assignedAt;

    @Column(name = "unassigned_at")
    private Instant unassignedAt;

    @Column(name = "assigned_by_admin_id", nullable = false)
    private UUID assignedByAdminId;

    @Column(length = 500)
    private String note;

    protected DoctorAssistantAssignment() {
    }

    public static DoctorAssistantAssignment createActive(
            UUID doctorId,
            UUID assistantId,
            UUID assignedByAdminId,
            String note,
            Instant assignedAt) {
        DoctorAssistantAssignment assignment = new DoctorAssistantAssignment();
        assignment.id = UUID.randomUUID();
        assignment.doctorId = doctorId;
        assignment.assistantId = assistantId;
        assignment.activeDoctorId = doctorId;
        assignment.activeAssistantId = assistantId;
        assignment.active = true;
        assignment.assignedAt = assignedAt;
        assignment.assignedByAdminId = assignedByAdminId;
        assignment.note = note;
        return assignment;
    }

    public void deactivate(Instant when) {
        this.active = false;
        this.activeDoctorId = null;
        this.activeAssistantId = null;
        this.unassignedAt = when;
    }

    public UUID getId() {
        return id;
    }

    public UUID getDoctorId() {
        return doctorId;
    }

    public UUID getAssistantId() {
        return assistantId;
    }

    public UUID getActiveDoctorId() {
        return activeDoctorId;
    }

    public UUID getActiveAssistantId() {
        return activeAssistantId;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getAssignedAt() {
        return assignedAt;
    }

    public Instant getUnassignedAt() {
        return unassignedAt;
    }

    public UUID getAssignedByAdminId() {
        return assignedByAdminId;
    }

    public String getNote() {
        return note;
    }
}
