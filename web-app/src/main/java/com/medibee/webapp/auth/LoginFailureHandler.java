package com.medibee.webapp.auth;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

@Component
public class LoginFailureHandler implements AuthenticationFailureHandler {

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception) throws IOException, ServletException {
        String code = "credentials";
        if (exception instanceof AccountBlockedAuthenticationException blocked) {
            code = switch (blocked.getCode()) {
                case "ACCOUNT_PENDING" -> "pending";
                case "ACCOUNT_SUSPENDED" -> "suspended";
                case "ACCOUNT_REJECTED" -> "rejected";
                default -> "blocked";
            };
        } else if (exception instanceof AuthenticationServiceException) {
            code = "unavailable";
        }
        response.sendRedirect(request.getContextPath() + "/login?error=" + code);
    }
}
