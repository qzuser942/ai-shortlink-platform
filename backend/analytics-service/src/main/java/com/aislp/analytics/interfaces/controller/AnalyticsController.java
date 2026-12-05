package com.aislp.analytics.interfaces.controller;

import com.aislp.analytics.application.AnalyticsQueryService;
import com.aislp.analytics.interfaces.dto.AnalyticsDtos.DimensionItem;
import com.aislp.analytics.interfaces.dto.AnalyticsDtos.LinkStats;
import com.aislp.analytics.interfaces.dto.AnalyticsDtos.Overview;
import com.aislp.analytics.interfaces.dto.AnalyticsDtos.TrendPoint;
import com.aislp.analytics.interfaces.dto.AnalyticsDtos.VisitItem;
import com.aislp.core.api.PageResult;
import com.aislp.core.api.Result;
import com.aislp.core.context.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsQueryService queryService;

    @GetMapping("/overview")
    public Result<Overview> overview(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.ok(queryService.overview(UserContext.requireUserId(), startDate, endDate));
    }

    @GetMapping("/trend")
    public Result<List<TrendPoint>> trend(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.ok(queryService.trend(UserContext.requireUserId(), startDate, endDate));
    }

    @GetMapping("/source")
    public Result<List<DimensionItem>> source(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.ok(queryService.source(UserContext.requireUserId(), startDate, endDate));
    }

    @GetMapping("/device")
    public Result<List<DimensionItem>> device(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.ok(queryService.device(UserContext.requireUserId(), startDate, endDate));
    }

    @GetMapping("/links/{linkId}")
    public Result<LinkStats> linkStats(@PathVariable Long linkId,
                                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.ok(queryService.linkStats(linkId, startDate, endDate));
    }

    @GetMapping("/links")
    public Result<List<LinkStats>> batch(
            @RequestParam String linkIds,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        List<Long> ids = Arrays.stream(linkIds.split(",")).map(String::trim)
                .filter(s -> !s.isEmpty()).map(Long::valueOf).toList();
        return Result.ok(queryService.batch(UserContext.requireUserId(), ids, startDate, endDate));
    }

    @GetMapping("/links/{linkId}/visits")
    public Result<PageResult<VisitItem>> visits(
            @PathVariable Long linkId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return Result.ok(queryService.visits(linkId, startDate, endDate, page, size));
    }
}
