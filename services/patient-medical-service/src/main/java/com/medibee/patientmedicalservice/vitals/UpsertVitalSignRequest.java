package com.medibee.patientmedicalservice.vitals;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Request payload for recording vital signs and patient-reported symptoms.
 */
public record UpsertVitalSignRequest(
        @NotNull(message = "Systolic BP (mmHg) is required")
        @Min(value = 50, message = "Systolic BP must be at least 50 mmHg")
        @Max(value = 260, message = "Systolic BP must not exceed 260 mmHg")
        Integer systolicBp,

        @NotNull(message = "Diastolic BP (mmHg) is required")
        @Min(value = 30, message = "Diastolic BP must be at least 30 mmHg")
        @Max(value = 160, message = "Diastolic BP must not exceed 160 mmHg")
        Integer diastolicBp,

        @NotNull(message = "Pulse (bpm) is required")
        @Min(value = 20, message = "Pulse must be at least 20 bpm")
        @Max(value = 250, message = "Pulse must not exceed 250 bpm")
        Integer pulseBpm,

        @NotNull(message = "Temperature (°C) is required")
        @DecimalMin(value = "30.0", message = "Temperature must be at least 30.0 °C")
        @DecimalMax(value = "45.0", message = "Temperature must not exceed 45.0 °C")
        BigDecimal temperatureCelsius,

        @NotNull(message = "Weight (kg) is required")
        @DecimalMin(value = "0.5", message = "Weight must be at least 0.5 kg")
        @DecimalMax(value = "500.0", message = "Weight must not exceed 500.0 kg")
        BigDecimal weightKg,

        @Size(max = 1000, message = "Symptoms must not exceed 1000 characters")
        String symptoms,

        @Size(max = 500, message = "Notes must not exceed 500 characters")
        String notes
) {
    public UpsertVitalSignRequest(
            Integer systolicBp,
            Integer diastolicBp,
            Integer pulseBpm,
            BigDecimal temperatureCelsius,
            BigDecimal weightKg,
            String notes) {
        this(systolicBp, diastolicBp, pulseBpm, temperatureCelsius, weightKg, null, notes);
    }
}
