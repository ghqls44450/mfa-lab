package com.mfalab.auth;

import com.mfalab.common.BusinessException;
import com.mfalab.common.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
public class RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);

    private final RefreshTokenRepository repository;
    private final AuthProperties properties;
    private final Clock clock;

    public RefreshTokenService(RefreshTokenRepository repository, AuthProperties properties, Clock clock) {
        this.repository = repository;
        this.properties = properties;
        this.clock = clock;
    }

    public record Issued(String rawToken, Long userId) {
    }

    @Transactional
    public Issued issue(Long userId) {
        return issueInFamily(userId, UUID.randomUUID()).issued();
    }

    // 재사용 탐지 시 family 폐기는 예외가 나가도 커밋되어야 한다
    @Transactional(noRollbackFor = BusinessException.class)
    public Issued rotate(String rawToken) {
        Instant now = clock.instant();
        RefreshToken current = repository.findByTokenHash(TokenHasher.sha256(rawToken))
                .orElseThrow(() -> new BusinessException(ErrorCode.REFRESH_INVALID));

        if (current.getRevokedAt() != null) {
            revokeFamilyOnReuse(current, now);
        }
        if (current.isExpired(now)) {
            throw new BusinessException(ErrorCode.REFRESH_INVALID);
        }
        if (repository.revokeIfActive(current.getId(), now) == 0) {
            revokeFamilyOnReuse(current, now);
        }

        Created next = issueInFamily(current.getUserId(), current.getFamilyId());
        repository.linkReplacement(current.getId(), next.entity().getId());
        return next.issued();
    }

    @Transactional
    public void revokeFamilyOf(String rawToken) {
        repository.findByTokenHash(TokenHasher.sha256(rawToken))
                .ifPresent(token -> repository.revokeFamily(token.getFamilyId(), clock.instant()));
    }

    private void revokeFamilyOnReuse(RefreshToken token, Instant now) {
        int revoked = repository.revokeFamily(token.getFamilyId(), now);
        log.warn("Refresh token reuse detected. userId={}, familyId={}, revokedCount={}",
                token.getUserId(), token.getFamilyId(), revoked);
        throw new BusinessException(ErrorCode.REFRESH_INVALID);
    }

    private record Created(Issued issued, RefreshToken entity) {
    }

    private Created issueInFamily(Long userId, UUID familyId) {
        Instant now = clock.instant();
        String raw = TokenHasher.newToken();
        RefreshToken entity = repository.save(new RefreshToken(
                userId, TokenHasher.sha256(raw), familyId, now.plus(properties.refreshTokenTtl()), now));
        return new Created(new Issued(raw, userId), entity);
    }
}
