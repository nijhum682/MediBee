package com.medibee.identitystaffservice.staff;

import java.util.List;
import java.util.UUID;

public interface StaffAuditLogStore {
    StaffAuditLog save(StaffAuditLog log);

    List<StaffAuditLog> findByStaffAccountIdOrderByOccurredAtDesc(UUID staffAccountId);

    List<StaffAuditLog> findAllOrderByOccurredAtDesc();
}
