package com.mfalab.mfa;

import com.mfalab.auth.TokenHasher;
import com.mfalab.otp.Base32;

import java.security.SecureRandom;
import java.util.Locale;

// 복구 코드의 생김새: K7QM-2XPA-9TRW-HB4N
final class RecoveryCodeFormat {

    // 10바이트 = 80비트 = Base32 16글자
    private static final int CODE_BYTES = 10;
    private static final SecureRandom RANDOM = new SecureRandom();

    private RecoveryCodeFormat() {
    }

    static String newCode() {
        byte[] bytes = new byte[CODE_BYTES];
        RANDOM.nextBytes(bytes);
        return Base32.encode(bytes).replaceAll("(.{4})(?!$)", "$1-");
    }

    // 소문자로 치거나 -를 빼도 같은 해시가 나오도록 모양을 통일한 뒤 해시한다
    static String hash(String code) {
        return TokenHasher.sha256(code.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT));
    }
}
