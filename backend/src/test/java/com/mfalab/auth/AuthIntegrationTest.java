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

import static com.mfalab.support.AuthClient.PASSWORD;
import static com.mfalab.support.AuthClient.randomEmail;
import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class AuthIntegrationTest {

    @Autowired
    TestRestTemplate rest;

    @Autowired
    MutableClock clock;

    AuthClient client;

    @BeforeEach
    void setUp() {
        client = new AuthClient(rest);
        clock.set(Instant.now());
    }

    @Test
    void userWithoutMfaIsAuthenticatedRightAfterPassword() {
        String email = randomEmail();
        assertThat(client.signup(email, PASSWORD).getStatusCode()).isEqualTo(HttpStatus.CREATED);

        ResponseEntity<JsonNode> login = client.login(email, PASSWORD);

        assertThat(login.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(login.getBody().path("status").asText()).isEqualTo("AUTHENTICATED");
        assertThat(AuthClient.refreshCookieHeader(login))
                .contains("HttpOnly", "SameSite=Strict", "Path=/api/auth");

        ResponseEntity<JsonNode> me = client.me(login.getBody().path("accessToken").asText());
        assertThat(me.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(me.getBody().path("email").asText()).isEqualTo(email);
        assertThat(me.getBody().path("mfaEnabled").asBoolean()).isFalse();
    }

    @Test
    void emailIsNormalized() {
        String email = randomEmail();
        client.signup(email.toUpperCase(), PASSWORD);

        assertThat(client.login(email, PASSWORD).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(client.signup(email, PASSWORD).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void weakPasswordIsRejected() {
        ResponseEntity<JsonNode> tooShort = client.signup(randomEmail(), "abc123");
        ResponseEntity<JsonNode> noDigit = client.signup(randomEmail(), "abcdefghij");

        assertThat(tooShort.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(noDigit.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(noDigit.getBody().path("code").asText()).isEqualTo("INVALID_REQUEST");
    }

    @Test
    void wrongPasswordAndUnknownEmailGetSameResponse() {
        String email = randomEmail();
        client.signup(email, PASSWORD);

        ResponseEntity<JsonNode> wrongPassword = client.login(email, "wrong-password1");
        ResponseEntity<JsonNode> unknownEmail = client.login(randomEmail(), PASSWORD);

        assertThat(wrongPassword.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(unknownEmail.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(wrongPassword.getBody()).isEqualTo(unknownEmail.getBody());
        assertThat(wrongPassword.getBody().path("code").asText()).isEqualTo("AUTH_INVALID_CREDENTIALS");
    }

    @Test
    void meRequiresValidAccessToken() {
        ResponseEntity<JsonNode> noToken = client.me(null);
        assertThat(noToken.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(noToken.getBody().path("code").asText()).isEqualTo("AUTH_REQUIRED");

        String accessToken = client.signupAndLogin(randomEmail()).getBody().path("accessToken").asText();
        clock.advance(Duration.ofMinutes(16));

        assertThat(client.me(accessToken).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
