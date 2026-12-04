package com.medibee.identitystaffservice.directory;

import com.medibee.identitystaffservice.staff.AccountStatus;
import com.medibee.identitystaffservice.staff.StaffRole;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public final class DirectoryDtos {

    private DirectoryDtos() {
    }

    public record DepartmentResponse(
            UUID id,
            String name,
            String code,
            String description,
            boolean active,
            Instant createdAt) {
    }

    public record CreateDepartmentRequest(
            @NotBlank(message = "Department name is required.")
            @Size(min = 2, max = 100, message = "Department name must be between 2 and 100 characters.")
            String name,
            @NotBlank(message = "Department code is required.")
            @Pattern(regexp = "^[A-Za-z0-9\\-]{2,20}$", message = "Department code must be 2-20 alphanumeric characters.")
            String code,
            @Size(max = 300, message = "Description must be at most 300 characters.")
            String description) {
    }

    public record UpdateDepartmentRequest(
            @NotBlank(message = "Department name is required.")
            @Size(min = 2, max = 100, message = "Department name must be between 2 and 100 characters.")
            String name,
            @NotBlank(message = "Department code is required.")
            @Pattern(regexp = "^[A-Za-z0-9\\-]{2,20}$", message = "Department code must be 2-20 alphanumeric characters.")
            String code,
            @Size(max = 300, message = "Description must be at most 300 characters.")
            String description,
            boolean active) {
    }

    public record DirectoryPolicyResponse(
            BmdcVisibilityPolicy bmdcVisibility,
            Instant updatedAt,
            String updatedByEmail) {
    }

    public record UpdateDirectoryPolicyRequest(
            @NotNull(message = "BMDC visibility policy is required.")
            BmdcVisibilityPolicy bmdcVisibility) {
    }

    public record DoctorScheduleSlotResponse(
            UUID id,
            UUID doctorId,
            DayOfWeek dayOfWeek,
            LocalTime startTime,
            LocalTime endTime,
            Integer slotDurationMinutes,
            Integer maxPatients,
            String room,
            boolean active,
            Instant updatedAt) {
    }

    public record CreateScheduleSlotRequest(
            @NotNull(message = "Day of week is required.")
            DayOfWeek dayOfWeek,
            @NotNull(message = "Start time is required.")
            LocalTime startTime,
            @NotNull(message = "End time is required.")
            LocalTime endTime,
            @NotNull(message = "Slot duration is required.")
            @Min(value = 5, message = "Slot duration must be at least 5 minutes.")
            @Max(value = 180, message = "Slot duration must be at most 180 minutes.")
            Integer slotDurationMinutes,
            @NotNull(message = "Maximum patients is required.")
            @Min(value = 1, message = "Maximum patients must be at least 1.")
            @Max(value = 200, message = "Maximum patients must be at most 200.")
            Integer maxPatients,
            @Size(max = 80, message = "Room must be at most 80 characters.")
            String room) {
    }

    public record PublicDoctorSummaryResponse(
            UUID id,
            String fullName,
            UUID departmentId,
            String departmentName,
            String specialization,
            String title,
            String qualifications,
            Integer experienceYears,
            String consultationRoom,
            Integer consultationFee,
            String bmdcDisplay,
            boolean bmdcVisible,
            List<DoctorScheduleSlotResponse> schedules) {
    }

    public record PublicDoctorProfileResponse(
            UUID id,
            String fullName,
            UUID departmentId,
            String departmentName,
            String specialization,
            String title,
            String qualifications,
            String bio,
            Integer experienceYears,
            String consultationRoom,
            Integer consultationFee,
            String bmdcDisplay,
            boolean bmdcVisible,
            BmdcVisibilityPolicy bmdcPolicy,
            List<DoctorScheduleSlotResponse> schedules) {
    }

    public record DoctorStatusResponse(
            UUID doctorId,
            String fullName,
            StaffRole role,
            AccountStatus status,
            boolean active,
            boolean published,
            boolean bookable,
            UUID departmentId,
            String departmentName,
            String specialization) {
    }

    public record DoctorSchedulesResponse(
            UUID doctorId,
            String fullName,
            AccountStatus status,
            boolean active,
            boolean published,
            List<DoctorScheduleSlotResponse> schedules) {
    }

    public record DoctorSelfProfileResponse(
            UUID doctorId,
            String fullName,
            String email,
            String phone,
            AccountStatus status,
            String bmdcNumber,
            UUID departmentId,
            String departmentName,
            String specialization,
            String title,
            String qualifications,
            String bio,
            Integer experienceYears,
            String consultationRoom,
            Integer consultationFee,
            boolean published,
            BmdcVisibilityPolicy hospitalBmdcPolicy,
            List<DoctorScheduleSlotResponse> schedules) {
    }

    public record UpdateDoctorProfileRequest(
            UUID departmentId,
            @Size(max = 120, message = "Specialization must be at most 120 characters.")
            String specialization,
            @Size(max = 120, message = "Title must be at most 120 characters.")
            String title,
            @Size(max = 255, message = "Qualifications must be at most 255 characters.")
            String qualifications,
            @Size(max = 1000, message = "Bio must be at most 1000 characters.")
            String bio,
            @Min(value = 0, message = "Experience years cannot be negative.")
            @Max(value = 80, message = "Experience years must be at most 80.")
            Integer experienceYears,
            @Size(max = 80, message = "Consultation room must be at most 80 characters.")
            String consultationRoom,
            @Min(value = 0, message = "Consultation fee cannot be negative.")
            @Max(value = 100000, message = "Consultation fee must be at most 100000.")
            Integer consultationFee,
            boolean published) {
    }

    public record AdminDoctorDirectoryItem(
            UUID doctorId,
            String fullName,
            String email,
            AccountStatus status,
            String bmdcNumber,
            UUID departmentId,
            String departmentName,
            String specialization,
            String title,
            boolean published,
            boolean publiclyVisible,
            int activeScheduleCount) {
    }
}
