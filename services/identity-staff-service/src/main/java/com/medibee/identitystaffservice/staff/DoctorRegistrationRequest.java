package com.medibee.identitystaffservice.staff;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DoctorRegistrationRequest(
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters")
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Enter a valid email address")
        @Size(max = 255, message = "Email must not exceed 255 characters")
        String email,

        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^\\+?[0-9\\-\\s]{7,20}$", message = "Enter a valid phone number")
        String phone,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 100, message = "Password must be between 8 and 100 characters")
        String password,

        @NotBlank(message = "BMDC registration number is required")
        @Pattern(regexp = "^[A-Za-z0-9\\-]{4,30}$", message = "Enter a valid BMDC registration number (4-30 alphanumeric characters or hyphens)")
        String bmdcNumber,

        @Size(max = 120, message = "Specialization must not exceed 120 characters")
        String specialization
) {
}
