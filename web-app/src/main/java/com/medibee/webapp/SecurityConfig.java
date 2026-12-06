package com.medibee.webapp;

import com.medibee.webapp.auth.AuthenticatedUser;
import com.medibee.webapp.auth.GatewayAuthenticationProvider;
import com.medibee.webapp.auth.LoginFailureHandler;
import com.medibee.webapp.auth.RoleRedirectAuthenticationSuccessHandler;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.InvalidCsrfTokenException;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain security(
            HttpSecurity http,
            GatewayAuthenticationProvider authenticationProvider,
            RoleRedirectAuthenticationSuccessHandler successHandler,
            LoginFailureHandler failureHandler) throws Exception {
        return http
                .authenticationProvider(authenticationProvider)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .authorizeHttpRequests(a -> a
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(
                                "/error",
                                "/",
                                "/about",
                                "/login",
                                "/register",
                                "/register/patient",
                                "/register/doctor",
                                "/register/assistant",
                                "/register/admin",
                                "/doctors",
                                "/doctors/**",
                                "/availability",
                                "/appointments/book",
                                "/appointments/confirmation/**",
                                "/appointments/my",
                                "/appointments/*/cancel",
                                "/appointments/*/track",
                                "/appointments/*/track/status",
                                "/appointments/check-in",
                                "/appointments/check-in/**",
                                "/appointments/queue",
                                "/appointments/queue/**",
                                "/assistant",
                                "/assistant/api/ask",
                                "/css/**",
                                "/images/**",
                                "/actuator/health",
                                "/actuator/prometheus",
                                "/system",
                                "/access-denied")
                        .permitAll()
                        .requestMatchers("/patient/**").hasRole("PATIENT")
                        .requestMatchers("/doctor/**").hasRole("DOCTOR")
                        .requestMatchers("/assistant/**").hasRole("ASSISTANT")
                        .requestMatchers("/staff/**").hasAnyRole("DOCTOR", "ASSISTANT")
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .anyRequest().denyAll())
                .formLogin(f -> f
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .successHandler(successHandler)
                        .failureHandler(failureHandler)
                        .permitAll())
                .logout(l -> l
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout")
                        .invalidateHttpSession(true)
                        .clearAuthentication(true)
                        .deleteCookies("JSESSIONID")
                        .permitAll())
                .exceptionHandling(e -> e.accessDeniedHandler((request, response, ex) -> {
                    if ("POST".equalsIgnoreCase(request.getMethod()) && "/login".equals(request.getServletPath())) {
                        var auth = SecurityContextHolder.getContext().getAuthentication();
                        if (auth != null && auth.isAuthenticated()
                                && !(auth instanceof AnonymousAuthenticationToken)
                                && auth.getPrincipal() instanceof AuthenticatedUser user) {
                            response.sendRedirect(request.getContextPath() + user.dashboardPath());
                            return;
                        }
                        if (ex instanceof InvalidCsrfTokenException && request.getParameter("_csrf") != null) {
                            response.sendRedirect(request.getContextPath() + "/login");
                            return;
                        }
                    }
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    request.getRequestDispatcher("/access-denied").forward(request, response);
                }))
                .httpBasic(b -> b.disable())
                .build();
    }
}
