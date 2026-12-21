package com.mfalab.mfa;

import com.mfalab.otp.SecretGenerator;
import com.mfalab.otp.Totp;
import com.mfalab.otp.TotpConfig;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
@EnableConfigurationProperties(MfaProperties.class)
public class MfaConfig {

    @Bean
    Totp totp(Clock clock) {
        return new Totp(TotpConfig.DEFAULT, clock);
    }

    @Bean
    SecretGenerator secretGenerator() {
        return new SecretGenerator();
    }
}
