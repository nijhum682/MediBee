package com.medibee.identitystaffservice.staff;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public final class DoctorAssignmentRequest {

    private DoctorAssignmentRequest() {
    }

    public record AssignRequest(
            @NotNull(message = "Assistant ID is required.")
            UUID assistantId,

            @Size(max = 500, message = "Note must be at most 500 characters.")
            String note) {
    }

    public record UnassignRequest(
            @Size(max = 500, message = "Note must be at most 500 characters.")
            String note) {
    }
}
