package com.mfalab.otp;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.util.OptionalLong;

public class Totp {

    private final TotpConfig config;
    private final Clock clock;

    public Totp(TotpConfig config, Clock clock) {
        this.config = config;
        this.clock = clock;
    }

    public TotpConfig config() {
        return config;
    }

    public long currentStep() {
        return stepAt(clock.instant());
    }

    public long stepAt(Instant instant) {
        return Math.floorDiv(instant.getEpochSecond(), config.periodSeconds());
    }

    public long secondsRemaining() {
        long period = config.periodSeconds();
        return period - Math.floorMod(clock.instant().getEpochSecond(), period);
    }

    public String generate(byte[] secret, long step) {
        return Hotp.generate(secret, step, config.algorithm(), config.digits());
    }

    public String now(byte[] secret) {
        return generate(secret, currentStep());
    }

    // lastUsedStep 이하 스텝은 이미 쓴 코드로 보고 거부한다
    public OptionalLong verify(byte[] secret, String code, long lastUsedStep) {
        if (!isWellFormed(code)) {
            return OptionalLong.empty();
        }
        byte[] input = code.getBytes(StandardCharsets.US_ASCII);
        long current = currentStep();
        long matched = -1;
        // 일치하는 스텝을 찾아도 끝까지 돌려서 몇 번째에서 맞았는지가 응답 시간에 드러나지 않게 한다
        for (long step = current - config.window(); step <= current + config.window(); step++) {
            byte[] expected = generate(secret, step).getBytes(StandardCharsets.US_ASCII);
            if (MessageDigest.isEqual(expected, input) && step > lastUsedStep && matched < 0) {
                matched = step;
            }
        }
        return matched < 0 ? OptionalLong.empty() : OptionalLong.of(matched);
    }

    private boolean isWellFormed(String code) {
        if (code == null || code.length() != config.digits()) {
            return false;
        }
        for (int i = 0; i < code.length(); i++) {
            char c = code.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return true;
    }
}
