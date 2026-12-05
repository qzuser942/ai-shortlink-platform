package com.aislp.user.interfaces.controller;

import com.aislp.core.api.BizException;
import com.aislp.core.api.Result;
import com.aislp.security.JwtTokenService;
import com.aislp.user.application.service.UserAccountService;
import com.aislp.user.interfaces.dto.AuthDtos.TokenValidateRequest;
import com.aislp.user.interfaces.dto.AuthDtos.TokenValidateResponse;
import com.aislp.user.interfaces.dto.UserDtos.UserStatusResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 内部接口（API 10.1）：/internal/** 由 ServiceIdentityFilter 校验服务令牌。
 */
@RestController
@RequestMapping("/internal/v1")
@RequiredArgsConstructor
public class InternalUserController {

    private final UserAccountService userAccountService;
    private final JwtTokenService jwtTokenService;
    private final com.aislp.user.application.service.AuditLogService auditLogService;

    @GetMapping("/users/{userId}/status")
    public Result<UserStatusResponse> status(@PathVariable Long userId) {
        return Result.ok(userAccountService.status(userId));
    }

    @GetMapping("/users/{userId}/permissions")
    public Result<List<String>> permissions(@PathVariable Long userId) {
        return Result.ok(userAccountService.permissions(userId));
    }

    @GetMapping("/audit-logs")
    public com.aislp.core.api.Result<com.aislp.core.api.PageResult<java.util.Map<String, Object>>> auditLogs(
            @org.springframework.web.bind.annotation.RequestParam(required = false) String operationType,
            @org.springframework.web.bind.annotation.RequestParam(required = false) Long operatorId,
            @org.springframework.web.bind.annotation.RequestParam java.time.OffsetDateTime startTime,
            @org.springframework.web.bind.annotation.RequestParam java.time.OffsetDateTime endTime,
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "1") int page,
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "20") int size) {
        return Result.ok(auditLogService.query(operationType, operatorId,
                startTime == null ? null : startTime.toLocalDateTime(),
                endTime == null ? null : endTime.toLocalDateTime(), page, size));
    }

    @PostMapping("/auth/token/validate")
    public Result<TokenValidateResponse> validate(@Valid @RequestBody TokenValidateRequest request) {
        try {
            JwtTokenService.JwtPrincipal principal = jwtTokenService.parse(request.token());
            return Result.ok(new TokenValidateResponse(true, principal.userId(),
                    List.copyOf(principal.roles())));
        } catch (BizException ex) {
            return Result.ok(new TokenValidateResponse(false, null, List.of()));
        }
    }
}
