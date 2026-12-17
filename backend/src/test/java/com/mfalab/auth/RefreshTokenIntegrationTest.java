package com.mfalab.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.mfalab.IntegrationTest;
import com.mfalab.support.AuthClient;
import com.mfalab.support.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static com.mfalab.support.AuthClient.randomEmail;
import static com.mfalab.support.AuthClient.refreshToken;
import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class RefreshTokenIntegrationTest {

    @Autowired
    TestRestTemplate rest;

    @Autowired
    MutableClock clock;

    @Autowired
    RefreshTokenRepository refreshTokenRepository;

    AuthClient client;

    @BeforeEach
    void setUp() {
        client = new AuthClient(rest);
        clock.set(Instant.now());
    }

    @Test
    void refreshRotatesToken() {
        ResponseEntity<JsonNode> login = client.signupAndLogin(randomEmail());
        String first = refreshToken(login);

        ResponseEntity<JsonNode> refreshed = client.refresh(first);

        assertThat(refreshed.getStatusCode()).isEqualTo(HttpStatus.OK);
        String second = refreshToken(refreshed);
        assertThat(second).isNotEqualTo(first);
        assertThat(client.me(refreshed.getBody().path("accessToken").asText()).getStatusCode())
                .isEqualTo(HttpStatus.OK);

        RefreshToken old = refreshTokenRepository.findByTokenHash(TokenHasher.sha256(first)).orElseThrow();
        RefreshToken next = refreshTokenRepository.findByTokenHash(TokenHasher.sha256(second)).orElseThrow();
        assertThat(old.getRevokedAt()).isNotNull();
        assertThat(old.getReplacedById()).isEqualTo(next.getId());
        assertThat(next.getFamilyId()).isEqualTo(old.getFamilyId());
    }

    @Test
    void reusingRotatedTokenRevokesWholeFamily() {
        String first = refreshToken(client.signupAndLogin(randomEmail()));
        String second = refreshToken(client.refresh(first));
        String third = refreshToken(client.refresh(second));

        ResponseEntity<JsonNode> reuse = client.refresh(first);

        assertThat(reuse.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(reuse.getBody().path("code").asText()).isEqualTo("REFRESH_INVALID");
        assertThat(AuthClient.refreshCookieHeader(reuse)).contains("Max-Age=0");

        assertThat(client.refresh(third).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        RefreshToken latest = refreshTokenRepository.findByTokenHash(TokenHasher.sha256(third)).orElseThrow();
        assertThat(latest.getRevokedAt()).isNotNull();
    }

    @Test
    void reuseDetectionDoesNotTouchOtherSessions() {
        String email = randomEmail();
        String sessionA = refreshToken(client.signupAndLogin(email));
        String sessionB = refreshToken(client.login(email, AuthClient.PASSWORD));

        client.refresh(sessionA);
        client.refresh(sessionA);

        assertThat(client.refresh(sessionB).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void expiredRefreshTokenIsRejected() {
        String token = refreshToken(client.signupAndLogin(randomEmail()));

        clock.advance(Duration.ofDays(14));

        assertThat(client.refresh(token).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void unknownRefreshTokenIsRejected() {
        assertThat(client.refresh("forged-token").getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void logoutRevokesRefreshToken() {
        ResponseEntity<JsonNode> login = client.signupAndLogin(randomEmail());
        String accessToken = login.getBody().path("accessToken").asText();
        String token = refreshToken(login);

        ResponseEntity<JsonNode> logout = client.logout(accessToken, token);

        assertThat(logout.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(AuthClient.refreshCookieHeader(logout)).contains("Max-Age=0");
        assertThat(client.refresh(token).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void concurrentRefreshWithSameTokenSucceedsOnlyOnce() throws Exception {
        String token = refreshToken(client.signupAndLogin(randomEmail()));
        int threads = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<HttpStatus>> results = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            results.add(executor.submit(() -> {
                start.await();
                return HttpStatus.valueOf(client.refresh(token).getStatusCode().value());
            }));
        }
        start.countDown();

        int ok = 0;
        for (Future<HttpStatus> result : results) {
            if (result.get() == HttpStatus.OK) {
                ok++;
            }
        }
        executor.shutdown();

        assertThat(ok).isEqualTo(1);
    }
}
