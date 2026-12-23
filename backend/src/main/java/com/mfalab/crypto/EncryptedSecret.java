package com.mfalab.crypto;

public record EncryptedSecret(byte[] ciphertext, byte[] nonce, int keyVersion) {
}
