package com.mfalab.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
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

    public record LoginResponse(String status, String accessToken) {

        static LoginResponse authenticated(String accessToken) {
            return new LoginResponse("AUTHENTICATED", accessToken);
        }
    }

    public record TokenResponse(String accessToken) {
    }

    public record MeResponse(Long id, String email, boolean mfaEnabled) {
    }
}
