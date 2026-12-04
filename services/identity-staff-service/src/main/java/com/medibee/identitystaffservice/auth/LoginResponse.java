package com.medibee.identitystaffservice.auth;

public record LoginResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        AccountSummary account) {
}
