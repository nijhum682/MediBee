package com.medibee.identitystaffservice.staff;

import java.time.Instant;
import java.util.UUID;

public record StaffAuditLogResponse(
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
        Instant occurredAt
) {
    public static StaffAuditLogResponse from(StaffAuditLog log) {
        return new StaffAuditLogResponse(
                log.getId(),
                log.getStaffAccountId(),
                log.getStaffEmail(),
                log.getStaffName(),
                log.getAction(),
                log.getPreviousStatus(),
                log.getNewStatus(),
                log.getReason(),
                log.getActorId(),
                log.getActorEmail(),
                log.getActorName(),
                log.getOccurredAt()
        );
    }
}
