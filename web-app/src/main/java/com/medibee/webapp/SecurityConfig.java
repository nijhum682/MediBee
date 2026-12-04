package com.medibee.webapp;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(a -> a
                        .requestMatchers(
                                "/",
                                "/about",
                                "/login",
                                "/register",
                                "/register/doctor",
                                "/register/assistant",
                                "/doctors",
                                "/assistant",
                                "/assistant/api/ask",
                                "/assistant/vitals",
                                "/patient/dashboard",
                                "/patient/profile",
                                "/patient/prescriptions/**",
                                "/doctor/consultations",
                                "/doctor/prescriptions",
                                "/css/**",
                                "/images/**",
                                "/actuator/health",
                                "/system")
                        .permitAll()
                        .requestMatchers("/staff/**").hasAnyRole("DOCTOR", "ASSISTANT")
                        .anyRequest().denyAll())
                .formLogin(f -> f.disable())
                .httpBasic(b -> b.disable())
                .build();
    }
}
