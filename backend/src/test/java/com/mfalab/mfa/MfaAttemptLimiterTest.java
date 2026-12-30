package com.mfalab.mfa;

import com.mfalab.IntegrationTest;
import com.mfalab.common.BusinessException;
import com.mfalab.common.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

@IntegrationTest
class MfaAttemptLimiterTest {

    @Autowired
    MfaAttemptLimiter limiter;

    @Autowired
    StringRedisTemplate redis;

    private final Long userId = randomUserId();

    @Test
    void sixthAttemptIsRejectedWithRemainingTime() {
        attempt(5);

        BusinessException e = catchThrowableOfType(BusinessException.class, () -> limiter.recordAttempt(userId));

        assertThat(e).isNotNull();
        assertThat(e.errorCode()).isEqualTo(ErrorCode.MFA_TOO_MANY_ATTEMPTS);
        assertThat(e.retryAfterSeconds()).isBetween(1L, 300L);
    }

    @Test
    void recordExpiresWithinFiveMinutes() {
        attempt(1);

        assertThat(redis.getExpire(MfaAttemptLimiter.key(userId))).isBetween(290L, 300L);
    }

    // 다시 시도할 때마다 5분이 새로 시작되면 안 된다
    @Test
    void laterAttemptsDoNotExtendTime() {
        attempt(1);
        redis.expire(MfaAttemptLimiter.key(userId), Duration.ofSeconds(100));

        attempt(1);

        assertThat(redis.getExpire(MfaAttemptLimiter.key(userId))).isLessThanOrEqualTo(100L);
    }

    // INCR 직후 서버가 꺼져 만료 시간이 빠진 기록도 평생 막히지 않고 저절로 고쳐진다
    @Test
    void missingExpiryIsRepaired() {
        redis.opsForValue().set(MfaAttemptLimiter.key(userId), "5");

        BusinessException e = catchThrowableOfType(BusinessException.class, () -> limiter.recordAttempt(userId));

        assertThat(e).isNotNull();
        assertThat(redis.getExpire(MfaAttemptLimiter.key(userId))).isBetween(290L, 300L);
    }

    @Test
    void canTryAgainAfterRecordExpires() throws Exception {
        attempt(5);
        redis.expire(MfaAttemptLimiter.key(userId), Duration.ofMillis(100));
        Thread.sleep(300);

        assertThatCode(() -> limiter.recordAttempt(userId)).doesNotThrowAnyException();
    }

    @Test
    void resetClearsCount() {
        attempt(5);
        limiter.reset(userId);

        assertThatCode(() -> attempt(5)).doesNotThrowAnyException();
    }

    @Test
    void usersAreCountedSeparately() {
        attempt(5);

        assertThatCode(() -> limiter.recordAttempt(randomUserId())).doesNotThrowAnyException();
    }

    private void attempt(int times) {
        for (int i = 0; i < times; i++) {
            limiter.recordAttempt(userId);
        }
    }

    private static Long randomUserId() {
        return ThreadLocalRandom.current().nextLong(1_000_000_000L, Long.MAX_VALUE);
    }
}
