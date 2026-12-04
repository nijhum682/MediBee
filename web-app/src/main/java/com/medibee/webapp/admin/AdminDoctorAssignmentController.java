package com.medibee.webapp.admin;

import com.medibee.webapp.auth.AuthenticatedUser;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
public class AdminDoctorAssignmentController {

    private final AdminStaffClient adminStaffClient;

    public AdminDoctorAssignmentController(AdminStaffClient adminStaffClient) {
        this.adminStaffClient = adminStaffClient;
    }

    @GetMapping("/doctors")
    public String doctorManagement(
            @AuthenticationPrincipal AuthenticatedUser user,
            Model model) {
        String token = user != null ? user.accessToken() : null;
        model.addAttribute("overview", adminStaffClient.getAssignmentOverview(token));
        return "admin/doctor-management";
    }

    @GetMapping("/assistants")
    public String assistantManagement(
            @AuthenticationPrincipal AuthenticatedUser user,
            Model model) {
        String token = user != null ? user.accessToken() : null;
        model.addAttribute("overview", adminStaffClient.getAssignmentOverview(token));
        return "admin/assistant-management";
    }

    @PostMapping("/doctors/{doctorId}/assign")
    public String assignOrReassignAssistant(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID doctorId,
            @RequestParam(required = false) UUID assistantId,
            @RequestParam(required = false) String note,
            @RequestParam(required = false, defaultValue = "doctors") String redirectTo,
            RedirectAttributes redirectAttributes) {
        if (assistantId == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please select an eligible assistant.");
            return redirectTarget(redirectTo);
        }
        try {
            String token = user != null ? user.accessToken() : null;
            AdminStaffClient.DoctorAssignmentView result = adminStaffClient.assignOrReassignAssistant(
                    token, doctorId, assistantId, note);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Assigned " + result.assistantName() + " to " + result.doctorName() + ".");
        } catch (AdminStaffClient.AdminClientException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return redirectTarget(redirectTo);
    }

    @PostMapping("/doctors/{doctorId}/unassign")
    public String unassignDoctor(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID doctorId,
            @RequestParam(required = false) String note,
            @RequestParam(required = false, defaultValue = "doctors") String redirectTo,
            RedirectAttributes redirectAttributes) {
        try {
            String token = user != null ? user.accessToken() : null;
            AdminStaffClient.DoctorAssignmentView result = adminStaffClient.unassignDoctor(token, doctorId, note);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Unassigned " + result.assistantName() + " from " + result.doctorName() + ".");
        } catch (AdminStaffClient.AdminClientException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return redirectTarget(redirectTo);
    }

    @PostMapping("/assistants/{assistantId}/unassign")
    public String unassignAssistant(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID assistantId,
            @RequestParam(required = false) String note,
            RedirectAttributes redirectAttributes) {
        try {
            String token = user != null ? user.accessToken() : null;
            AdminStaffClient.DoctorAssignmentView result = adminStaffClient.unassignAssistant(token, assistantId, note);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Unassigned " + result.assistantName() + " from " + result.doctorName() + ".");
        } catch (AdminStaffClient.AdminClientException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/assistants";
    }

    private static String redirectTarget(String redirectTo) {
        return "assistants".equalsIgnoreCase(redirectTo)
                ? "redirect:/admin/assistants"
                : "redirect:/admin/doctors";
    }
}
