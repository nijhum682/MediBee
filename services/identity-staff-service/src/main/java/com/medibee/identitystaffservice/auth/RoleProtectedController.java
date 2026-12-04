package com.medibee.identitystaffservice.auth;

import com.medibee.identitystaffservice.security.JwtClaims;
import com.medibee.identitystaffservice.staff.AdminStaffListResponse;
import com.medibee.identitystaffservice.staff.AdminStaffService;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/identity")
public class RoleProtectedController {

    private final AdminStaffService adminStaffService;

    public RoleProtectedController(AdminStaffService adminStaffService) {
        this.adminStaffService = adminStaffService;
    }

    @GetMapping("/admin/overview")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> adminOverview(@AuthenticationPrincipal JwtClaims claims) {
        AdminStaffListResponse.StaffCounts counts = adminStaffService.getCounts();
        return Map.of(
                "scope", "ADMIN",
                "userId", claims.userId().toString(),
                "email", claims.email(),
                "fullName", claims.fullName(),
                "staffCounts", counts);
    }

    @GetMapping("/staff/me/summary")
    @PreAuthorize("hasAnyRole('DOCTOR', 'ASSISTANT')")
    public Map<String, Object> staffSummary(@AuthenticationPrincipal JwtClaims claims) {
        return Map.of(
                "scope", claims.role().name(),
                "userId", claims.userId().toString(),
                "email", claims.email(),
                "fullName", claims.fullName());
    }

    @GetMapping("/patient/me/summary")
    @PreAuthorize("hasRole('PATIENT')")
    public Map<String, Object> patientSummary(@AuthenticationPrincipal JwtClaims claims) {
        return Map.of(
                "scope", "PATIENT",
                "userId", claims.userId().toString(),
                "email", claims.email(),
                "fullName", claims.fullName());
    }
}
