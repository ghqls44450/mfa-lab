package com.mfalab.otp;

public record TotpConfig(HmacAlgorithm algorithm, int digits, int periodSeconds, int window) {

    public static final TotpConfig DEFAULT = new TotpConfig(HmacAlgorithm.SHA1, 6, 30, 1);

    public TotpConfig {
        if (algorithm == null) {
            throw new IllegalArgumentException("algorithm is required");
        }
        if (digits < 6 || digits > 8) {
            throw new IllegalArgumentException("digits must be between 6 and 8");
        }
        if (periodSeconds <= 0) {
            throw new IllegalArgumentException("periodSeconds must be positive");
        }
        if (window < 0) {
            throw new IllegalArgumentException("window must not be negative");
        }
    }
}
