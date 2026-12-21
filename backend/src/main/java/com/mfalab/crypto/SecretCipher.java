package com.mfalab.crypto;

import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

@Component
public class SecretCipher {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int KEY_BYTES = 32;
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final Map<Integer, SecretKey> keys = new HashMap<>();
    private final int currentKeyVersion;
    private final SecureRandom random = new SecureRandom();

    public SecretCipher(CryptoProperties properties) {
        if (properties.keys() != null) {
            properties.keys().forEach((version, encoded) -> keys.put(version, toKey(version, encoded)));
        }
        this.currentKeyVersion = properties.currentKeyVersion();
        if (!keys.containsKey(currentKeyVersion)) {
            throw new IllegalStateException("No encryption key for current version " + currentKeyVersion);
        }
    }

    public EncryptedSecret encrypt(byte[] plaintext, long userId) {
        byte[] nonce = new byte[NONCE_BYTES];
        random.nextBytes(nonce);
        try {
            Cipher cipher = cipher(Cipher.ENCRYPT_MODE, keys.get(currentKeyVersion), nonce, userId);
            return new EncryptedSecret(cipher.doFinal(plaintext), nonce, currentKeyVersion);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Failed to encrypt secret", e);
        }
    }

    public byte[] decrypt(EncryptedSecret encrypted, long userId) {
        SecretKey key = keys.get(encrypted.keyVersion());
        if (key == null) {
            throw new IllegalStateException("No encryption key for version " + encrypted.keyVersion());
        }
        try {
            return cipher(Cipher.DECRYPT_MODE, key, encrypted.nonce(), userId).doFinal(encrypted.ciphertext());
        } catch (GeneralSecurityException e) {
            throw new DecryptionException("Failed to decrypt secret", e);
        }
    }

    private static Cipher cipher(int mode, SecretKey key, byte[] nonce, long userId) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, nonce));
        // 암호문을 다른 사용자 행으로 옮기면 태그 검증에서 실패한다
        cipher.updateAAD(ByteBuffer.allocate(Long.BYTES).putLong(userId).array());
        return cipher;
    }

    private static SecretKey toKey(int version, String encoded) {
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(encoded.trim());
        } catch (IllegalArgumentException e) {
            // 원인 예외 메시지에 키 일부가 들어갈 수 있어 연결하지 않는다
            throw new IllegalStateException("Encryption key version " + version + " is not valid base64");
        }
        if (bytes.length != KEY_BYTES) {
            throw new IllegalStateException("Encryption key version " + version + " must be 32 bytes");
        }
        return new SecretKeySpec(bytes, "AES");
    }
}
