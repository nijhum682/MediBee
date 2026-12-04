package com.medibee.webapp;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.server.ResponseStatusException;

@Controller
public class StaffWorkspaceController {

    @GetMapping("/staff/dashboard")
    public String dashboard(Authentication authentication, Model model) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Staff authentication required.");
        }
        boolean isPending = authentication.getAuthorities().stream()
                .anyMatch(auth -> "ROLE_PENDING_STAFF".equals(auth.getAuthority())
                        || "STATUS_PENDING".equals(auth.getAuthority()));
        if (isPending) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Your staff account is pending administrator approval.");
        }
        model.addAttribute("username", authentication.getName());
        return "staff/dashboard";
    }
}
