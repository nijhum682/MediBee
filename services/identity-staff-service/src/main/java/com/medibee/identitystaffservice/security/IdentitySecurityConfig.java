package com.medibee.identitystaffservice.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medibee.identitystaffservice.auth.ApiErrorResponse;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableMethodSecurity
public class IdentitySecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain identitySecurityFilterChain(
            HttpSecurity http,
            JwtAuthenticationFilter jwtAuthenticationFilter,
            ObjectMapper objectMapper) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) ->
                                writeError(response, objectMapper, HttpServletResponse.SC_UNAUTHORIZED,
                                        "UNAUTHORIZED", "Authentication is required."))
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                writeError(response, objectMapper, HttpServletResponse.SC_FORBIDDEN,
                                        "FORBIDDEN", "You do not have permission to access this resource.")))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/actuator/health",
                                "/actuator/prometheus",
                                "/api/v1/identity/status",
                                "/api/v1/identity/auth/login",
                                "/api/v1/identity/auth/register-admin",
                                "/api/v1/identity/patients/register",
                                "/api/v1/identity/staff/doctors/register",
                                "/api/v1/identity/staff/assistants/register",
                                "/api/v1/identity/staff/auth/verify",
                                "/api/v1/identity/staff/accounts/*/workspace",
                                "/api/v1/identity/departments/**",
                                "/api/v1/identity/doctors/**",
                                "/api/v1/identity/assignments",
                                "/api/v1/identity/assignments/doctors/*",
                                "/api/v1/identity/assignments/assistants/*")
                        .permitAll()
                        .requestMatchers("/api/v1/identity/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/v1/identity/staff/me/**").hasAnyRole("DOCTOR", "ASSISTANT")
                        .requestMatchers("/api/v1/identity/patient/me/**").hasRole("PATIENT")
                        .anyRequest().authenticated())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    private static void writeError(
            HttpServletResponse response,
            ObjectMapper objectMapper,
            int status,
            String code,
            String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), new ApiErrorResponse(code, message, Instant.now()));
    }
}
