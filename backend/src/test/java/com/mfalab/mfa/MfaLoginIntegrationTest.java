package com.mfalab.mfa;

import com.fasterxml.jackson.databind.JsonNode;
import com.mfalab.IntegrationTest;
import com.mfalab.otp.Base32;
import com.mfalab.otp.Totp;
import com.mfalab.support.AuthClient;
import com.mfalab.support.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class MfaLoginIntegrationTest {

    @Autowired
    TestRestTemplate rest;

    @Autowired
    MutableClock clock;

    @Autowired
    Totp totp;

    AuthClient client;
    String email;
    byte[] secret;
    String enrollCode;

    @BeforeEach
    void setUpUserWithMfa() {
        client = new AuthClient(rest);
        clock.set(Instant.now());
        email = AuthClient.randomEmail();
        String accessToken = client.signupAndLogin(email).getBody().path("accessToken").asText();
        secret = Base32.decode(client.enrollStart(accessToken).getBody().path("manualKey").asText());
        enrollCode = totp.now(secret);
        assertThat(client.enrollConfirm(accessToken, enrollCode).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }

    // 비밀번호만 맞으면 임시 번호표만 주고, 진짜 출입증과 재발급권은 주지 않는다
    @Test
    void passwordAloneGivesOnlyMfaToken() {
        ResponseEntity<JsonNode> login = client.login(email, AuthClient.PASSWORD);

        assertThat(login.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(login.getBody().path("status").asText()).isEqualTo("MFA_REQUIRED");
        assertThat(login.getBody().path("mfaToken").asText()).isNotBlank();
        assertThat(login.getBody().has("accessToken")).isFalse();
        assertThat(login.getHeaders().get(HttpHeaders.SET_COOKIE)).isNull();
    }

    // 임시 번호표를 진짜 출입증처럼 쓸 수 없다
    @Test
    void mfaTokenCannotBeUsedAsAccessToken() {
        assertError(client.me(loginAndGetMfaToken()), "AUTH_REQUIRED");
    }

    @Test
    void correctCodeCompletesLogin() {
        String mfaToken = loginAndGetMfaToken();
        nextStep();

        ResponseEntity<JsonNode> verified = client.mfaVerify(mfaToken, totp.now(secret));

        assertThat(verified.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(verified.getBody().path("status").asText()).isEqualTo("AUTHENTICATED");
        assertThat(client.me(verified.getBody().path("accessToken").asText()).getBody().path("email").asText())
                .isEqualTo(email);
        assertThat(client.refresh(AuthClient.refreshToken(verified)).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void wrongCodeIsRejected() {
        String outsideWindow = totp.generate(secret, totp.currentStep() + 5);

        assertError(client.mfaVerify(loginAndGetMfaToken(), outsideWindow), "MFA_INVALID_CODE");
    }

    // 옆 사람이 방금 쓴 코드를 따라 입력해도 통과하지 못한다
    @Test
    void usedCodeCannotBeUsedAgain() {
        nextStep();
        String code = totp.now(secret);
        assertThat(client.mfaVerify(loginAndGetMfaToken(), code).getStatusCode()).isEqualTo(HttpStatus.OK);

        assertError(client.mfaVerify(loginAndGetMfaToken(), code), "MFA_INVALID_CODE");
    }

    // 같은 코드로 정확히 동시에 요청해도 한 번만 통과한다
    @Test
    void sameCodeSentConcurrentlySucceedsOnlyOnce() throws Exception {
        nextStep();
        String code = totp.now(secret);
        String mfaToken = loginAndGetMfaToken();
        int requests = 8;
        CountDownLatch ready = new CountDownLatch(requests);
        CountDownLatch go = new CountDownLatch(1);

        List<Future<HttpStatusCode>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(requests)) {
            for (int i = 0; i < requests; i++) {
                results.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return client.mfaVerify(mfaToken, code).getStatusCode();
                }));
            }
            ready.await();
            go.countDown();
        }

        List<HttpStatusCode> statuses = new ArrayList<>();
        for (Future<HttpStatusCode> result : results) {
            statuses.add(result.get());
        }
        assertThat(statuses).filteredOn(HttpStatus.OK::equals).hasSize(1);
        assertThat(statuses).filteredOn(HttpStatus.UNAUTHORIZED::equals).hasSize(requests - 1);
    }

    @Test
    void codeUsedForEnrollmentCannotBeUsedForLogin() {
        assertError(client.mfaVerify(loginAndGetMfaToken(), enrollCode), "MFA_INVALID_CODE");
    }

    @Test
    void mfaTokenExpiresAfterFiveMinutes() {
        String mfaToken = loginAndGetMfaToken();
        clock.advance(Duration.ofMinutes(5).plusSeconds(1));

        assertError(client.mfaVerify(mfaToken, totp.now(secret)), "MFA_TOKEN_INVALID");
    }

    @Test
    void forgedMfaTokenIsRejected() {
        assertError(client.mfaVerify("not-a-token", totp.now(secret)), "MFA_TOKEN_INVALID");
    }

    private String loginAndGetMfaToken() {
        return client.login(email, AuthClient.PASSWORD).getBody().path("mfaToken").asText();
    }

    // 등록할 때 이미 코드를 하나 썼으므로 다음 칸으로 넘어간다
    private void nextStep() {
        clock.advance(Duration.ofSeconds(30));
    }

    private static void assertError(ResponseEntity<JsonNode> response, String code) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody().path("code").asText()).isEqualTo(code);
    }
}
