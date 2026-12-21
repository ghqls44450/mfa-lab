package com.mfalab.otp;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HotpTest {

    private static final byte[] SECRET = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

    // RFC 4226 Appendix D
    @ParameterizedTest
    @CsvSource({
            "0, cc93cf18508d94934c64b65d8ba7667fb7cde4b0, 4c93cf18, 755224",
            "1, 75a48a19d4cbe100644e8ac1397eea747a2d33ab, 41397eea, 287082",
            "2, 0bacb7fa082fef30782211938bc1c5e70416ff44, 082fef30, 359152",
            "3, 66c28227d03a2d5529262ff016a1e6ef76557ece, 66ef7655, 969429",
            "4, a904c900a64b35909874b33e61c5938a8e15ed1c, 61c5938a, 338314",
            "5, a37e783d7b7233c083d4f62926c7a25f238d0316, 33c083d4, 254676",
            "6, bc9cd28561042c83f219324d3c607256c03272ae, 7256c032, 287922",
            "7, a4fb960c0bc06e1eabb804e5b397cdc4b45596fa, 04e5b397, 162583",
            "8, 1b3c89f65e6c9e883012052823443f048b4332db, 2823443f, 399871",
            "9, 1637409809a679dc698207310c8c7fc07290d9e5, 2679dc69, 520489"
    })
    void rfc4226Vectors(long counter, String hmacHex, String truncatedHex, String code) {
        byte[] hmac = Hotp.hmac(SECRET, counter, HmacAlgorithm.SHA1);

        assertThat(HexFormat.of().formatHex(hmac)).isEqualTo(hmacHex);
        assertThat(Hotp.truncate(hmac)).isEqualTo(Integer.parseInt(truncatedHex, 16));
        assertThat(Hotp.generate(SECRET, counter, HmacAlgorithm.SHA1, 6)).isEqualTo(code);
    }

    @Test
    void offsetComesFromLowNibbleOfLastByte() {
        byte[] hmac = HexFormat.of().parseHex("1f8698690e02ca16618550ef7f19da8e945b555a");

        assertThat(Hotp.offset(hmac)).isEqualTo(0xa);
        assertThat(Hotp.truncate(hmac)).isEqualTo(0x50ef7f19);
    }

    @Test
    void truncateClearsSignBit() {
        byte[] hmac = new byte[20];
        java.util.Arrays.fill(hmac, (byte) 0xFF);
        hmac[19] = 0x00;

        assertThat(Hotp.truncate(hmac)).isEqualTo(0x7FFFFFFF);
    }

    @Test
    void formatPadsLeadingZeros() {
        assertThat(Hotp.format(42, 6)).isEqualTo("000042");
        assertThat(Hotp.format(1_000_042, 6)).isEqualTo("000042");
        assertThat(Hotp.format(42, 8)).isEqualTo("00000042");
    }

    @Test
    void rejectsUnsupportedDigits() {
        assertThatThrownBy(() -> Hotp.format(1, 5)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Hotp.format(1, 9)).isInstanceOf(IllegalArgumentException.class);
    }
}
