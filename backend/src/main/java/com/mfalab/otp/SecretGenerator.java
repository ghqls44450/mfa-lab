package com.mfalab.otp;

import java.security.SecureRandom;

public class SecretGenerator {

    public static final int DEFAULT_LENGTH = 20;

    private final SecureRandom random;

    public SecretGenerator() {
        this(new SecureRandom());
    }

    public SecretGenerator(SecureRandom random) {
        this.random = random;
    }

    public byte[] generate() {
        byte[] secret = new byte[DEFAULT_LENGTH];
        random.nextBytes(secret);
        return secret;
    }

    public static String formatForDisplay(String base32) {
        StringBuilder sb = new StringBuilder(base32.length() + base32.length() / 4);
        for (int i = 0; i < base32.length(); i++) {
            if (i > 0 && i % 4 == 0) {
                sb.append(' ');
            }
            sb.append(base32.charAt(i));
        }
        return sb.toString();
    }
}
