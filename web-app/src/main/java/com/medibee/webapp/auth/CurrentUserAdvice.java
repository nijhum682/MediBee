package com.medibee.webapp.auth;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class CurrentUserAdvice {

    @ModelAttribute("hideContact")
    public boolean hideContact(HttpServletRequest request) {
        AuthenticatedUser user = currentUser();
        String uri = request.getRequestURI();
        String ctx = request.getContextPath();
        return (user != null && "ADMIN".equals(user.role()))
                || uri.startsWith(ctx + "/admin/")
                || uri.startsWith(ctx + "/login")
                || uri.startsWith(ctx + "/register");
    }

    @ModelAttribute("currentUser")
    public AuthenticatedUser currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        if (auth.getPrincipal() instanceof AuthenticatedUser user) {
            return user;
        }
        return null;
    }
}
