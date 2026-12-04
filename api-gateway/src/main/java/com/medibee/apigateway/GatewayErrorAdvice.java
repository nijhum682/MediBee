package com.medibee.apigateway;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;

/**
 * Normalizes downstream connectivity errors routed through the API Gateway.
 */
@RestControllerAdvice
public class GatewayErrorAdvice {

    public record GatewayError(Instant timestamp, int status, String error, String message, String path) {
    }

    @ExceptionHandler(ResourceAccessException.class)
    public ResponseEntity<GatewayError> handleDownstreamUnavailable(
            ResourceAccessException ex, HttpServletRequest request) {
        var body = new GatewayError(
                Instant.now(),
                HttpStatus.SERVICE_UNAVAILABLE.value(),
                HttpStatus.SERVICE_UNAVAILABLE.getReasonPhrase(),
                "Downstream service is currently unavailable",
                request.getRequestURI());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body);
    }
}
