package com.medibee.patientmedicalservice.patient;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Request payload for creating or updating the authenticated patient's profile.
 */
public record UpsertPatientProfileRequest(
        @NotBlank(message = "Full name is required")
        @Size(max = 120, message = "Full name must not exceed 120 characters")
        String fullName,

        @Past(message = "Date of birth must be in the past")
        LocalDate dateOfBirth,

        @Pattern(
                regexp = "^(MALE|FEMALE|OTHER)?$",
                message = "Gender must be MALE, FEMALE, or OTHER")
        String gender,

        @Pattern(
                regexp = "^(A\\+|A-|B\\+|B-|AB\\+|AB-|O\\+|O-)?$",
                message = "Blood group must be a valid ABO/Rh type (e.g., A+, O-)")
        String bloodGroup,

        @Size(max = 30, message = "Phone must not exceed 30 characters")
        @Pattern(
                regexp = "^(\\+?[0-9\\-\\s]{7,20})?$",
                message = "Phone number format is invalid")
        String phone,

        @Size(max = 255, message = "Address must not exceed 255 characters")
        String address,

        @Size(max = 120, message = "Emergency contact name must not exceed 120 characters")
        String emergencyContactName,

        @Size(max = 30, message = "Emergency contact phone must not exceed 30 characters")
        @Pattern(
                regexp = "^(\\+?[0-9\\-\\s]{7,20})?$",
                message = "Emergency contact phone format is invalid")
        String emergencyContactPhone,

        @Size(max = 500, message = "Allergies must not exceed 500 characters")
        String allergies,

        @Size(max = 500, message = "Chronic conditions must not exceed 500 characters")
        String chronicConditions
) {
}
