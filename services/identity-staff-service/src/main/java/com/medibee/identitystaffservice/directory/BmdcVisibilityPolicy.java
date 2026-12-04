package com.medibee.identitystaffservice.directory;

import java.util.Locale;

public enum BmdcVisibilityPolicy {
    SHOW_PUBLIC {
        @Override
        public String format(String bmdcNumber) {
            return (bmdcNumber == null || bmdcNumber.isBlank()) ? null : bmdcNumber;
        }
    },
    MASKED {
        @Override
        public String format(String bmdcNumber) {
            if (bmdcNumber == null || bmdcNumber.isBlank()) {
                return null;
            }
            String trimmed = bmdcNumber.trim();
            if (trimmed.length() <= 4) {
                return "••••";
            }
            String suffix = trimmed.substring(trimmed.length() - 4);
            if (trimmed.toUpperCase(Locale.ROOT).startsWith("BMDC-")) {
                return "BMDC-••••-" + suffix;
            }
            return "••••" + suffix;
        }
    },
    HIDDEN {
        @Override
        public String format(String bmdcNumber) {
            return null;
        }
    };

    public abstract String format(String bmdcNumber);
}
