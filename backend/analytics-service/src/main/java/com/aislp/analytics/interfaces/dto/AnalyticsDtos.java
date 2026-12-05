package com.aislp.analytics.interfaces.dto;

import java.util.List;

public final class AnalyticsDtos {

    private AnalyticsDtos() {
    }

    public record Overview(long pv, long uv, long linkCount) {
    }

    public record TrendPoint(String statDate, long pv, long uv) {
    }

    public record DimensionItem(String dimension, long pv, long uv) {
    }

    public record LinkStats(Long linkId, String startDate, String endDate, long pv, long uv,
                            List<TrendPoint> trend) {
    }

    public record VisitItem(String eventId, String eventTime, String sourceType,
                            String deviceType, String browser, String os) {
    }
}
