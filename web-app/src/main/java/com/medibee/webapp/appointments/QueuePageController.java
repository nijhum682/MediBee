package com.medibee.webapp.appointments;

import com.medibee.webapp.appointments.QueueGatewayClient.BoardResult;
import com.medibee.webapp.appointments.QueueGatewayClient.EntryActionResult;
import com.medibee.webapp.appointments.StaffSessionHelper.StaffPrincipal;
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
 * Thymeleaf controller for doctor and assigned-assistant serial queue controls.
 */
@Controller
public class QueuePageController {

    private final QueueGatewayClient queueClient;
    private final StaffSessionHelper staffSessionHelper;
    private final ZoneId hospitalZone;

    public QueuePageController(
            QueueGatewayClient queueClient,
            StaffSessionHelper staffSessionHelper,
            @Value("${medibee.appointments.zone-id:Asia/Dhaka}") String zoneId) {
        this.queueClient = queueClient;
        this.staffSessionHelper = staffSessionHelper;
        this.hospitalZone = ZoneId.of(zoneId);
    }

    @GetMapping("/appointments/queue")
    public String queueBoard(
            @RequestParam(required = false) String date,
            Authentication authentication,
            HttpSession session,
            HttpServletResponse response,
            Model model) {

        Optional<StaffPrincipal> operator = staffSessionHelper.resolveQueueOperator(authentication, session);
        if (operator.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            model.addAttribute("authRequired", true);
            return "appointments/queue";
        }

        LocalDate today = LocalDate.now(hospitalZone);
        LocalDate targetDate = parseDate(date, today, model);

        model.addAttribute("authRequired", false);
        model.addAttribute("demoSession", operator.get().demoSession());
        model.addAttribute("operatorRole", operator.get().role());
        model.addAttribute("selectedDate", targetDate.toString());

        BoardResult result = queueClient.fetchCurrentBoard(
                operator.get().staffId(), operator.get().role(), targetDate);
        if (result.errorMessage() != null && !model.containsAttribute("errorMessage")) {
            model.addAttribute("errorMessage", result.errorMessage());
        }
        model.addAttribute("board", result.board());
        return "appointments/queue";
    }

    @PostMapping("/appointments/queue/sessions")
    public String openSession(
            @RequestParam(required = false) String date,
            Authentication authentication,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        Optional<StaffPrincipal> operator = staffSessionHelper.resolveQueueOperator(authentication, session);
        if (operator.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please sign in as a doctor or assigned assistant.");
            return "redirect:/login";
        }

        LocalDate targetDate = parseDateOrToday(date);
        BoardResult result = queueClient.openSession(
                operator.get().staffId(), operator.get().role(), targetDate);
        if (result.errorMessage() != null) {
            redirectAttributes.addFlashAttribute("errorMessage", result.errorMessage());
        } else {
            redirectAttributes.addFlashAttribute("successMessage",
                    "Queue session ready for " + targetDate + ".");
        }
        redirectAttributes.addAttribute("date", targetDate.toString());
        return "redirect:/appointments/queue";
    }

    @PostMapping("/appointments/queue/issue/{appointmentId}")
    public String issueSerial(
            @PathVariable UUID appointmentId,
            @RequestParam(required = false) String date,
            Authentication authentication,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        Optional<StaffPrincipal> operator = staffSessionHelper.resolveQueueOperator(authentication, session);
        if (operator.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please sign in as a doctor or assigned assistant.");
            return "redirect:/login";
        }

        EntryActionResult result = queueClient.issueSerial(
                operator.get().staffId(), operator.get().role(), appointmentId);
        applyActionFlash(result, "Issued serial #", redirectAttributes);
        if (date != null && !date.isBlank()) {
            redirectAttributes.addAttribute("date", date.trim());
        }
        return "redirect:/appointments/queue";
    }

    @PostMapping("/appointments/queue/sessions/{sessionId}/call-next")
    public String callNext(
            @PathVariable UUID sessionId,
            @RequestParam(required = false) String date,
            Authentication authentication,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        Optional<StaffPrincipal> operator = staffSessionHelper.resolveQueueOperator(authentication, session);
        if (operator.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please sign in as a doctor or assigned assistant.");
            return "redirect:/login";
        }

        EntryActionResult result = queueClient.callNext(
                operator.get().staffId(), operator.get().role(), sessionId);
        applyActionFlash(result, "Now serving serial #", redirectAttributes);
        if (date != null && !date.isBlank()) {
            redirectAttributes.addAttribute("date", date.trim());
        }
        return "redirect:/appointments/queue";
    }

    @PostMapping("/appointments/queue/entries/{entryId}/skip")
    public String skipEntry(
            @PathVariable UUID entryId,
            @RequestParam(required = false) String reason,
            @RequestParam(required = false) String date,
            Authentication authentication,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        Optional<StaffPrincipal> operator = staffSessionHelper.resolveQueueOperator(authentication, session);
        if (operator.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please sign in as a doctor or assigned assistant.");
            return "redirect:/login";
        }

        EntryActionResult result = queueClient.skipEntry(
                operator.get().staffId(), operator.get().role(), entryId, reason);
        applyActionFlash(result, "Skipped serial #", redirectAttributes);
        if (date != null && !date.isBlank()) {
            redirectAttributes.addAttribute("date", date.trim());
        }
        return "redirect:/appointments/queue";
    }

    @PostMapping("/appointments/queue/entries/{entryId}/complete")
    public String completeEntry(
            @PathVariable UUID entryId,
            @RequestParam(required = false) String reason,
            @RequestParam(required = false) String date,
            Authentication authentication,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        Optional<StaffPrincipal> operator = staffSessionHelper.resolveQueueOperator(authentication, session);
        if (operator.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please sign in as a doctor or assigned assistant.");
            return "redirect:/login";
        }

        EntryActionResult result = queueClient.completeEntry(
                operator.get().staffId(), operator.get().role(), entryId, reason);
        applyActionFlash(result, "Completed serial #", redirectAttributes);
        if (date != null && !date.isBlank()) {
            redirectAttributes.addAttribute("date", date.trim());
        }
        return "redirect:/appointments/queue";
    }

    private void applyActionFlash(EntryActionResult result, String prefix, RedirectAttributes redirectAttributes) {
        if (result.errorMessage() != null || result.entry() == null) {
            redirectAttributes.addFlashAttribute("errorMessage", result.errorMessage());
        } else {
            redirectAttributes.addFlashAttribute("successMessage",
                    prefix + result.entry().serialNumber() + " (" + result.entry().bookingReference() + ").");
        }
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

    private LocalDate parseDateOrToday(String rawDate) {
        LocalDate today = LocalDate.now(hospitalZone);
        if (rawDate == null || rawDate.isBlank()) {
            return today;
        }
        try {
            return LocalDate.parse(rawDate.trim());
        } catch (DateTimeParseException ex) {
            return today;
        }
    }
}
