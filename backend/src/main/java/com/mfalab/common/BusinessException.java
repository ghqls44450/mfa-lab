package com.mfalab.common;

public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;
    private final Long retryAfterSeconds;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, null);
    }

    // 몇 초 뒤에 다시 시도할 수 있는지 함께 알려줄 때 쓴다
    public BusinessException(ErrorCode errorCode, Long retryAfterSeconds) {
        super(errorCode.name());
        this.errorCode = errorCode;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public ErrorCode errorCode() {
        return errorCode;
    }

    public Long retryAfterSeconds() {
        return retryAfterSeconds;
    }
}
