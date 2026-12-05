package com.aislp.core.api;

/**
 * 业务异常：由 GlobalExceptionHandler 统一转换为 Result + HTTP 状态码。
 */
public class BizException extends RuntimeException {

    private final ErrorCode errorCode;

    public BizException(ErrorCode errorCode) {
        super(errorCode.name());
        this.errorCode = errorCode;
    }

    public BizException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorCode errorCode() {
        return errorCode;
    }

    public static BizException of(ErrorCode code, String message) {
        return new BizException(code, message);
    }
}
