package com.aislp.link.application.service;

import com.aislp.core.api.PageResult;
import com.aislp.core.trace.TraceContext;
import com.aislp.link.infrastructure.persistence.entity.SlLinkAuditLog;
import com.aislp.link.infrastructure.persistence.mapper.SlLinkAuditLogMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 短链接操作审计（DB 6.3 / API 10.2）：写入失败不影响业务主流程。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LinkAuditService {

    private final SlLinkAuditLogMapper auditLogMapper;

    public void record(Long operatorId, Long linkId, String operationType, String afterData) {
        try {
            SlLinkAuditLog entity = new SlLinkAuditLog();
            entity.setOperatorId(operatorId == null ? 0L : operatorId);
            entity.setLinkId(linkId);
            entity.setOperationType(operationType);
            entity.setAfterData(afterData);
            entity.setResult("SUCCESS");
            entity.setTraceId(TraceContext.current());
            auditLogMapper.insert(entity);
        } catch (Exception ex) {
            log.warn("短链审计写入失败 op={} linkId={}", operationType, linkId, ex);
        }
    }

    public PageResult<Map<String, Object>> query(String operationType, Long operatorId,
                                                 LocalDateTime startTime, LocalDateTime endTime,
                                                 int page, int size) {
        int safeSize = Math.min(size, 100);
        LambdaQueryWrapper<SlLinkAuditLog> wrapper = new LambdaQueryWrapper<SlLinkAuditLog>()
                .eq(StringUtils.hasText(operationType), SlLinkAuditLog::getOperationType, operationType)
                .eq(operatorId != null, SlLinkAuditLog::getOperatorId, operatorId)
                .ge(startTime != null, SlLinkAuditLog::getCreatedAt, startTime)
                .le(endTime != null, SlLinkAuditLog::getCreatedAt, endTime)
                .orderByDesc(SlLinkAuditLog::getId);
        Page<SlLinkAuditLog> result = auditLogMapper.selectPage(new Page<>(page, safeSize), wrapper);
        // Map.of 遇到 null 值会抛 NPE，这里用 LinkedHashMap 并补空串
        List<Map<String, Object>> records = result.getRecords().stream()
                .map(row -> {
                    Map<String, Object> item = new java.util.LinkedHashMap<>();
                    item.put("service", "LINK");
                    item.put("operatorId", row.getOperatorId());
                    item.put("operationType", row.getOperationType() == null ? "" : row.getOperationType());
                    item.put("resourceType", "LINK");
                    item.put("resourceId", row.getLinkId() == null ? "" : String.valueOf(row.getLinkId()));
                    item.put("result", row.getResult() == null ? "" : row.getResult());
                    item.put("traceId", row.getTraceId() == null ? "" : row.getTraceId());
                    item.put("createdAt", row.getCreatedAt());
                    return item;
                })
                .toList();
        return PageResult.of(records, page, safeSize, result.getTotal());
    }
}
