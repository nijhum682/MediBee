package com.medibee.identitystaffservice.staff;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class AdminStaffActionRequest {

    private AdminStaffActionRequest() {
    }

    public record ApproveRequest(
            @Size(max = 500, message = "Note must be at most 500 characters.")
            String note
    ) {
    }

    public record RejectRequest(
            @NotBlank(message = "A rejection reason is required.")
            @Size(max = 500, message = "Reason must be at most 500 characters.")
            String reason
    ) {
    }

    public record UpdateStatusRequest(
            @NotNull(message = "Target status is required.")
            AccountStatus status,

            @Size(max = 500, message = "Reason must be at most 500 characters.")
            String reason
    ) {
    }
}
