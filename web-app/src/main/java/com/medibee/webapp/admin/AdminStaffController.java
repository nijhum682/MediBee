package com.medibee.webapp.admin;

import com.medibee.webapp.auth.AuthenticatedUser;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
public class AdminStaffController {

    private final AdminStaffClient adminStaffClient;

    public AdminStaffController(AdminStaffClient adminStaffClient) {
        this.adminStaffClient = adminStaffClient;
    }

    @GetMapping("/staff")
    public String listStaff(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String role,
            Model model) {
        String token = user != null ? user.accessToken() : null;
        AdminStaffClient.StaffListView staffList = adminStaffClient.listStaff(token, status, role);
        model.addAttribute("staffList", staffList);
        model.addAttribute("selectedStatus", status == null ? "" : status);
        model.addAttribute("selectedRole", role == null ? "" : role);
        return "admin/staff-list";
    }

    @GetMapping("/staff/new")
    public String createStaffForm(Model model) {
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", new AdminCreateStaffForm());
        }
        return "admin/staff-create";
    }

    @PostMapping("/staff/new")
    public String createStaffSubmit(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @ModelAttribute("form") AdminCreateStaffForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {
        if ("DOCTOR".equalsIgnoreCase(form.getRole())
                && (form.getBmdcNumber() == null || form.getBmdcNumber().isBlank())) {
            bindingResult.rejectValue("bmdcNumber", "bmdc.required", "BMDC registration number is required for doctors.");
        }
        if (bindingResult.hasErrors()) {
            return "admin/staff-create";
        }
        try {
            String token = user != null ? user.accessToken() : null;
            AdminStaffClient.StaffDetailView created = adminStaffClient.createStaff(token, form);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Staff account created for " + created.account().fullName() + " (" + created.account().status() + ").");
            return "redirect:/admin/staff/" + created.account().id();
        } catch (AdminStaffClient.AdminClientException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            return "admin/staff-create";
        }
    }

    @GetMapping("/staff/{id}")
    public String staffDetail(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID id,
            Model model) {
        String token = user != null ? user.accessToken() : null;
        AdminStaffClient.StaffDetailView detail = adminStaffClient.getStaffDetail(token, id);
        model.addAttribute("detail", detail);
        return "admin/staff-detail";
    }

    @PostMapping("/staff/{id}/approve")
    public String approveStaff(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID id,
            @RequestParam(required = false) String note,
            RedirectAttributes redirectAttributes) {
        try {
            String token = user != null ? user.accessToken() : null;
            adminStaffClient.approveStaff(token, id, note);
            redirectAttributes.addFlashAttribute("successMessage", "Staff account approved and activated.");
        } catch (AdminStaffClient.AdminClientException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/staff/" + id;
    }

    @PostMapping("/staff/{id}/reject")
    public String rejectStaff(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID id,
            @RequestParam(required = false) String reason,
            RedirectAttributes redirectAttributes) {
        if (reason == null || reason.isBlank()) {
            redirectAttributes.addFlashAttribute("errorMessage", "A rejection reason is required.");
            return "redirect:/admin/staff/" + id;
        }
        try {
            String token = user != null ? user.accessToken() : null;
            adminStaffClient.rejectStaff(token, id, reason);
            redirectAttributes.addFlashAttribute("successMessage", "Staff registration rejected.");
        } catch (AdminStaffClient.AdminClientException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/staff/" + id;
    }

    @PostMapping("/staff/{id}/status")
    public String updateStatus(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID id,
            @RequestParam String status,
            @RequestParam(required = false) String reason,
            RedirectAttributes redirectAttributes) {
        try {
            String token = user != null ? user.accessToken() : null;
            adminStaffClient.updateStatus(token, id, status, reason);
            redirectAttributes.addFlashAttribute("successMessage", "Account status updated to " + status + ".");
        } catch (AdminStaffClient.AdminClientException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/staff/" + id;
    }

    @GetMapping("/audit-logs")
    public String auditLogs(
            @AuthenticationPrincipal AuthenticatedUser user,
            Model model) {
        String token = user != null ? user.accessToken() : null;
        model.addAttribute("auditLogs", adminStaffClient.listAuditLogs(token));
        return "admin/audit-logs";
    }
}
