package com.medibee.webapp.auth;

import com.medibee.webapp.common.GatewayRestClientFactory;
import java.util.Map;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Real Subject that executes protected summary HTTP GET requests via {@link RestClient}.
 */
@Component("httpProtectedSummaryGateway")
public class HttpProtectedSummaryGateway implements ProtectedSummaryGateway {

    private final RestClient restClient;

    public HttpProtectedSummaryGateway(GatewayRestClientFactory clientFactory) {
        this.restClient = clientFactory.createClient();
    }

    @Override
    public Map<String, Object> fetchProtectedSummary(String path, String accessToken) {
        try {
            Map<String, Object> body = restClient.get()
                    .uri(path)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return body != null ? body : Map.of();
        } catch (Exception ex) {
            return Map.of("status", "UNAVAILABLE");
        }
    }
}
