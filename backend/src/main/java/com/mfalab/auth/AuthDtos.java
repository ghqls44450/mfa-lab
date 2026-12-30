package com.mfalab.auth;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record SignupRequest(
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(min = 8, max = 64)
            @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$") String password
    ) {
    }

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {
    }

    public record MfaVerifyRequest(@NotBlank String mfaToken, @NotNull @Pattern(regexp = "[0-9]{6}") String code) {
    }

    public record MfaRecoveryRequest(@NotBlank String mfaToken, @NotBlank @Size(max = 64) String recoveryCode) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record LoginResponse(String status, String accessToken, String mfaToken) {

        static LoginResponse authenticated(String accessToken) {
            return new LoginResponse("AUTHENTICATED", accessToken, null);
        }

        static LoginResponse mfaRequired(String mfaToken) {
            return new LoginResponse("MFA_REQUIRED", null, mfaToken);
        }
    }

    public record TokenResponse(String accessToken) {
    }

    public record MeResponse(Long id, String email, boolean mfaEnabled) {
    }
}
