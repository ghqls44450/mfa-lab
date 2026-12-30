package com.mfalab.mfa;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "mfalab.mfa")
public record MfaProperties(String issuer, Duration enrollTtl, int maxAttempts, Duration attemptWindow) {
}
