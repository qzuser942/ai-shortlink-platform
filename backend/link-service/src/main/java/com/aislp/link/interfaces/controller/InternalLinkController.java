package com.aislp.link.interfaces.controller;

import com.aislp.core.api.PageResult;
import com.aislp.core.api.Result;
import com.aislp.link.application.service.LinkAppService;
import com.aislp.link.interfaces.dto.LinkDtos.CreateLinkRequest;
import com.aislp.link.interfaces.dto.LinkDtos.LinkDetail;
import com.aislp.link.interfaces.dto.LinkDtos.ResolveResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * 内部接口（API 10.2）：服务令牌由 ServiceIdentityFilter 校验，用户身份来自 X-User-Id。
 */
@RestController
@RequestMapping("/internal/v1")
@RequiredArgsConstructor
public class InternalLinkController {

    private final LinkAppService linkAppService;
    private final com.aislp.link.application.service.LinkAuditService linkAuditService;

    @GetMapping("/links/resolve/{shortCode}")
    public Result<ResolveResponse> resolve(@PathVariable String shortCode) {
        return Result.ok(linkAppService.resolve(shortCode));
    }

    @PostMapping("/links")
    public ResponseEntity<Result<LinkDetail>> create(
            @RequestHeader(value = "X-User-Id", required = false) Long userId,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateLinkRequest request) {
        if (userId == null) {
            throw new com.aislp.core.api.BizException(com.aislp.core.api.ErrorCode.INVALID_PARAMETER,
                    "缺少 X-User-Id");
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Result.ok(linkAppService.create(userId, request, idempotencyKey)));
    }

    @GetMapping("/links/{linkId}/summary")
    public Result<LinkDetail> summary(@RequestHeader("X-User-Id") Long userId,
                                      @PathVariable Long linkId) {
        return Result.ok(linkAppService.detail(userId, linkId));
    }

    /**
     * 审计查询（供 Gateway 聚合）。V1.0 尚未写入 sl_link_audit_log，返回空页而非报错。
     */
    @GetMapping("/audit-logs")
    public Result<PageResult<Map<String, Object>>> auditLogs(
            @RequestParam(required = false) String operationType,
            @RequestParam(required = false) Long operatorId,
            @RequestParam OffsetDateTime startTime,
            @RequestParam OffsetDateTime endTime,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.ok(linkAuditService.query(operationType, operatorId,
                startTime.toLocalDateTime(), endTime.toLocalDateTime(), page, size));
    }
}
