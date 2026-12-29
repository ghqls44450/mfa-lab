package com.mfalab.mfa;

import com.mfalab.crypto.EncryptedSecret;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "user_totp")
public class UserTotp {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(name = "secret_ciphertext", nullable = false)
    private byte[] secretCiphertext;

    @Column(name = "secret_nonce", nullable = false)
    private byte[] secretNonce;

    @Column(name = "key_version", nullable = false)
    private int keyVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TotpStatus status;

    @Column(name = "pending_expires_at")
    private Instant pendingExpiresAt;

    @Column(name = "last_used_step", nullable = false)
    private long lastUsedStep;

    @Column(name = "activated_at")
    private Instant activatedAt;

    protected UserTotp() {
    }

    public UserTotp(Long userId) {
        this.userId = userId;
    }

    public void startPending(EncryptedSecret secret, Instant expiresAt) {
        this.secretCiphertext = secret.ciphertext();
        this.secretNonce = secret.nonce();
        this.keyVersion = secret.keyVersion();
        this.status = TotpStatus.PENDING;
        this.pendingExpiresAt = expiresAt;
        this.lastUsedStep = 0;
        this.activatedAt = null;
    }

    public void activate(long usedStep, Instant now) {
        this.status = TotpStatus.ACTIVE;
        this.pendingExpiresAt = null;
        this.lastUsedStep = usedStep;
        this.activatedAt = now;
    }

    public boolean isActive() {
        return status == TotpStatus.ACTIVE;
    }

    public void recordUsedStep(long usedStep) {
        this.lastUsedStep = usedStep;
    }

    public boolean isConfirmable(Instant now) {
        return status == TotpStatus.PENDING && pendingExpiresAt.isAfter(now);
    }

    public EncryptedSecret encryptedSecret() {
        return new EncryptedSecret(secretCiphertext, secretNonce, keyVersion);
    }

    public TotpStatus getStatus() {
        return status;
    }

    public long getLastUsedStep() {
        return lastUsedStep;
    }

    public Instant getActivatedAt() {
        return activatedAt;
    }
}
