package com.mfalab.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

@Component
public class JwtProvider {

    static final String TYPE_CLAIM = "type";
    static final String ACCESS_TYPE = "ACCESS";
    static final String MFA_PENDING_TYPE = "MFA_PENDING";

    private final SecretKey key;
    private final Duration accessTokenTtl;
    private final Duration mfaTokenTtl;
    private final Clock clock;
    private final JwtParser parser;

    public JwtProvider(AuthProperties properties, Clock clock) {
        if (properties.jwtSecret() == null || properties.jwtSecret().isBlank()) {
            throw new IllegalStateException("JWT_SECRET is not set");
        }
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(properties.jwtSecret()));
        this.accessTokenTtl = properties.accessTokenTtl();
        this.mfaTokenTtl = properties.mfaTokenTtl();
        this.clock = clock;
        this.parser = Jwts.parser()
                .verifyWith(key)
                .clock(() -> Date.from(clock.instant()))
                .build();
    }

    public String issueAccessToken(Long userId) {
        return issue(userId, ACCESS_TYPE, accessTokenTtl);
    }

    // 비밀번호까지만 통과했다는 임시 번호표. 코드 확인에만 쓸 수 있다
    public String issueMfaToken(Long userId) {
        return issue(userId, MFA_PENDING_TYPE, mfaTokenTtl);
    }

    private String issue(Long userId, String type, Duration ttl) {
        Instant now = clock.instant();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(userId.toString())
                .claim(TYPE_CLAIM, type)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(key)
                .compact();
    }

    public Optional<Long> parseAccessToken(String token) {
        return parse(token, ACCESS_TYPE);
    }

    public Optional<Long> parseMfaToken(String token) {
        return parse(token, MFA_PENDING_TYPE);
    }

    private Optional<Long> parse(String token, String type) {
        try {
            Claims claims = parser.parseSignedClaims(token).getPayload();
            if (!type.equals(claims.get(TYPE_CLAIM, String.class))) {
                return Optional.empty();
            }
            return Optional.of(Long.valueOf(claims.getSubject()));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public Duration accessTokenTtl() {
        return accessTokenTtl;
    }
}
