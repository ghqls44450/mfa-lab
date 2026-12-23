package com.mfalab.mfa;

import com.fasterxml.jackson.databind.JsonNode;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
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
import org.springframework.http.ResponseEntity;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class MfaEnrollIntegrationTest {

    @Autowired
    TestRestTemplate rest;

    @Autowired
    MutableClock clock;

    @Autowired
    Totp totp;

    @Autowired
    UserTotpRepository userTotpRepository;

    AuthClient client;
    String email;
    String accessToken;

    @BeforeEach
    void setUp() {
        client = new AuthClient(rest);
        clock.set(Instant.now());
        email = AuthClient.randomEmail();
        accessToken = client.signupAndLogin(email).getBody().path("accessToken").asText();
    }

    @Test
    void enrollsWithCodeFromIssuedSecret() {
        byte[] secret = startAndGetSecret();
        assertThat(client.me(accessToken).getBody().path("mfaEnabled").asBoolean()).isFalse();

        ResponseEntity<JsonNode> confirm = client.enrollConfirm(accessToken, totp.now(secret));

        assertThat(confirm.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(client.me(accessToken).getBody().path("mfaEnabled").asBoolean()).isTrue();
        UserTotp saved = savedTotp();
        assertThat(saved.getStatus()).isEqualTo(TotpStatus.ACTIVE);
        assertThat(saved.getActivatedAt()).isNotNull();
        assertThat(saved.getLastUsedStep()).isEqualTo(totp.currentStep());
    }

    @Test
    void qrCodeContainsSameSecretAsManualKey() throws Exception {
        ResponseEntity<JsonNode> start = client.enrollStart(accessToken);

        assertThat(start.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(start.getHeaders().getCacheControl()).contains("no-store");
        String manualKey = start.getBody().path("manualKey").asText();
        assertThat(manualKey).matches("([A-Z2-7]{4} ){7}[A-Z2-7]{4}");
        assertThat(readQr(start.getBody().path("qrImage").asText()))
                .startsWith("otpauth://totp/mfa-lab:" + email.replace("@", "%40") + "?")
                .contains("secret=" + manualKey.replace(" ", "") + "&");
    }

    @Test
    void secretIsStoredEncrypted() {
        byte[] secret = startAndGetSecret();

        byte[] stored = savedTotp().encryptedSecret().ciphertext();
        assertThat(stored).hasSize(secret.length + 16);
        assertThat(HexFormat.of().formatHex(stored)).doesNotContain(HexFormat.of().formatHex(secret));
    }

    @Test
    void wrongCodeKeepsEnrollmentPending() {
        byte[] secret = startAndGetSecret();
        String outsideWindow = totp.generate(secret, totp.currentStep() + 5);

        ResponseEntity<JsonNode> confirm = client.enrollConfirm(accessToken, outsideWindow);

        assertThat(confirm.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(confirm.getBody().path("code").asText()).isEqualTo("MFA_INVALID_CODE");
        assertThat(savedTotp().getStatus()).isEqualTo(TotpStatus.PENDING);
        assertThat(client.enrollConfirm(accessToken, totp.now(secret)).getStatusCode())
                .isEqualTo(HttpStatus.NO_CONTENT);
    }

    @Test
    void malformedCodeIsBadRequest() {
        startAndGetSecret();

        assertThat(client.enrollConfirm(accessToken, "12a456").getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(client.enrollConfirm(accessToken, "").getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void enrollmentExpiresAfterTenMinutes() {
        byte[] secret = startAndGetSecret();
        clock.advance(Duration.ofMinutes(10));

        assertError(client.enrollConfirm(accessToken, totp.now(secret)), HttpStatus.GONE, "MFA_ENROLL_EXPIRED");

        byte[] restarted = startAndGetSecret();
        assertThat(client.enrollConfirm(accessToken, totp.now(restarted)).getStatusCode())
                .isEqualTo(HttpStatus.NO_CONTENT);
    }

    @Test
    void confirmWithoutStartIsRejected() {
        assertError(client.enrollConfirm(accessToken, "123456"), HttpStatus.GONE, "MFA_ENROLL_EXPIRED");
    }

    @Test
    void restartReplacesPreviousSecret() {
        byte[] first = startAndGetSecret();
        byte[] second = startAndGetSecret();

        assertThat(second).isNotEqualTo(first);
        assertError(client.enrollConfirm(accessToken, totp.now(first)), HttpStatus.UNAUTHORIZED, "MFA_INVALID_CODE");
        assertThat(client.enrollConfirm(accessToken, totp.now(second)).getStatusCode())
                .isEqualTo(HttpStatus.NO_CONTENT);
    }

    @Test
    void cannotEnrollAgainWhenAlreadyEnabled() {
        byte[] secret = startAndGetSecret();
        client.enrollConfirm(accessToken, totp.now(secret));

        assertError(client.enrollStart(accessToken), HttpStatus.CONFLICT, "MFA_ALREADY_ENABLED");
        assertError(client.enrollConfirm(accessToken, totp.now(secret)), HttpStatus.CONFLICT, "MFA_ALREADY_ENABLED");
    }

    @Test
    void enrollRequiresLogin() {
        assertError(client.enrollStart(null), HttpStatus.UNAUTHORIZED, "AUTH_REQUIRED");
        assertError(client.enrollConfirm(null, "123456"), HttpStatus.UNAUTHORIZED, "AUTH_REQUIRED");
    }

    private byte[] startAndGetSecret() {
        ResponseEntity<JsonNode> start = client.enrollStart(accessToken);
        assertThat(start.getStatusCode()).isEqualTo(HttpStatus.OK);
        return Base32.decode(start.getBody().path("manualKey").asText());
    }

    private UserTotp savedTotp() {
        long userId = client.me(accessToken).getBody().path("id").asLong();
        return userTotpRepository.findByUserId(userId).orElseThrow();
    }

    private static void assertError(ResponseEntity<JsonNode> response, HttpStatus status, String code) {
        assertThat(response.getStatusCode()).isEqualTo(status);
        assertThat(response.getBody().path("code").asText()).isEqualTo(code);
    }

    private static String readQr(String dataUri) throws Exception {
        byte[] png = Base64.getDecoder().decode(dataUri.substring("data:image/png;base64,".length()));
        var source = new BufferedImageLuminanceSource(ImageIO.read(new ByteArrayInputStream(png)));
        return new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(source))).getText();
    }
}
