package com.medibee.webapp.appointments;

import com.medibee.webapp.appointments.AvailabilityGatewayClient.AvailabilityResult;
import com.medibee.webapp.appointments.AvailabilityGatewayClient.DoctorsResult;
import com.medibee.webapp.appointments.AvailabilityGatewayClient.SchedulableDoctorView;
import com.medibee.webapp.appointments.BookingGatewayClient.AppointmentsResult;
import com.medibee.webapp.appointments.BookingGatewayClient.BookingResult;
import com.medibee.webapp.appointments.BookingGatewayClient.CreateBookingPayload;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Thymeleaf controller for appointment booking wizard, confirmation, and patient history.
 */
@Controller
public class BookingPageController {

    private final AvailabilityGatewayClient availabilityClient;
    private final BookingGatewayClient bookingClient;
    private final PatientSessionHelper sessionHelper;
    private final ZoneId hospitalZone;

    public BookingPageController(
            AvailabilityGatewayClient availabilityClient,
            BookingGatewayClient bookingClient,
            PatientSessionHelper sessionHelper,
            @Value("${medibee.appointments.zone-id:Asia/Dhaka}") String zoneId) {
        this.availabilityClient = availabilityClient;
        this.bookingClient = bookingClient;
        this.sessionHelper = sessionHelper;
        this.hospitalZone = ZoneId.of(zoneId);
    }

    @GetMapping("/appointments/book")
    public String bookingWizard(
            @RequestParam(required = false) String doctorId,
            @RequestParam(required = false) String date,
            @RequestParam(required = false) String selectedSlot,
            @RequestParam(required = false) String startTime,
            Authentication authentication,
            HttpSession session,
            HttpServletResponse response,
            Model model) {

        Optional<UUID> patientId = sessionHelper.resolvePatientId(authentication, session);
        if (patientId.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            model.addAttribute("authRequired", true);
            return "appointments/book";
        }

        model.addAttribute("demoSession", sessionHelper.isLocalDemoAuthActive(authentication, session));
        String resolvedStartTime = resolveStartTime(startTime, selectedSlot);
        populateWizardModel(doctorId, date, resolvedStartTime, null, model);
        return "appointments/book";
    }

    @PostMapping("/appointments/book")
    public String submitBooking(
            @RequestParam String doctorId,
            @RequestParam String date,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String reason,
            Authentication authentication,
            HttpSession session,
            HttpServletResponse response,
            Model model) {

        Optional<UUID> patientId = sessionHelper.resolvePatientId(authentication, session);
        if (patientId.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            model.addAttribute("authRequired", true);
            return "appointments/book";
        }

        model.addAttribute("demoSession", sessionHelper.isLocalDemoAuthActive(authentication, session));

        UUID parsedDoctorId;
        LocalDate parsedDate;
        try {
            parsedDoctorId = UUID.fromString(doctorId.trim());
            parsedDate = LocalDate.parse(date.trim());
        } catch (IllegalArgumentException | DateTimeParseException ex) {
            model.addAttribute("errorMessage", "Invalid doctor or date selected.");
            populateWizardModel(doctorId, date, startTime, reason, model);
            return "appointments/book";
        }

        BookingResult result = bookingClient.createAppointment(
                patientId.get(),
                new CreateBookingPayload(parsedDoctorId, parsedDate, startTime == null ? null : startTime.trim(), reason));

        if (result.errorMessage() != null || result.appointment() == null) {
            model.addAttribute("errorMessage", result.errorMessage());
            populateWizardModel(doctorId, date, startTime, reason, model);
            return "appointments/book";
        }

        return "redirect:/appointments/confirmation/" + result.appointment().appointmentId();
    }

    @GetMapping("/appointments/confirmation/{appointmentId}")
    public String confirmation(
            @PathVariable UUID appointmentId,
            Authentication authentication,
            HttpSession session,
            HttpServletResponse response,
            Model model) {

        Optional<UUID> patientId = sessionHelper.resolvePatientId(authentication, session);
        if (patientId.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            model.addAttribute("authRequired", true);
            return "appointments/confirmation";
        }

        model.addAttribute("demoSession", sessionHelper.isLocalDemoAuthActive(authentication, session));
        BookingResult result = bookingClient.fetchAppointment(patientId.get(), appointmentId);
        if (result.errorMessage() != null || result.appointment() == null) {
            model.addAttribute("errorMessage", result.errorMessage());
        } else {
            model.addAttribute("appointment", result.appointment());
        }
        return "appointments/confirmation";
    }

