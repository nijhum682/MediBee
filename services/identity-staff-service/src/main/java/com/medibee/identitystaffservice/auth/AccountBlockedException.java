package com.medibee.identitystaffservice.auth;

public class AccountBlockedException extends RuntimeException {

    private final String code;

    public AccountBlockedException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
