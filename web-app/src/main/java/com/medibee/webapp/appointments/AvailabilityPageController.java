package com.medibee.webapp.appointments;

import com.medibee.webapp.appointments.AvailabilityGatewayClient.AvailabilityResult;
import com.medibee.webapp.appointments.AvailabilityGatewayClient.DoctorsResult;
import com.medibee.webapp.appointments.AvailabilityGatewayClient.SchedulableDoctorView;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Thymeleaf controller for doctor availability browsing and slot selection.
 */
@Controller
public class AvailabilityPageController {

    private final AvailabilityGatewayClient gatewayClient;
    private final ZoneId hospitalZone;

    public AvailabilityPageController(
            AvailabilityGatewayClient gatewayClient,
            @Value("${medibee.appointments.zone-id:Asia/Dhaka}") String zoneId) {
        this.gatewayClient = gatewayClient;
        this.hospitalZone = ZoneId.of(zoneId);
    }

    @GetMapping("/availability")
    public String availability(
            @RequestParam(required = false) String doctorId,
            @RequestParam(required = false) String date,
            @RequestParam(required = false) String selectedSlot,
            Model model) {

        LocalDate today = LocalDate.now(hospitalZone);
        LocalDate maxDate = today.plusDays(30);
        model.addAttribute("today", today.toString());
        model.addAttribute("maxDate", maxDate.toString());
        model.addAttribute("selectedSlot", selectedSlot);

        LocalDate targetDate = parseDate(date, today, model);
        model.addAttribute("selectedDate", targetDate.toString());

        DoctorsResult doctorsResult = gatewayClient.fetchDoctors();
        model.addAttribute("doctors", doctorsResult.doctors());

        if (doctorsResult.errorMessage() != null) {
            model.addAttribute("errorMessage", doctorsResult.errorMessage());
            return "appointments/availability";
        }

        UUID resolvedDoctorId = resolveDoctorId(doctorId, doctorsResult, model);
        model.addAttribute("selectedDoctorId", resolvedDoctorId != null ? resolvedDoctorId.toString() : "");

        if (resolvedDoctorId == null || model.containsAttribute("errorMessage")) {
            return "appointments/availability";
        }

        AvailabilityResult availabilityResult = gatewayClient.fetchAvailability(resolvedDoctorId, targetDate);
        if (availabilityResult.errorMessage() != null) {
            model.addAttribute("errorMessage", availabilityResult.errorMessage());
        } else {
            model.addAttribute("availability", availabilityResult.availability());
        }
        return "appointments/availability";
    }

    private LocalDate parseDate(String rawDate, LocalDate today, Model model) {
        if (rawDate == null || rawDate.isBlank()) {
            return today;
        }
        try {
            return LocalDate.parse(rawDate.trim());
        } catch (DateTimeParseException ex) {
            model.addAttribute("errorMessage", "Invalid date format. Please choose a valid calendar date.");
            return today;
        }
    }

    private UUID resolveDoctorId(String rawDoctorId, DoctorsResult doctorsResult, Model model) {
        if (rawDoctorId != null && !rawDoctorId.isBlank()) {
            try {
                return UUID.fromString(rawDoctorId.trim());
            } catch (IllegalArgumentException ex) {
                model.addAttribute("errorMessage", "Invalid doctor identifier.");
                return null;
            }
        }
        return doctorsResult.doctors().stream()
                .map(SchedulableDoctorView::doctorId)
                .findFirst()
                .orElse(null);
    }
}
