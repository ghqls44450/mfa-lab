package com.mfalab.mfa;

import com.mfalab.otp.Base32;
import com.mfalab.otp.TotpConfig;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

final class OtpAuthUri {

    private OtpAuthUri() {
    }

    static String build(String issuer, String email, byte[] secret, TotpConfig config) {
        return "otpauth://totp/" + encode(issuer) + ":" + encode(email)
                + "?secret=" + Base32.encode(secret)
                + "&issuer=" + encode(issuer)
                + "&algorithm=" + config.algorithm().uriName()
                + "&digits=" + config.digits()
                + "&period=" + config.periodSeconds();
    }

    private static String encode(String value) {
        // URLEncoder는 공백을 +로 바꾸는데 인증 앱은 이를 그대로 +로 읽는다
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
