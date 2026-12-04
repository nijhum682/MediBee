package com.medibee.identitystaffservice.staff;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AdminCreateStaffRequest(
        @NotBlank(message = "Full name is required.")
        @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters.")
        String fullName,

        @NotBlank(message = "Email is required.")
        @Email(message = "Enter a valid email address.")
        @Size(max = 255, message = "Email must be at most 255 characters.")
        String email,

        @NotBlank(message = "Phone number is required.")
        @Pattern(regexp = "^\\+?[0-9\\-\\s]{7,20}$", message = "Enter a valid phone number.")
        String phone,

        @NotBlank(message = "Password is required.")
        @Size(min = 8, max = 100, message = "Password must be at least 8 characters.")
        String password,

        @NotNull(message = "Staff role is required.")
        StaffRole role,

        @Pattern(regexp = "^$|^[A-Za-z0-9\\-]{4,30}$", message = "BMDC registration number must be 4-30 alphanumeric or hyphen characters.")
        String bmdcNumber,

        @Size(max = 120, message = "Specialization must be at most 120 characters.")
        String specialization,

        @Size(max = 120, message = "Department must be at most 120 characters.")
        String department,

        AccountStatus status,

        @Size(max = 500, message = "Note must be at most 500 characters.")
        String note
) {
}
