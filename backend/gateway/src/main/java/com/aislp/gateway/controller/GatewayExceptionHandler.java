package com.aislp.gateway.controller;

import com.aislp.core.api.BizException;
import com.aislp.core.api.ErrorCode;
import com.aislp.core.api.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ServerWebInputException;

/**
 * 网关本地接口（审计聚合、限流等）的统一异常映射。
 *
 * <p>没有它时，业务异常会被 WebFlux 兜成 500「Internal Server Error」，
 * 调用方无法区分「没有管理员权限(403)」与「服务真的坏了(500)」。</p>
 */
@RestControllerAdvice
public class GatewayExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GatewayExceptionHandler.class);

    @ExceptionHandler(BizException.class)
    public ResponseEntity<Result<Void>> handleBiz(BizException ex) {
        HttpStatus status = switch (ex.errorCode()) {
            case UNAUTHORIZED, TOKEN_EXPIRED, TOKEN_INVALID -> HttpStatus.UNAUTHORIZED;
            case FORBIDDEN -> HttpStatus.FORBIDDEN;
            case RATE_LIMITED -> HttpStatus.TOO_MANY_REQUESTS;
            case RESOURCE_NOT_FOUND, USER_NOT_FOUND, LINK_NOT_FOUND, TAG_NOT_FOUND, RISK_NOT_FOUND ->
                    HttpStatus.NOT_FOUND;
            case RESOURCE_CONFLICT, USERNAME_TAKEN, EMAIL_TAKEN, SHORT_CODE_TAKEN -> HttpStatus.CONFLICT;
            case DEPENDENCY_UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
            case INTERNAL_ERROR -> HttpStatus.INTERNAL_SERVER_ERROR;
            default -> HttpStatus.BAD_REQUEST;
        };
        return ResponseEntity.status(status).body(Result.fail(ex.errorCode(), ex.getMessage()));
    }

    @ExceptionHandler(ServerWebInputException.class)
    public ResponseEntity<Result<Void>> handleBadRequest(ServerWebInputException ex) {
        return ResponseEntity.badRequest()
                .body(Result.fail(ErrorCode.INVALID_PARAMETER, "请求参数不合法"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleOther(Exception ex) {
        log.error("网关本地接口异常", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Result.fail(ErrorCode.INTERNAL_ERROR, "服务内部错误"));
    }
}
