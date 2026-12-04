package com.medibee.webapp.auth;

import java.util.Map;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * Protection Proxy around {@link HttpProtectedSummaryGateway} that short-circuits
 * requests with missing or blank Bearer tokens before any network call is made.
 */
@Component
@Primary
public class TokenGuardedSummaryProxy implements ProtectedSummaryGateway {

    private final ProtectedSummaryGateway delegate;

    public TokenGuardedSummaryProxy(@Qualifier("httpProtectedSummaryGateway") ProtectedSummaryGateway delegate) {
        this.delegate = delegate;
    }

    @Override
    public Map<String, Object> fetchProtectedSummary(String path, String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            return Map.of();
        }
        return delegate.fetchProtectedSummary(path, accessToken);
    }
}
