package com.aislp.analytics.interfaces.controller;

import com.aislp.analytics.application.AnalyticsQueryService;
import com.aislp.analytics.interfaces.dto.AnalyticsDtos.LinkStats;
import com.aislp.analytics.interfaces.dto.AnalyticsDtos.Overview;
import com.aislp.core.api.Result;
import com.aislp.core.context.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

/**
 * 内部统计接口（API 10.3）：用户身份来自 X-User-Id，与 X-Service-Token 同时使用。
 */
@RestController
@RequestMapping("/internal/v1/analytics")
@RequiredArgsConstructor
public class InternalAnalyticsController {

    private final AnalyticsQueryService queryService;

    @GetMapping("/overview")
    public Result<Overview> overview(
            @RequestHeader(UserContext.HEADER_USER_ID) Long ownerUserId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.ok(queryService.overview(ownerUserId, startDate, endDate));
    }

    @GetMapping("/links/{linkId}/summary")
    public Result<LinkStats> summary(
            @RequestHeader(UserContext.HEADER_USER_ID) Long ownerUserId,
            @PathVariable Long linkId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.ok(queryService.linkStats(linkId, startDate, endDate));
    }

    @GetMapping("/links")
    public Result<List<LinkStats>> batch(
            @RequestHeader(UserContext.HEADER_USER_ID) Long ownerUserId,
            @RequestParam String linkIds,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        List<Long> ids = Arrays.stream(linkIds.split(",")).map(String::trim)
                .filter(s -> !s.isEmpty()).map(Long::valueOf).toList();
        return Result.ok(queryService.batch(ownerUserId, ids, startDate, endDate));
    }
}
