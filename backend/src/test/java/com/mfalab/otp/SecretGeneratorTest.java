package com.mfalab.otp;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SecretGeneratorTest {

    private final SecretGenerator generator = new SecretGenerator();

    @Test
    void generatesTwentyBytes() {
        byte[] secret = generator.generate();

        assertThat(secret).hasSize(20);
        assertThat(Base32.encode(secret)).hasSize(32);
    }

    @Test
    void generatesDifferentSecretsEachTime() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            seen.add(Base32.encode(generator.generate()));
        }

        assertThat(seen).hasSize(1000);
    }

    @Test
    void formatsInGroupsOfFour() {
        assertThat(SecretGenerator.formatForDisplay("JBSWY3DPEHPK3PXP")).isEqualTo("JBSW Y3DP EHPK 3PXP");
        assertThat(SecretGenerator.formatForDisplay("JBSWY3")).isEqualTo("JBSW Y3");
        assertThat(SecretGenerator.formatForDisplay("")).isEmpty();
    }

    @Test
    void displayFormatDecodesToSameSecret() {
        byte[] secret = generator.generate();
        String display = SecretGenerator.formatForDisplay(Base32.encode(secret));

        assertThat(Base32.decode(display)).isEqualTo(secret);
    }
}
