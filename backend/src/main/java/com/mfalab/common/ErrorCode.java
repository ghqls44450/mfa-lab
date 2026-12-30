package com.mfalab.common;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "요청 값이 올바르지 않습니다"),
    AUTH_REQUIRED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다"),
    AUTH_INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다"),
    AUTH_EMAIL_TAKEN(HttpStatus.CONFLICT, "이미 가입된 이메일입니다"),
    REFRESH_INVALID(HttpStatus.UNAUTHORIZED, "다시 로그인해 주세요"),
    MFA_TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "인증 시간이 지났습니다. 다시 로그인해 주세요"),
    MFA_INVALID_CODE(HttpStatus.UNAUTHORIZED, "코드가 올바르지 않습니다"),
    MFA_INVALID_RECOVERY_CODE(HttpStatus.UNAUTHORIZED, "복구 코드가 올바르지 않거나 이미 사용했습니다"),
    MFA_TOO_MANY_ATTEMPTS(HttpStatus.TOO_MANY_REQUESTS, "코드를 여러 번 시도했습니다. 잠시 후 다시 시도해 주세요"),
    MFA_ALREADY_ENABLED(HttpStatus.CONFLICT, "이미 2단계 인증을 사용 중입니다"),
    MFA_ENROLL_EXPIRED(HttpStatus.GONE, "등록 시간이 지났습니다. 처음부터 다시 진행해 주세요");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus status() {
        return status;
    }

    public String message() {
        return message;
    }
}
