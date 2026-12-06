package com.aislp.user.application.service;

import com.aislp.core.api.PageResult;
import com.aislp.user.infrastructure.persistence.entity.SysAuditLog;
import com.aislp.user.infrastructure.persistence.mapper.SysAuditLogMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 认证域审计落库与查询（DB 4.8 / API 10.1）。
 * 审计写入失败不影响主流程（catch 后仅告警）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final SysAuditLogMapper auditLogMapper;

    public void record(Long userId, String operationType, boolean success, Map<String, Object> detail) {
        try {
            SysAuditLog entity = new SysAuditLog();
            entity.setUserId(userId);
            entity.setOperationType(operationType);
            entity.setResult(success ? "SUCCESS" : "FAILURE");
            entity.setUserAgent(currentUserAgent());
            entity.setDetail(detail == null ? null : toJson(detail));
            auditLogMapper.insert(entity);
        } catch (Exception ex) {
            log.warn("审计写入失败 operationType={} userId={}", operationType, userId, ex);
        }
    }

    public PageResult<Map<String, Object>> query(String operationType, Long operatorId,
                                                 LocalDateTime startTime, LocalDateTime endTime,
                                                 int page, int size) {
        int safeSize = Math.min(size, 100);
        LambdaQueryWrapper<SysAuditLog> wrapper = new LambdaQueryWrapper<SysAuditLog>()
                .eq(StringUtils.hasText(operationType), SysAuditLog::getOperationType, operationType)
                .eq(operatorId != null, SysAuditLog::getUserId, operatorId)
                .ge(startTime != null, SysAuditLog::getCreatedAt, startTime)
                .le(endTime != null, SysAuditLog::getCreatedAt, endTime)
                .orderByDesc(SysAuditLog::getId);
        Page<SysAuditLog> result = auditLogMapper.selectPage(new Page<>(page, safeSize), wrapper);
        // 注意：不能用 Map.of，任一字段为 null 会抛 NPE（审计表里 operatorId/result 可能为空）
        List<Map<String, Object>> records = result.getRecords().stream()
                .map(row -> {
                    Map<String, Object> item = new java.util.LinkedHashMap<>();
                    item.put("service", "USER");
                    item.put("operatorId", row.getUserId());
                    item.put("operationType", row.getOperationType() == null ? "" : row.getOperationType());
                    item.put("result", row.getResult() == null ? "" : row.getResult());
                    item.put("traceId", "");
                    item.put("createdAt", row.getCreatedAt());
                    return item;
                })
                .toList();
        return PageResult.of(records, page, safeSize, result.getTotal());
    }

    private String currentUserAgent() {
        try {
            ServletRequestAttributes attributes =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes == null) {
                return null;
            }
            String ua = attributes.getRequest().getHeader("User-Agent");
            return ua == null ? null : ua.substring(0, Math.min(ua.length(), 512));
        } catch (Exception ex) {
            return null;
        }
    }

    private String toJson(Map<String, Object> detail) {
        StringBuilder builder = new StringBuilder("{");
        detail.forEach((key, value) -> {
            if (builder.length() > 1) {
                builder.append(',');
            }
            builder.append('"').append(key).append("\":\"")
                    .append(String.valueOf(value).replace("\"", "'")).append('"');
        });
        return builder.append('}').toString();
    }
}
