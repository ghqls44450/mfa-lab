package com.mfalab.otp;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;

public final class Hotp {

    private static final int[] POWERS_OF_TEN = {1, 10, 100, 1_000, 10_000, 100_000, 1_000_000, 10_000_000, 100_000_000};

    private Hotp() {
    }

    public static String generate(byte[] key, long counter, HmacAlgorithm algorithm, int digits) {
        return format(truncate(hmac(key, counter, algorithm)), digits);
    }

    public static byte[] hmac(byte[] key, long counter, HmacAlgorithm algorithm) {
        try {
            Mac mac = Mac.getInstance(algorithm.jcaName());
            mac.init(new SecretKeySpec(key, algorithm.jcaName()));
            return mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(counter).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public static int offset(byte[] hmac) {
        // 마지막 바이트의 하위 4비트(0~15)가 4바이트를 꺼낼 시작 위치
        return hmac[hmac.length - 1] & 0x0F;
    }

    public static int truncate(byte[] hmac) {
        int offset = offset(hmac);
        // 첫 바이트 최상위 비트를 지워 부호 없는 31비트 정수로 만든다
        return ((hmac[offset] & 0x7F) << 24)
                | ((hmac[offset + 1] & 0xFF) << 16)
                | ((hmac[offset + 2] & 0xFF) << 8)
                | (hmac[offset + 3] & 0xFF);
    }

    public static String format(int binaryCode, int digits) {
        if (digits < 6 || digits > 8) {
            throw new IllegalArgumentException("digits must be between 6 and 8");
        }
        int code = binaryCode % POWERS_OF_TEN[digits];
        StringBuilder sb = new StringBuilder(Integer.toString(code));
        while (sb.length() < digits) {
            sb.insert(0, '0');
        }
        return sb.toString();
    }
}
