package com.medibee.webapp.appointments;

import com.medibee.webapp.appointments.CheckInGatewayClient.CheckInActionResult;
import com.medibee.webapp.appointments.CheckInGatewayClient.SearchResult;
import com.medibee.webapp.appointments.StaffSessionHelper.StaffPrincipal;
import com.medibee.webapp.auth.AuthenticatedUser;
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
 * Thymeleaf controller for assistant appointment search and patient check-in.
 */
@Controller
public class CheckInPageController {

    private final CheckInGatewayClient checkInClient;
    private final StaffSessionHelper staffSessionHelper;
    private final ZoneId hospitalZone;

    public CheckInPageController(
            CheckInGatewayClient checkInClient,
            StaffSessionHelper staffSessionHelper,
            @Value("${medibee.appointments.zone-id:Asia/Dhaka}") String zoneId) {
        this.checkInClient = checkInClient;
        this.staffSessionHelper = staffSessionHelper;
        this.hospitalZone = ZoneId.of(zoneId);
    }

    @GetMapping("/appointments/check-in")
    public String checkInDesk(
            @RequestParam(required = false) String date,
            @RequestParam(required = false) String query,
            Authentication authentication,
            HttpSession session,
            HttpServletResponse response,
            Model model) {

        Optional<StaffPrincipal> staff = staffSessionHelper.resolveStaff(authentication, session);
        if (staff.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            model.addAttribute("authRequired", true);
            return "appointments/check-in";
        }

        LocalDate today = LocalDate.now(hospitalZone);
        LocalDate targetDate = parseDate(date, today, model);
        model.addAttribute("authRequired", false);
        model.addAttribute("demoSession", staff.get().demoSession());
        model.addAttribute("staffRole", staff.get().role());
        model.addAttribute("selectedDate", targetDate.toString());
        model.addAttribute("query", query != null ? query : "");

        SearchResult searchResult = checkInClient.searchAppointments(
                staff.get().staffId(), staff.get().role(), targetDate, query);
        if (searchResult.errorMessage() != null && !model.containsAttribute("errorMessage")) {
            model.addAttribute("errorMessage", searchResult.errorMessage());
        }
        model.addAttribute("appointments", searchResult.appointments());
        return "appointments/check-in";
    }

    @PostMapping("/appointments/check-in/{appointmentId}")
    public String submitCheckIn(
            @PathVariable UUID appointmentId,
            @RequestParam(required = false) String date,
            @RequestParam(required = false) String query,
            Authentication authentication,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        Optional<StaffPrincipal> staff = staffSessionHelper.resolveStaff(authentication, session);
        if (staff.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please sign in as assigned staff to check in patients.");
            return "redirect:/login";
        }

        CheckInActionResult result = checkInClient.checkIn(
                staff.get().staffId(), staff.get().role(), appointmentId);
        if (result.errorMessage() != null || result.appointment() == null) {
            redirectAttributes.addFlashAttribute("errorMessage", result.errorMessage());
        } else {
            redirectAttributes.addFlashAttribute("successMessage",
                    "Checked in " + result.appointment().bookingReference()
                            + " (" + result.appointment().startTime() + " – " + result.appointment().endTime() + ").");
        }
        if (date != null && !date.isBlank()) {
            redirectAttributes.addAttribute("date", date.trim());
        }
        if (query != null && !query.isBlank()) {
            redirectAttributes.addAttribute("query", query.trim());
        }
        return "redirect:/appointments/check-in";
    }

    @PostMapping("/assistant/appointments/{appointmentId}/accept")
    public String acceptAppointment(@PathVariable UUID appointmentId, @RequestParam String date,
            @org.springframework.security.core.annotation.AuthenticationPrincipal AuthenticatedUser user,
            RedirectAttributes redirect) {
        if (user == null) return "redirect:/login";
        var result = checkInClient.accept(user.id(), "ASSISTANT", appointmentId, user.accessToken());
        if (result.errorMessage() != null) redirect.addFlashAttribute("errorMessage", result.errorMessage());
        else redirect.addFlashAttribute("successMessage", "Appointment accepted.");
        redirect.addAttribute("date", date);
        return "redirect:/assistant/dashboard";
    }

    @PostMapping("/assistant/appointments/{appointmentId}/reject")
    public String rejectAppointment(@PathVariable UUID appointmentId, @RequestParam String date,
            @org.springframework.security.core.annotation.AuthenticationPrincipal AuthenticatedUser user,
            RedirectAttributes redirect) {
        if (user == null) return "redirect:/login";
        var result = checkInClient.reject(user.id(), "ASSISTANT", appointmentId, user.accessToken());
        if (result.errorMessage() != null) redirect.addFlashAttribute("errorMessage", result.errorMessage());
        else redirect.addFlashAttribute("successMessage", "Appointment rejected.");
        redirect.addAttribute("date", date);
        return "redirect:/assistant/dashboard";
    }

    private LocalDate parseDate(String rawDate, LocalDate fallback, Model model) {
        if (rawDate == null || rawDate.isBlank()) {
            return fallback;
        }
        try {
            return LocalDate.parse(rawDate.trim());
        } catch (DateTimeParseException ex) {
            model.addAttribute("errorMessage", "Invalid date format.");
            return fallback;
        }
    }
}
