package com.medibee.identitystaffservice.staff;

import java.util.Map;

public record ApiErrorResponse(String message, Map<String, String> errors) {
    public ApiErrorResponse(String message) {
        this(message, Map.of());
    }
}
