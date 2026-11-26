package com.medibee.identitystaffservice.auth;

import java.time.Instant;

public record ApiErrorResponse(String code, String message, Instant timestamp) {
}
