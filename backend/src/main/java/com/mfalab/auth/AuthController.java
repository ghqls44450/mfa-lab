package com.mfalab.auth;

import com.mfalab.auth.AuthDtos.LoginRequest;
import com.mfalab.auth.AuthDtos.LoginResponse;
import com.mfalab.auth.AuthDtos.MfaRecoveryRequest;
import com.mfalab.auth.AuthDtos.MfaVerifyRequest;
import com.mfalab.auth.AuthDtos.SignupRequest;
import com.mfalab.auth.AuthDtos.TokenResponse;
import com.mfalab.common.BusinessException;
import com.mfalab.common.ErrorCode;
import com.mfalab.common.ErrorResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final RefreshCookies refreshCookies;

    public AuthController(AuthService authService, RefreshCookies refreshCookies) {
        this.authService = authService;
        this.refreshCookies = refreshCookies;
    }

    @PostMapping("/signup")
    public ResponseEntity<Void> signup(@Valid @RequestBody SignupRequest request) {
        authService.signup(request.email(), request.password());
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthService.LoginResult result = authService.login(request.email(), request.password());
        if (result.mfaToken() != null) {
            return ResponseEntity.ok(LoginResponse.mfaRequired(result.mfaToken()));
        }
        return authenticated(result.session());
    }

    @PostMapping("/mfa/verify")
    public ResponseEntity<LoginResponse> verifyMfa(@Valid @RequestBody MfaVerifyRequest request) {
        return authenticated(authService.completeMfaLogin(request.mfaToken(), request.code()));
    }

    @PostMapping("/mfa/recovery")
    public ResponseEntity<LoginResponse> recoverMfa(@Valid @RequestBody MfaRecoveryRequest request) {
        return authenticated(authService.completeRecoveryLogin(request.mfaToken(), request.recoveryCode()));
    }

    private ResponseEntity<LoginResponse> authenticated(AuthService.Session session) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookies.create(session.refreshToken()).toString())
                .body(LoginResponse.authenticated(session.accessToken()));
    }

    @PostMapping("/refresh")
    public ResponseEntity<?> refresh(@CookieValue(name = RefreshCookies.NAME, required = false) String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new BusinessException(ErrorCode.REFRESH_INVALID);
        }
        try {
            AuthService.Session session = authService.refresh(refreshToken);
            return ResponseEntity.ok()
                    .header(HttpHeaders.SET_COOKIE, refreshCookies.create(session.refreshToken()).toString())
                    .body(new TokenResponse(session.accessToken()));
        } catch (BusinessException e) {
            return ResponseEntity.status(e.errorCode().status())
                    .header(HttpHeaders.SET_COOKIE, refreshCookies.clear().toString())
                    .body(ErrorResponse.of(e.errorCode()));
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@CookieValue(name = RefreshCookies.NAME, required = false) String refreshToken) {
        authService.logout(refreshToken);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshCookies.clear().toString())
                .build();
    }
}
