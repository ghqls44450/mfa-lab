package com.mfalab.mfa;

import com.mfalab.otp.Base32;
import com.mfalab.otp.TotpConfig;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OtpAuthUriTest {

    private static final byte[] SECRET = Base32.decode("JBSWY3DPEHPK3PXP");

    @Test
    void buildsStandardUri() {
        assertThat(OtpAuthUri.build("mfa-lab", "user@example.com", SECRET, TotpConfig.DEFAULT))
                .isEqualTo("otpauth://totp/mfa-lab:user%40example.com?secret=JBSWY3DPEHPK3PXP"
                        + "&issuer=mfa-lab&algorithm=SHA1&digits=6&period=30");
    }

    @Test
    void escapesReservedCharacters() {
        assertThat(OtpAuthUri.build("my lab", "a+b&c@example.com", SECRET, TotpConfig.DEFAULT))
                .startsWith("otpauth://totp/my%20lab:a%2Bb%26c%40example.com?")
                .contains("&issuer=my%20lab&");
    }
}
