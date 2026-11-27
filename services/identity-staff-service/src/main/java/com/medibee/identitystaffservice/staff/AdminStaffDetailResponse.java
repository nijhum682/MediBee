package com.medibee.identitystaffservice.staff;

import java.util.List;

public record AdminStaffDetailResponse(
        StaffAccountResponse account,
        List<StaffAuditLogResponse> auditLogs
) {
}
