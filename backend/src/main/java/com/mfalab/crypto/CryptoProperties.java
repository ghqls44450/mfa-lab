package com.mfalab.crypto;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

@ConfigurationProperties(prefix = "mfalab.crypto")
public record CryptoProperties(int currentKeyVersion, Map<Integer, String> keys) {

    // record 기본 toString은 키 값을 그대로 출력한다
    @Override
    public String toString() {
        return "CryptoProperties[currentKeyVersion=" + currentKeyVersion + "]";
    }
}
