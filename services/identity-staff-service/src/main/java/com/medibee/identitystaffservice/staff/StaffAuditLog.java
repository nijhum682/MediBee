package com.medibee.identitystaffservice.staff;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "staff_audit_logs")
public class StaffAuditLog {

    @Id
    private UUID id;

    @Column(name = "staff_account_id", nullable = false)
    private UUID staffAccountId;

    @Column(name = "staff_email", nullable = false, length = 255)
    private String staffEmail;

    @Column(name = "staff_name", nullable = false, length = 120)
    private String staffName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StaffAuditAction action;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", length = 20)
    private AccountStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 20)
    private AccountStatus newStatus;

    @Column(length = 500)
    private String reason;

    @Column(name = "actor_id", nullable = false)
    private UUID actorId;

    @Column(name = "actor_email", nullable = false, length = 255)
    private String actorEmail;

    @Column(name = "actor_name", nullable = false, length = 120)
    private String actorName;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected StaffAuditLog() {
    }

    public StaffAuditLog(
            UUID id,
            UUID staffAccountId,
            String staffEmail,
            String staffName,
            StaffAuditAction action,
            AccountStatus previousStatus,
            AccountStatus newStatus,
            String reason,
            UUID actorId,
            String actorEmail,
            String actorName,
            Instant occurredAt) {
        this.id = id;
        this.staffAccountId = staffAccountId;
        this.staffEmail = staffEmail;
        this.staffName = staffName;
        this.action = action;
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
        this.reason = reason;
        this.actorId = actorId;
        this.actorEmail = actorEmail;
        this.actorName = actorName;
        this.occurredAt = occurredAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getStaffAccountId() {
        return staffAccountId;
    }

    public String getStaffEmail() {
        return staffEmail;
    }

    public String getStaffName() {
        return staffName;
    }

    public StaffAuditAction getAction() {
        return action;
    }

    public AccountStatus getPreviousStatus() {
        return previousStatus;
    }

    public AccountStatus getNewStatus() {
        return newStatus;
    }

    public String getReason() {
        return reason;
    }

    public UUID getActorId() {
        return actorId;
    }

    public String getActorEmail() {
        return actorEmail;
    }

    public String getActorName() {
        return actorName;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
