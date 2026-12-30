package com.mfalab.mfa;

import com.mfalab.common.BusinessException;
import com.mfalab.common.ErrorCode;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

// 로그인 코드 시도 횟수를 사용자마다 Redis에 센다
@Component
public class MfaAttemptLimiter {

    // Redis에 만료 시간 없이 남아 있는 기록의 TTL
    private static final long NO_EXPIRY = -1;

    private final StringRedisTemplate redis;
    private final MfaProperties properties;

    public MfaAttemptLimiter(StringRedisTemplate redis, MfaProperties properties) {
        this.redis = redis;
        this.properties = properties;
    }

    // 코드를 검사하기 전에 부른다. 허용 횟수를 넘었으면 예외를 던진다
    public void recordAttempt(Long userId) {
        String key = key(userId);
        long count = redis.opsForValue().increment(key);
        long ttl = redis.getExpire(key);
        if (ttl == NO_EXPIRY) {
            redis.expire(key, properties.attemptWindow());
            ttl = properties.attemptWindow().toSeconds();
        }
        if (count > properties.maxAttempts()) {
            throw new BusinessException(ErrorCode.MFA_TOO_MANY_ATTEMPTS, Math.max(ttl, 1));
        }
    }

    // 로그인에 성공하면 부른다
    public void reset(Long userId) {
        String key = key(userId);
        redis.delete(key);
    }

    static String key(Long userId) {
        return "mfa:fail:" + userId;
    }
}
