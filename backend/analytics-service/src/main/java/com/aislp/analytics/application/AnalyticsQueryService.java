package com.aislp.analytics.application;

import com.aislp.analytics.infrastructure.persistence.mapper.AnalyticsMapper;
import com.aislp.analytics.interfaces.dto.AnalyticsDtos.DimensionItem;
import com.aislp.analytics.interfaces.dto.AnalyticsDtos.LinkStats;
import com.aislp.analytics.interfaces.dto.AnalyticsDtos.Overview;
import com.aislp.analytics.interfaces.dto.AnalyticsDtos.TrendPoint;
import com.aislp.analytics.interfaces.dto.AnalyticsDtos.VisitItem;
import com.aislp.core.api.BizException;
import com.aislp.core.api.ErrorCode;
import com.aislp.core.api.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 统计查询（API 8.1–8.5）：只读聚合表，不做实时全表扫描。
 */
@Service
@RequiredArgsConstructor
public class AnalyticsQueryService {

    private final AnalyticsMapper analyticsMapper;

    @Value("${app.analytics.max-batch-link-ids:100}")
    private int maxBatchLinkIds;

    @Value("${app.analytics.top-links-limit:10}")
    private int topLinksLimit;

    public Overview overview(Long ownerUserId, LocalDate start, LocalDate end) {
        validateRange(start, end);
        Map<String, Object> pvRow = analyticsMapper.selectOwnerPv(ownerUserId, start, end);
        long pv = toLong(pvRow.get("pv"));
        long linkCount = toLong(pvRow.get("linkCount"));
        long uv = analyticsMapper.selectOwnerUv(ownerUserId, start, end);
        return new Overview(pv, uv, linkCount);
    }

    public List<TrendPoint> trend(Long ownerUserId, LocalDate start, LocalDate end) {
        validateRange(start, end);
        Map<String, Long> uvByDate = new HashMap<>();
        for (Map<String, Object> row : analyticsMapper.selectTrendUv(ownerUserId, start, end)) {
            uvByDate.put(String.valueOf(row.get("statDate")), toLong(row.get("uv")));
        }
        List<TrendPoint> points = new ArrayList<>();
        for (Map<String, Object> row : analyticsMapper.selectTrendPv(ownerUserId, start, end)) {
            String date = String.valueOf(row.get("statDate"));
            points.add(new TrendPoint(date, toLong(row.get("pv")), uvByDate.getOrDefault(date, 0L)));
        }
        return points;
    }

    public List<DimensionItem> source(Long ownerUserId, LocalDate start, LocalDate end) {
        validateRange(start, end);
        return toDimensions(analyticsMapper.selectSource(ownerUserId, start, end));
    }

    public List<DimensionItem> device(Long ownerUserId, LocalDate start, LocalDate end) {
        validateRange(start, end);
        return toDimensions(analyticsMapper.selectDevice(ownerUserId, start, end));
    }

    public LinkStats linkStats(Long linkId, LocalDate start, LocalDate end) {
        validateRange(start, end);
        long pv = analyticsMapper.selectLinkPv(linkId, start, end).longValue();
        long uv = analyticsMapper.selectLinkUv(linkId, start, end);
        List<TrendPoint> trend = analyticsMapper.selectLinkTrend(linkId, start, end).stream()
                .map(row -> new TrendPoint(String.valueOf(row.get("statDate")),
                        toLong(row.get("pv")), toLong(row.get("uv"))))
                .toList();
        return new LinkStats(linkId, start.toString(), end.toString(), pv, uv, trend);
    }

    public List<LinkStats> batch(Long ownerUserId, List<Long> linkIds, LocalDate start, LocalDate end) {
        if (linkIds == null || linkIds.isEmpty()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "linkIds 不能为空");
        }
        if (linkIds.size() > maxBatchLinkIds) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "linkIds 最多 " + maxBatchLinkIds + " 个");
        }
        return linkIds.stream().limit(topLinksLimit * 10L).map(id -> linkStats(id, start, end)).toList();
    }

    public PageResult<VisitItem> visits(Long linkId, LocalDate start, LocalDate end,
                                        int page, int size) {
        validateRange(start, end);
        int safeSize = Math.min(size, 100);
        int offset = Math.max(0, (page - 1) * safeSize);
        List<Map<String, Object>> rows = analyticsMapper.selectVisits(linkId,
                LocalDateTime.of(start, LocalTime.MIN), LocalDateTime.of(end, LocalTime.MAX),
                offset, safeSize);
        List<VisitItem> items = rows.stream().map(row -> new VisitItem(
                String.valueOf(row.get("event_id")),
                String.valueOf(row.get("event_time")),
                String.valueOf(row.get("source_type")),
                String.valueOf(row.get("device_type")),
                row.get("browser") == null ? null : String.valueOf(row.get("browser")),
                row.get("os") == null ? null : String.valueOf(row.get("os")))).toList();
        return PageResult.of(items, page, safeSize, items.size());
    }

    private void validateRange(LocalDate start, LocalDate end) {
        if (start == null || end == null) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "startDate/endDate 必填");
        }
        if (start.isAfter(end)) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "startDate 不能晚于 endDate");
        }
        if (java.time.temporal.ChronoUnit.DAYS.between(start, end) > 366) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "查询区间不能超过 366 天");
        }
    }

    private List<DimensionItem> toDimensions(List<Map<String, Object>> rows) {
        return rows.stream().map(row -> new DimensionItem(
                String.valueOf(row.get("dimension")),
                toLong(row.get("pv")),
                toLong(row.get("uv")))).toList();
    }

    private long toLong(Object value) {
        if (value == null) {
            return 0L;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal.longValue();
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.parseLong(String.valueOf(value));
    }
}
