package com.mfalab.mfa;

import com.mfalab.common.BusinessException;
import com.mfalab.common.ErrorCode;
import com.mfalab.crypto.SecretCipher;
import com.mfalab.otp.Totp;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MfaVerifyService {

    private final UserTotpRepository userTotpRepository;
    private final SecretCipher secretCipher;
    private final Totp totp;
    private final MfaAttemptLimiter attemptLimiter;
    private final RecoveryCodeService recoveryCodeService;

    public MfaVerifyService(UserTotpRepository userTotpRepository,
                            SecretCipher secretCipher,
                            Totp totp,
                            MfaAttemptLimiter attemptLimiter,
                            RecoveryCodeService recoveryCodeService) {
        this.userTotpRepository = userTotpRepository;
        this.secretCipher = secretCipher;
        this.totp = totp;
        this.attemptLimiter = attemptLimiter;
        this.recoveryCodeService = recoveryCodeService;
    }

    // 로그인할 때 입력한 6자리 코드를 확인한다. 틀리면 예외를 던진다
    @Transactional
    public void verify(Long userId, String code) {
        // 동시에 찍어도 정해진 횟수까지만 검사하도록 먼저 센다
        attemptLimiter.recordAttempt(userId);
        UserTotp userTotp = userTotpRepository.findByUserIdForUpdate(userId)
                .filter(UserTotp::isActive)
                .orElseThrow(() -> new BusinessException(ErrorCode.MFA_TOKEN_INVALID));
        byte[] secret = secretCipher.decrypt(userTotp.encryptedSecret(), userId);
        long usedStep = totp.verify(secret, code, userTotp.getLastUsedStep())
                .orElseThrow(() -> new BusinessException(ErrorCode.MFA_INVALID_CODE));
        userTotp.recordUsedStep(usedStep);
        attemptLimiter.reset(userId);
    }

    // 6자리 코드 대신 복구 코드를 확인한다. 시도 횟수는 6자리 코드와 함께 센다
    @Transactional
    public void verifyRecoveryCode(Long userId, String recoveryCode) {
        attemptLimiter.recordAttempt(userId);
        recoveryCodeService.use(userId, recoveryCode);
        attemptLimiter.reset(userId);
    }
}
