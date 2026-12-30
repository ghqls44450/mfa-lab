package com.mfalab.mfa;

import com.mfalab.common.BusinessException;
import com.mfalab.common.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

@Service
public class RecoveryCodeService {

    private static final int CODE_COUNT = 10;

    private final RecoveryCodeRepository repository;
    private final Clock clock;

    public RecoveryCodeService(RecoveryCodeRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    // 원래 코드는 여기서 돌려줄 때 한 번만 볼 수 있다
    @Transactional
    public List<String> issue(Long userId) {
        List<String> codes = new ArrayList<>();
        for (int i = 0; i < CODE_COUNT; i++) {
            String code = RecoveryCodeFormat.newCode();
            repository.save(new RecoveryCode(userId, RecoveryCodeFormat.hash(code), clock.instant()));
            codes.add(code);
        }
        return codes;
    }

    // 맞는 코드면 썼다고 표시한다. 틀렸거나 이미 쓴 코드면 예외를 던진다
    @Transactional
    public void use(Long userId, String code) {
        int updated = repository.markUsed(userId, RecoveryCodeFormat.hash(code), clock.instant());
        if (updated == 0) {
            throw new BusinessException(ErrorCode.MFA_INVALID_RECOVERY_CODE);
        }
    }
}
