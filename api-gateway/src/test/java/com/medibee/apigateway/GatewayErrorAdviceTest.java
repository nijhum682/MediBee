package com.medibee.apigateway;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.client.ResourceAccessException;

class GatewayErrorAdviceTest {

    @Test
    void mapsDownstreamResourceAccessErrorToServiceUnavailable() {
        var advice = new GatewayErrorAdvice();
        var request = new MockHttpServletRequest("GET", "/api/v1/appointments/availability/doctors");

        var response = advice.handleDownstreamUnavailable(
                new ResourceAccessException("Connection refused"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().status()).isEqualTo(503);
        assertThat(response.getBody().path()).isEqualTo("/api/v1/appointments/availability/doctors");
    }
}
