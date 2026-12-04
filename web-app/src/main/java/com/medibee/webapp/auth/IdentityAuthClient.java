package com.medibee.webapp.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medibee.webapp.common.GatewayRestClientFactory;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@Component
public class IdentityAuthClient {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final ProtectedSummaryGateway protectedSummaryGateway;

    public IdentityAuthClient(
            GatewayRestClientFactory clientFactory,
            ObjectMapper objectMapper,
            ProtectedSummaryGateway protectedSummaryGateway) {
        this.restClient = clientFactory.createClient();
        this.objectMapper = objectMapper;
        this.protectedSummaryGateway = protectedSummaryGateway;
    }

    public AuthenticatedUser login(String email, String password) {
        try {
            LoginApiResponse response = restClient.post()
                    .uri("/api/v1/identity/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("email", email, "password", password))
                    .retrieve()
                    .body(LoginApiResponse.class);

            if (response == null || response.account() == null || response.accessToken() == null) {
                throw new AuthenticationServiceException("Invalid response from identity service.");
            }
            AccountApiSummary account = response.account();
            return new AuthenticatedUser(
                    account.id(),
                    account.fullName(),
                    account.email(),
                    account.role(),
                    account.status(),
                    response.accessToken());
        } catch (HttpClientErrorException.Unauthorized ex) {
            throw new BadCredentialsException("Invalid email or password.");
        } catch (HttpClientErrorException.Forbidden ex) {
            ApiErrorBody error = parseErrorBody(ex.getResponseBodyAsString());
            String code = error != null && error.code() != null ? error.code() : "ACCOUNT_BLOCKED";
            String message = error != null && error.message() != null
                    ? error.message()
                    : "Your account is not active.";
            throw new AccountBlockedAuthenticationException(code, message);
        } catch (HttpClientErrorException.BadRequest ex) {
            throw new BadCredentialsException("Enter a valid email and password.");
        } catch (BadCredentialsException | AccountBlockedAuthenticationException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AuthenticationServiceException("Sign-in service is currently unavailable.", ex);
        }
    }

    public Map<String, Object> fetchProtectedSummary(String path, String accessToken) {
        return protectedSummaryGateway.fetchProtectedSummary(path, accessToken);
    }

    private ApiErrorBody parseErrorBody(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(body, ApiErrorBody.class);
        } catch (Exception ex) {
            return null;
        }
    }

    public record LoginApiResponse(
            String accessToken,
            String tokenType,
            long expiresIn,
            AccountApiSummary account) {
    }

    public record AccountApiSummary(
            UUID id,
            String fullName,
            String email,
            String role,
            String status) {
    }

    public record ApiErrorBody(String code, String message) {
    }
}
