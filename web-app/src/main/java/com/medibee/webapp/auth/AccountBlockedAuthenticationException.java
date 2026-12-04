package com.medibee.webapp.auth;

import org.springframework.security.core.AuthenticationException;

public class AccountBlockedAuthenticationException extends AuthenticationException {

    private final String code;

    public AccountBlockedAuthenticationException(String code, String msg) {
        super(msg);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
