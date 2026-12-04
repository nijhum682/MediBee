package com.medibee.webapp.auth;

import com.medibee.webapp.admin.AdminStaffClient;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DashboardController {

    private final IdentityAuthClient identityAuthClient;
    private final AdminStaffClient adminStaffClient;

    public DashboardController(
            IdentityAuthClient identityAuthClient,
            AdminStaffClient adminStaffClient) {
        this.identityAuthClient = identityAuthClient;
        this.adminStaffClient = adminStaffClient;
    }

    @GetMapping("/patient/dashboard")
    public String patientDashboard(@AuthenticationPrincipal AuthenticatedUser user, Model model) {
        return renderDashboard(
                model,
                user,
                "Patient Portal",
                "Book appointments, track your queue position, and view prescriptions.",
                "/api/v1/identity/patient/me/summary");
    }

    @GetMapping("/doctor/dashboard")
    public String doctorDashboard(@AuthenticationPrincipal AuthenticatedUser user, Model model) {
        return renderDashboard(
                model,
                user,
                "Doctor Workspace",
                "Manage your consultation queue, patient vitals, and prescriptions.",
                "/api/v1/identity/staff/me/summary");
    }

    @GetMapping("/assistant/dashboard")
    public String assistantDashboard(@AuthenticationPrincipal AuthenticatedUser user, Model model) {
        return renderDashboard(
                model,
                user,
                "Medical Assistant Workspace",
                "Assist with patient check-ins, vitals recording, and queue flow.",
                "/api/v1/identity/staff/me/summary");
    }

    @GetMapping("/admin/dashboard")
    public String adminDashboard(@AuthenticationPrincipal AuthenticatedUser user, Model model) {
        String token = user != null ? user.accessToken() : null;
        Map<String, Object> summary = user != null
                ? identityAuthClient.fetchProtectedSummary("/api/v1/identity/admin/overview", token)
                : Map.of();
        AdminStaffClient.StaffListView pendingStaff = adminStaffClient.listStaff(token, "PENDING", null);
        List<AdminStaffClient.AuditLogView> recentLogs = adminStaffClient.listAuditLogs(token);

        model.addAttribute("dashboardHeading", "Hospital Administration");
        model.addAttribute("dashboardSubtitle", "Review staff applications, manage account statuses, and audit decisions.");
        model.addAttribute("serviceSummary", summary);
        model.addAttribute("pendingStaff", pendingStaff);
        model.addAttribute("recentLogs", recentLogs.size() > 5 ? recentLogs.subList(0, 5) : recentLogs);
        return "admin/dashboard";
    }

    @GetMapping("/access-denied")
    public String accessDenied(HttpServletResponse response) {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        return "auth/access-denied";
    }

    private String renderDashboard(
            Model model,
            AuthenticatedUser user,
            String heading,
            String subtitle,
            String apiPath) {
        Map<String, Object> summary = user != null
                ? identityAuthClient.fetchProtectedSummary(apiPath, user.accessToken())
                : Map.of();
        model.addAttribute("dashboardHeading", heading);
        model.addAttribute("dashboardSubtitle", subtitle);
        model.addAttribute("serviceSummary", summary);
        return "dashboard/role-dashboard";
    }
}
