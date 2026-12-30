package com.mfalab.mfa;

import com.mfalab.auth.User;
import com.mfalab.auth.UserRepository;
import com.mfalab.common.BusinessException;
import com.mfalab.common.ErrorCode;
import com.mfalab.crypto.SecretCipher;
import com.mfalab.mfa.MfaDtos.EnrollStartResponse;
import com.mfalab.otp.Base32;
import com.mfalab.otp.SecretGenerator;
import com.mfalab.otp.Totp;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
public class MfaEnrollService {

    private final UserRepository userRepository;
    private final UserTotpRepository userTotpRepository;
    private final SecretGenerator secretGenerator;
    private final SecretCipher secretCipher;
    private final QrCodeGenerator qrCodeGenerator;
    private final Totp totp;
    private final MfaProperties properties;
    private final RecoveryCodeService recoveryCodeService;
    private final Clock clock;

    public MfaEnrollService(UserRepository userRepository,
                            UserTotpRepository userTotpRepository,
                            SecretGenerator secretGenerator,
                            SecretCipher secretCipher,
                            QrCodeGenerator qrCodeGenerator,
                            Totp totp,
                            MfaProperties properties,
                            RecoveryCodeService recoveryCodeService,
                            Clock clock) {
        this.userRepository = userRepository;
        this.userTotpRepository = userTotpRepository;
        this.secretGenerator = secretGenerator;
        this.secretCipher = secretCipher;
        this.qrCodeGenerator = qrCodeGenerator;
        this.totp = totp;
        this.properties = properties;
        this.recoveryCodeService = recoveryCodeService;
        this.clock = clock;
    }

    @Transactional
    public EnrollStartResponse start(Long userId) {
        User user = lockUserWithoutMfa(userId);
        byte[] secret = secretGenerator.generate();
        Instant expiresAt = clock.instant().plus(properties.enrollTtl());

        UserTotp userTotp = userTotpRepository.findByUserId(userId).orElseGet(() -> new UserTotp(userId));
        userTotp.startPending(secretCipher.encrypt(secret, userId), expiresAt);
        userTotpRepository.save(userTotp);

        String uri = OtpAuthUri.build(properties.issuer(), user.getEmail(), secret, totp.config());
        return new EnrollStartResponse(
                qrCodeGenerator.toDataUri(uri),
                SecretGenerator.formatForDisplay(Base32.encode(secret)),
                expiresAt);
    }

    @Transactional
    public List<String> confirm(Long userId, String code) {
        User user = lockUserWithoutMfa(userId);
        Instant now = clock.instant();
        UserTotp userTotp = userTotpRepository.findByUserId(userId)
                .filter(t -> t.isConfirmable(now))
                .orElseThrow(() -> new BusinessException(ErrorCode.MFA_ENROLL_EXPIRED));

        byte[] secret = secretCipher.decrypt(userTotp.encryptedSecret(), userId);
        long usedStep = totp.verify(secret, code, userTotp.getLastUsedStep())
                .orElseThrow(() -> new BusinessException(ErrorCode.MFA_INVALID_CODE));

        userTotp.activate(usedStep, now);
        user.enableMfa(now);
        return recoveryCodeService.issue(userId);
    }

    // 같은 사용자의 시작·확인 요청이 겹치지 않도록 사용자 행을 잠근다
    private User lockUserWithoutMfa(Long userId) {
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.AUTH_REQUIRED));
        if (user.isMfaEnabled()) {
            throw new BusinessException(ErrorCode.MFA_ALREADY_ENABLED);
        }
        return user;
    }
}
