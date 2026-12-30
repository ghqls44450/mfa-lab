package com.mfalab.support;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public class AuthClient {

    public static final String PASSWORD = "password123";

    private final TestRestTemplate rest;

    public AuthClient(TestRestTemplate rest) {
        this.rest = rest;
    }

    public static String randomEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    public ResponseEntity<JsonNode> signup(String email, String password) {
        return post("/api/auth/signup", Map.of("email", email, "password", password), null);
    }

    public ResponseEntity<JsonNode> login(String email, String password) {
        return post("/api/auth/login", Map.of("email", email, "password", password), null);
    }

    public ResponseEntity<JsonNode> signupAndLogin(String email) {
        signup(email, PASSWORD);
        return login(email, PASSWORD);
    }

    public ResponseEntity<JsonNode> refresh(String refreshToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.COOKIE, "refresh_token=" + refreshToken);
        return rest.exchange("/api/auth/refresh", HttpMethod.POST, new HttpEntity<>(headers), JsonNode.class);
    }

    public ResponseEntity<JsonNode> logout(String accessToken, String refreshToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        headers.add(HttpHeaders.COOKIE, "refresh_token=" + refreshToken);
        return rest.exchange("/api/auth/logout", HttpMethod.POST, new HttpEntity<>(headers), JsonNode.class);
    }

    public ResponseEntity<JsonNode> me(String accessToken) {
        HttpHeaders headers = new HttpHeaders();
        if (accessToken != null) {
            headers.setBearerAuth(accessToken);
        }
        return rest.exchange("/api/me", HttpMethod.GET, new HttpEntity<>(headers), JsonNode.class);
    }

    public ResponseEntity<JsonNode> enrollStart(String accessToken) {
        return post("/api/mfa/enroll/start", null, accessToken);
    }

    public ResponseEntity<JsonNode> enrollConfirm(String accessToken, String code) {
        return post("/api/mfa/enroll/confirm", Map.of("code", code), accessToken);
    }

    public ResponseEntity<JsonNode> mfaVerify(String mfaToken, String code) {
        return post("/api/auth/mfa/verify", Map.of("mfaToken", mfaToken, "code", code), null);
    }

    public ResponseEntity<JsonNode> mfaRecovery(String mfaToken, String recoveryCode) {
        return post("/api/auth/mfa/recovery", Map.of("mfaToken", mfaToken, "recoveryCode", recoveryCode), null);
    }

    public static String refreshCookieHeader(ResponseEntity<?> response) {
        List<String> cookies = response.getHeaders().getOrEmpty(HttpHeaders.SET_COOKIE);
        return cookies.stream()
                .filter(c -> c.startsWith("refresh_token="))
                .findFirst()
                .orElseThrow(() -> new AssertionError("refresh_token cookie not set"));
    }

    public static String refreshToken(ResponseEntity<?> response) {
        String header = refreshCookieHeader(response);
        return header.substring("refresh_token=".length(), header.indexOf(';'));
    }

    private ResponseEntity<JsonNode> post(String path, Object body, String accessToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (accessToken != null) {
            headers.setBearerAuth(accessToken);
        }
        return rest.exchange(path, HttpMethod.POST, new HttpEntity<>(body, headers), JsonNode.class);
    }
}
