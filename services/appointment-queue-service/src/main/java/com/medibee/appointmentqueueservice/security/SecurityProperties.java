package com.medibee.appointmentqueueservice.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Security and JWT verification settings for appointment-queue-service.
 */
@ConfigurationProperties(prefix = "medibee.security")
public class SecurityProperties {

    private String jwtSecret = "medibee-local-dev-jwt-secret-change-in-production-32bytes";
    private boolean requireJwt = true;

    public String getJwtSecret() {
        return jwtSecret;
    }

    public void setJwtSecret(String jwtSecret) {
        this.jwtSecret = jwtSecret;
    }

    public boolean isRequireJwt() {
        return requireJwt;
    }

    public void setRequireJwt(boolean requireJwt) {
        this.requireJwt = requireJwt;
    }
}
