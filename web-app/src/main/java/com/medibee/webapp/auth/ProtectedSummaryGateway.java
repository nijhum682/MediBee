package com.medibee.webapp.auth;

import java.util.Map;

/**
 * Subject interface for fetching protected summary payloads from the API gateway.
 */
public interface ProtectedSummaryGateway {

    Map<String, Object> fetchProtectedSummary(String path, String accessToken);
}