    @GetMapping("/appointments/my")
    public String myAppointments(
            Authentication authentication,
            HttpSession session,
            HttpServletResponse response,
            Model model) {

        Optional<UUID> patientId = sessionHelper.resolvePatientId(authentication, session);
        if (patientId.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            model.addAttribute("authRequired", true);
            return "appointments/my-appointments";
        }

        model.addAttribute("demoSession", sessionHelper.isLocalDemoAuthActive(authentication, session));
        AppointmentsResult result = bookingClient.fetchMyAppointments(patientId.get());
        if (result.errorMessage() != null) {
            model.addAttribute("errorMessage", result.errorMessage());
        }
        model.addAttribute("appointments", result.appointments());
        return "appointments/my-appointments";
    }

    @PostMapping("/appointments/{appointmentId}/cancel")
    public String cancelAppointment(
            @PathVariable UUID appointmentId,
            @RequestParam(required = false) String reason,
            Authentication authentication,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        Optional<UUID> patientId = sessionHelper.resolvePatientId(authentication, session);
        if (patientId.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please sign in as a patient to cancel an appointment.");
            return "redirect:/login";
        }

        BookingResult result = bookingClient.cancelAppointment(patientId.get(), appointmentId, reason);
        if (result.errorMessage() != null) {
            redirectAttributes.addFlashAttribute("errorMessage", result.errorMessage());
        } else {
            redirectAttributes.addFlashAttribute("successMessage",
                    "Appointment " + result.appointment().bookingReference() + " was cancelled.");
        }
        return "redirect:/appointments/my";
    }

    private void populateWizardModel(
            String rawDoctorId,
            String rawDate,
            String startTime,
            String reason,
            Model model) {

        LocalDate today = LocalDate.now(hospitalZone);
        LocalDate maxDate = today.plusDays(30);
        model.addAttribute("today", today.toString());
        model.addAttribute("maxDate", maxDate.toString());
        model.addAttribute("selectedStartTime", startTime);
        model.addAttribute("reason", reason);

        LocalDate targetDate = today;
        if (rawDate != null && !rawDate.isBlank()) {
            try {
                targetDate = LocalDate.parse(rawDate.trim());
            } catch (DateTimeParseException ex) {
                model.addAttribute("errorMessage", "Invalid date format.");
            }
        }
        model.addAttribute("selectedDate", targetDate.toString());

        DoctorsResult doctorsResult = availabilityClient.fetchDoctors();
        model.addAttribute("doctors", doctorsResult.doctors());
        if (doctorsResult.errorMessage() != null) {
            model.addAttribute("errorMessage", doctorsResult.errorMessage());
            return;
        }

        UUID resolvedDoctorId = resolveDoctorId(rawDoctorId, doctorsResult);
        model.addAttribute("selectedDoctorId", resolvedDoctorId != null ? resolvedDoctorId.toString() : "");
        if (resolvedDoctorId == null) {
            return;
        }

        AvailabilityResult availabilityResult = availabilityClient.fetchAvailability(resolvedDoctorId, targetDate);
        if (availabilityResult.errorMessage() != null) {
            model.addAttribute("errorMessage", availabilityResult.errorMessage());
        } else {
            model.addAttribute("availability", availabilityResult.availability());
        }
    }

    private UUID resolveDoctorId(String rawDoctorId, DoctorsResult doctorsResult) {
        if (rawDoctorId != null && !rawDoctorId.isBlank()) {
            try {
                return UUID.fromString(rawDoctorId.trim());
            } catch (IllegalArgumentException ignored) {
            }
        }
        return doctorsResult.doctors().stream()
                .map(SchedulableDoctorView::doctorId)
                .findFirst()
                .orElse(null);
    }

    private String resolveStartTime(String startTime, String selectedSlot) {
        if (startTime != null && !startTime.isBlank()) {
            return startTime.trim();
        }
        if (selectedSlot != null && selectedSlot.contains("-")) {
            return selectedSlot.substring(0, selectedSlot.indexOf('-')).trim();
        }
        return "";
    }
}
