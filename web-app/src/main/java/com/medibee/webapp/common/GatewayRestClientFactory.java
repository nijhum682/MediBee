package com.medibee.webapp.common;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Spring Singleton Factory that builds pre-configured {@link RestClient} instances
 * targeting the MediBee API Gateway.
 */
@Component
public class GatewayRestClientFactory {

    private static final Duration DEFAULT_CONNECT_TIMEOUT = Duration.ofSeconds(2);
    private static final Duration DEFAULT_READ_TIMEOUT = Duration.ofSeconds(3);

    private final String gatewayUrl;

    public GatewayRestClientFactory(@Value("${medibee.gateway-url}") String gatewayUrl) {
        this.gatewayUrl = gatewayUrl;
    }

    public RestClient createClient() {
        return createClient(DEFAULT_CONNECT_TIMEOUT, DEFAULT_READ_TIMEOUT);
    }

    public RestClient createClient(Duration connectTimeout, Duration readTimeout) {
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(connectTimeout).build());
        factory.setReadTimeout(readTimeout);
        return RestClient.builder()
                .baseUrl(gatewayUrl)
                .requestFactory(factory)
                .build();
    }
}
