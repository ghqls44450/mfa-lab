package com.mfalab.auth;

import com.mfalab.support.MutableClock;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class JwtProviderTest {

    private static final String SECRET = "Yb5oj0RWYIGZSyNChvDeyc9Dzsf8IPElCUrnKpV/5YY=";
    private static final String OTHER_SECRET = "6/1YMHnCETcZtz97HAkD576YcQtLr5Vx62G9LDw+7bs=";

    private final MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
    private final JwtProvider provider = new JwtProvider(properties(SECRET), clock);

    @Test
    void issuedTokenParsesToUserId() {
        String token = provider.issueAccessToken(42L);

        assertThat(provider.parseAccessToken(token)).contains(42L);
    }

    @Test
    void tokenIsRejectedAfterTtl() {
        String token = provider.issueAccessToken(42L);

        clock.advance(Duration.ofMinutes(14));
        assertThat(provider.parseAccessToken(token)).isPresent();

        clock.advance(Duration.ofMinutes(1).plusSeconds(1));
        assertThat(provider.parseAccessToken(token)).isEmpty();
    }

    @Test
    void tokenSignedWithOtherKeyIsRejected() {
        String token = new JwtProvider(properties(OTHER_SECRET), clock).issueAccessToken(42L);

        assertThat(provider.parseAccessToken(token)).isEmpty();
    }

    @Test
    void tamperedPayloadIsRejected() {
        String[] parts = provider.issueAccessToken(42L).split("\\.");
        String forgedPayload = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"1\",\"type\":\"ACCESS\"}".getBytes());

        assertThat(provider.parseAccessToken(parts[0] + "." + forgedPayload + "." + parts[2])).isEmpty();
    }

    @Test
    void mfaTokenAndAccessTokenAreNotInterchangeable() {
        String mfaToken = provider.issueMfaToken(42L);
        String accessToken = provider.issueAccessToken(42L);

        assertThat(provider.parseMfaToken(mfaToken)).contains(42L);
        assertThat(provider.parseAccessToken(mfaToken)).isEmpty();
        assertThat(provider.parseMfaToken(accessToken)).isEmpty();
    }

    @Test
    void garbageIsRejected() {
        assertThat(provider.parseAccessToken("not-a-jwt")).isEmpty();
        assertThat(provider.parseAccessToken("")).isEmpty();
    }

    private static AuthProperties properties(String secret) {
        return new AuthProperties(secret, Duration.ofMinutes(15), Duration.ofDays(14), Duration.ofMinutes(5), true);
    }
}
