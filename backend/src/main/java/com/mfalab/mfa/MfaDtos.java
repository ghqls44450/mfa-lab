package com.mfalab.mfa;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.Instant;
import java.util.List;

public final class MfaDtos {

    private MfaDtos() {
    }

    public record EnrollStartResponse(String qrImage, String manualKey, Instant expiresAt) {
    }

    public record EnrollConfirmResponse(List<String> recoveryCodes) {
    }

    public record EnrollConfirmRequest(@NotNull @Pattern(regexp = "[0-9]{6}") String code) {
    }
}
