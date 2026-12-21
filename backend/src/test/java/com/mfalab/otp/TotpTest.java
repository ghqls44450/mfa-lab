package com.mfalab.otp;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.OptionalLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TotpTest {

    private static final byte[] SEED_SHA1 = ascii("12345678901234567890");
    private static final byte[] SEED_SHA256 = ascii("12345678901234567890123456789012");
    private static final byte[] SEED_SHA512 =
            ascii("1234567890123456789012345678901234567890123456789012345678901234");

    private static final byte[] SECRET = Base32.decode("JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP");
    private static final Instant BASE = Instant.parse("2026-01-01T00:00:15Z");

    // RFC 6238 Appendix B
    @ParameterizedTest
    @CsvSource({
            "59, 0000000000000001, 94287082, 46119246, 90693936",
            "1111111109, 00000000023523EC, 07081804, 68084774, 25091201",
            "1111111111, 00000000023523ED, 14050471, 67062674, 99943326",
            "1234567890, 000000000273EF07, 89005924, 91819424, 93441116",
            "2000000000, 0000000003F940AA, 69279037, 90698825, 38618901",
            "20000000000, 0000000027BC86AA, 65353130, 77737706, 47863826"
    })
    void rfc6238Vectors(long epochSeconds, String stepHex, String sha1, String sha256, String sha512) {
        Clock clock = Clock.fixed(Instant.ofEpochSecond(epochSeconds), ZoneOffset.UTC);

        Totp totpSha1 = new Totp(new TotpConfig(HmacAlgorithm.SHA1, 8, 30, 1), clock);
        Totp totpSha256 = new Totp(new TotpConfig(HmacAlgorithm.SHA256, 8, 30, 1), clock);
        Totp totpSha512 = new Totp(new TotpConfig(HmacAlgorithm.SHA512, 8, 30, 1), clock);

        assertThat(totpSha1.currentStep()).isEqualTo(Long.parseLong(stepHex, 16));
        assertThat(totpSha1.now(SEED_SHA1)).isEqualTo(sha1);
        assertThat(totpSha256.now(SEED_SHA256)).isEqualTo(sha256);
        assertThat(totpSha512.now(SEED_SHA512)).isEqualTo(sha512);
    }

    @Test
    void stepChangesEveryThirtySeconds() {
        assertThat(totpAt(Instant.ofEpochSecond(29)).currentStep()).isZero();
        assertThat(totpAt(Instant.ofEpochSecond(30)).currentStep()).isEqualTo(1);
        assertThat(totpAt(Instant.ofEpochSecond(29)).secondsRemaining()).isEqualTo(1);
        assertThat(totpAt(Instant.ofEpochSecond(30)).secondsRemaining()).isEqualTo(30);
    }

    @Test
    void acceptsPreviousCurrentAndNextStep() {
        Totp totp = totpAt(BASE);
        long current = totp.currentStep();

        for (long offset = -1; offset <= 1; offset++) {
            String code = totp.generate(SECRET, current + offset);
            assertThat(totp.verify(SECRET, code, 0)).hasValue(current + offset);
        }
    }

    @Test
    void rejectsCodesOutsideWindow() {
        Totp totp = totpAt(BASE);
        long current = totp.currentStep();

        assertThat(totp.verify(SECRET, totp.generate(SECRET, current - 2), 0)).isEmpty();
        assertThat(totp.verify(SECRET, totp.generate(SECRET, current + 2), 0)).isEmpty();
    }

    @Test
    void codeFromPreviousStepStillWorksJustAfterBoundary() {
        String code = totpAt(Instant.ofEpochSecond(59)).now(SECRET);

        Totp oneSecondLater = totpAt(Instant.ofEpochSecond(60));
        Totp thirtyOneSecondsLater = totpAt(Instant.ofEpochSecond(90));

        assertThat(oneSecondLater.verify(SECRET, code, 0)).hasValue(1);
        assertThat(thirtyOneSecondsLater.verify(SECRET, code, 0)).isEmpty();
    }

    @Test
    void rejectsReplayOfSameStep() {
        Totp totp = totpAt(BASE);
        String code = totp.now(SECRET);

        OptionalLong first = totp.verify(SECRET, code, 0);
        assertThat(first).isPresent();

        assertThat(totp.verify(SECRET, code, first.getAsLong())).isEmpty();
    }

    @Test
    void rejectsOlderStepAfterNewerOneWasUsed() {
        Totp totp = totpAt(BASE);
        long current = totp.currentStep();

        String previousCode = totp.generate(SECRET, current - 1);

        assertThat(totp.verify(SECRET, previousCode, current)).isEmpty();
    }

    @Test
    void rejectsWrongCode() {
        Totp totp = totpAt(BASE);
        String code = totp.now(SECRET);
        String wrong = String.format("%06d", (Integer.parseInt(code) + 1) % 1_000_000);

        assertThat(totp.verify(SECRET, wrong, 0)).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"12345", "1234567", "12345a", " 12345", "１２３４５６"})
    void rejectsMalformedCode(String code) {
        assertThat(totpAt(BASE).verify(SECRET, code, 0)).isEmpty();
    }

    @Test
    void windowZeroAcceptsOnlyCurrentStep() {
        Totp totp = new Totp(new TotpConfig(HmacAlgorithm.SHA1, 6, 30, 0), Clock.fixed(BASE, ZoneOffset.UTC));
        long current = totp.currentStep();

        assertThat(totp.verify(SECRET, totp.generate(SECRET, current), 0)).hasValue(current);
        assertThat(totp.verify(SECRET, totp.generate(SECRET, current - 1), 0)).isEmpty();
    }

    @Test
    void configRejectsInvalidValues() {
        assertThatThrownBy(() -> new TotpConfig(HmacAlgorithm.SHA1, 5, 30, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TotpConfig(HmacAlgorithm.SHA1, 6, 0, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TotpConfig(HmacAlgorithm.SHA1, 6, 30, -1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Totp totpAt(Instant instant) {
        return new Totp(TotpConfig.DEFAULT, Clock.fixed(instant, ZoneOffset.UTC));
    }

    private static byte[] ascii(String s) {
        return s.getBytes(StandardCharsets.US_ASCII);
    }
}
