package com.medibee.identitystaffservice.staff;

public class StaffAccessDeniedException extends RuntimeException {
    public StaffAccessDeniedException(String message) {
        super(message);
    }
}
