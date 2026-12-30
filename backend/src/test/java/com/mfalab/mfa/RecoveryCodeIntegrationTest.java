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
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class RecoveryCodeIntegrationTest {

    private static final String UNKNOWN_CODE = "AAAA-AAAA-AAAA-AAAA";

    @Autowired
    TestRestTemplate rest;

    @Autowired
    MutableClock clock;

    @Autowired
    Totp totp;

    @Autowired
    RecoveryCodeRepository repository;

    AuthClient client;
    Account account;

    @BeforeEach
    void setUpUserWithMfa() {
        client = new AuthClient(rest);
        clock.set(Instant.now());
        account = enroll();
    }

    @Test
    void enrollmentIssuesTenDifferentCodes() {
        assertThat(account.codes()).hasSize(10).doesNotHaveDuplicates()
                .allMatch(code -> code.matches("([A-Z2-7]{4}-){3}[A-Z2-7]{4}"));
    }

    // DB가 털려도 원래 코드는 알 수 없어야 한다
    @Test
    void onlyHashesAreStored() {
        List<RecoveryCode> saved = repository.findByUserId(account.userId());

        assertThat(saved).hasSize(10).allMatch(code -> code.getUsedAt() == null);
        assertThat(saved).extracting(RecoveryCode::getCodeHash)
                .allMatch(hash -> hash.matches("[0-9a-f]{64}"))
                .containsExactlyInAnyOrderElementsOf(
                        account.codes().stream().map(RecoveryCodeFormat::hash).toList());
    }

    @Test
    void recoveryCodeCompletesLogin() {
        ResponseEntity<JsonNode> recovered = client.mfaRecovery(mfaToken(), account.codes().getFirst());

        assertThat(recovered.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(client.me(recovered.getBody().path("accessToken").asText()).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(repository.findByUserId(account.userId())).filteredOn(code -> code.getUsedAt() != null).hasSize(1);
    }

    @Test
    void lowercaseWithoutDashesIsAccepted() {
        String typed = account.codes().getFirst().toLowerCase().replace("-", "");

        assertThat(client.mfaRecovery(mfaToken(), typed).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void usedCodeIsRejectedButOthersStillWork() {
        assertThat(client.mfaRecovery(mfaToken(), account.codes().get(0)).getStatusCode()).isEqualTo(HttpStatus.OK);

        assertInvalid(client.mfaRecovery(mfaToken(), account.codes().get(0)));
        assertThat(client.mfaRecovery(mfaToken(), account.codes().get(1)).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void unknownCodeAndOtherUsersCodeAreRejected() {
        Account other = enroll();

        assertInvalid(client.mfaRecovery(mfaToken(), UNKNOWN_CODE));
        assertInvalid(client.mfaRecovery(mfaToken(), other.codes().getFirst()));
    }

    @Test
    void sameCodeSentConcurrentlySucceedsOnlyOnce() throws Exception {
        String mfaToken = mfaToken();
        String code = account.codes().getFirst();
        int requests = 5;
        CountDownLatch ready = new CountDownLatch(requests);
        CountDownLatch go = new CountDownLatch(1);

        List<Future<HttpStatusCode>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(requests)) {
            for (int i = 0; i < requests; i++) {
                results.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return client.mfaRecovery(mfaToken, code).getStatusCode();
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
        assertThat(statuses).filteredOn(HttpStatus.UNAUTHORIZED::equals).hasSize(4);
    }

    // 6자리 코드로 3번, 복구 코드로 2번 틀리면 합쳐서 5번이다
    @Test
    void attemptsAreCountedTogetherWithTotp() {
        String wrongTotp = totp.generate(account.secret(), totp.currentStep() + 5);
        for (int i = 0; i < 3; i++) {
            client.mfaVerify(mfaToken(), wrongTotp);
        }
        for (int i = 0; i < 2; i++) {
            assertInvalid(client.mfaRecovery(mfaToken(), UNKNOWN_CODE));
        }

        ResponseEntity<JsonNode> blocked = client.mfaRecovery(mfaToken(), account.codes().getFirst());

        assertThat(blocked.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    private record Account(String email, Long userId, byte[] secret, List<String> codes) {
    }

    private Account enroll() {
        String email = AuthClient.randomEmail();
        String accessToken = client.signupAndLogin(email).getBody().path("accessToken").asText();
        byte[] secret = Base32.decode(client.enrollStart(accessToken).getBody().path("manualKey").asText());
        ResponseEntity<JsonNode> confirm = client.enrollConfirm(accessToken, totp.now(secret));
        assertThat(confirm.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<String> codes = new ArrayList<>();
        confirm.getBody().path("recoveryCodes").forEach(code -> codes.add(code.asText()));
        return new Account(email, client.me(accessToken).getBody().path("id").asLong(), secret, codes);
    }

    private String mfaToken() {
        return client.login(account.email(), AuthClient.PASSWORD).getBody().path("mfaToken").asText();
    }

    private static void assertInvalid(ResponseEntity<JsonNode> response) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody().path("code").asText()).isEqualTo("MFA_INVALID_RECOVERY_CODE");
    }
}
