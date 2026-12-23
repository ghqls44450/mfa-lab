package com.mfalab.crypto;

import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecretCipherTest {

    private static final long USER_ID = 7L;
    private static final byte[] SECRET = "12345678901234567890".getBytes();

    private final String key1 = randomKey(32);
    private final String key2 = randomKey(32);
    private final SecretCipher cipher = new SecretCipher(new CryptoProperties(1, Map.of(1, key1)));

    @Test
    void roundTrips() {
        EncryptedSecret encrypted = cipher.encrypt(SECRET, USER_ID);

        assertThat(encrypted.nonce()).hasSize(12);
        assertThat(encrypted.ciphertext()).hasSize(SECRET.length + 16);
        assertThat(encrypted.keyVersion()).isEqualTo(1);
        assertThat(cipher.decrypt(encrypted, USER_ID)).isEqualTo(SECRET);
    }

    @Test
    void samePlaintextEncryptsDifferently() {
        EncryptedSecret first = cipher.encrypt(SECRET, USER_ID);
        EncryptedSecret second = cipher.encrypt(SECRET, USER_ID);

        assertThat(first.nonce()).isNotEqualTo(second.nonce());
        assertThat(first.ciphertext()).isNotEqualTo(second.ciphertext());
    }

    @Test
    void anyFlippedBitIsDetected() {
        EncryptedSecret encrypted = cipher.encrypt(SECRET, USER_ID);

        for (int bit = 0; bit < encrypted.ciphertext().length * 8; bit++) {
            byte[] tampered = encrypted.ciphertext().clone();
            tampered[bit / 8] ^= (byte) (1 << (bit % 8));
            EncryptedSecret broken = new EncryptedSecret(tampered, encrypted.nonce(), encrypted.keyVersion());

            assertThatThrownBy(() -> cipher.decrypt(broken, USER_ID)).isInstanceOf(DecryptionException.class);
        }
    }

    @Test
    void otherUsersCiphertextIsRejected() {
        EncryptedSecret encrypted = cipher.encrypt(SECRET, USER_ID);

        assertThatThrownBy(() -> cipher.decrypt(encrypted, USER_ID + 1)).isInstanceOf(DecryptionException.class);
    }

    @Test
    void oldKeyVersionStillDecryptsAfterRotation() {
        EncryptedSecret old = cipher.encrypt(SECRET, USER_ID);
        SecretCipher rotated = new SecretCipher(new CryptoProperties(2, Map.of(1, key1, 2, key2)));

        assertThat(rotated.decrypt(old, USER_ID)).isEqualTo(SECRET);
        assertThat(rotated.encrypt(SECRET, USER_ID).keyVersion()).isEqualTo(2);
    }

    @Test
    void differentKeyCannotDecrypt() {
        EncryptedSecret encrypted = cipher.encrypt(SECRET, USER_ID);
        SecretCipher other = new SecretCipher(new CryptoProperties(1, Map.of(1, key2)));

        assertThatThrownBy(() -> other.decrypt(encrypted, USER_ID)).isInstanceOf(DecryptionException.class);
    }

    @Test
    void refusesToStartWithBadKeys() {
        assertThatThrownBy(() -> new SecretCipher(new CryptoProperties(1, Map.of())))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new SecretCipher(new CryptoProperties(1, Map.of(1, ""))))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new SecretCipher(new CryptoProperties(1, Map.of(1, randomKey(16)))))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new SecretCipher(new CryptoProperties(1, Map.of(1, "not base64!"))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageNotContaining("not base64!");
    }

    @Test
    void propertiesDoNotPrintKeys() {
        assertThat(new CryptoProperties(1, Map.of(1, key1)).toString()).doesNotContain(key1);
    }

    private static String randomKey(int length) {
        byte[] bytes = new byte[length];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }
}
