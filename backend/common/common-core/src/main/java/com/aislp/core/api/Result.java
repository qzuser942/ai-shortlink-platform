package com.aislp.core.api;

import com.aislp.core.trace.TraceContext;

import java.time.OffsetDateTime;

/**
 * 统一响应体（API Design 3.2）：
 * success / code / message / data / traceId / timestamp，错误响应 data 固定为 null。
 */
public record Result<T>(boolean success,
                        String code,
                        String message,
                        T data,
                        String traceId,
                        OffsetDateTime timestamp) {

    public static <T> Result<T> ok(T data) {
        return new Result<>(true, ErrorCode.SUCCESS.code(), "操作成功", data,
                TraceContext.current(), OffsetDateTime.now());
    }

    public static Result<Void> ok() {
        return ok(null);
    }

    public static <T> Result<T> fail(ErrorCode errorCode, String message) {
        return new Result<>(false, errorCode.code(), message, null,
                TraceContext.current(), OffsetDateTime.now());
    }

    public static <T> Result<T> fail(String code, String message) {
        return new Result<>(false, code, message, null, TraceContext.current(), OffsetDateTime.now());
    }
}
