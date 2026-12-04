package com.medibee.identitystaffservice.staff;

import java.util.List;

public record AdminStaffListResponse(
        List<StaffAccountResponse> accounts,
        StaffCounts counts
) {
    public record StaffCounts(
            long total,
            long pending,
            long active,
            long suspended,
            long rejected
    ) {
    }
}
