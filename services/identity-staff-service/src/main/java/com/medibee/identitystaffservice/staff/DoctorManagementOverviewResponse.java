package com.medibee.identitystaffservice.staff;

import java.util.List;

public record DoctorManagementOverviewResponse(
        List<DoctorOverviewItem> doctors,
        List<AssistantOverviewItem> assistants,
        List<StaffAccountResponse> eligibleAssistants,
        List<StaffAccountResponse> eligibleDoctors) {

    public record DoctorOverviewItem(
            StaffAccountResponse doctor,
            DoctorAssignmentResponse activeAssignment) {
    }

    public record AssistantOverviewItem(
            StaffAccountResponse assistant,
            DoctorAssignmentResponse activeAssignment) {
    }
}
