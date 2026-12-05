package com.aislp.ai.interfaces.controller;

import com.aislp.core.api.PageResult;
import com.aislp.core.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * 内部审计查询（API 10.4）：读 ai_request_log，按 Gateway 的字段映射返回。
 */
@RestController
@RequestMapping("/internal/v1")
@RequiredArgsConstructor
public class InternalAiController {

    private final JdbcTemplate jdbcTemplate;

    @GetMapping("/audit-logs")
    public Result<PageResult<Map<String, Object>>> auditLogs(
            @RequestParam(required = false) String operationType,
            @RequestParam(required = false) Long operatorId,
            @RequestParam OffsetDateTime startTime,
            @RequestParam OffsetDateTime endTime,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        int safeSize = Math.min(size, 100);
        int offset = Math.max(0, (page - 1) * safeSize);
        List<Map<String, Object>> records = jdbcTemplate.queryForList("""
                SELECT request_id AS resourceId, user_id AS operatorId, call_type AS operationType,
                       status AS result, trace_id AS traceId, created_at AS createdAt
                  FROM ai_request_log
                 WHERE created_at BETWEEN ? AND ?
                 ORDER BY id DESC
                 LIMIT ?, ?
                """, startTime.toLocalDateTime(), endTime.toLocalDateTime(), offset, safeSize);
        Long total = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM ai_request_log WHERE created_at BETWEEN ? AND ?
                """, Long.class, startTime.toLocalDateTime(), endTime.toLocalDateTime());
        return Result.ok(PageResult.of(records, page, safeSize, total == null ? 0 : total));
    }
}
