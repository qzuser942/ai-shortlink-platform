package com.aislp.analytics.application;

import com.aislp.analytics.infrastructure.persistence.mapper.AnalyticsMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * 访问事件消费（TD 8.5 / 8.6）：eventId 幂等 → PV 累加 → UV 去重表 → 来源/设备维度。
 * 手动 ACK + 失败重试 3 次（1s/5s/15s）+ DLQ，由 application.yml 配置驱动。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VisitEventConsumer {

    private final AnalyticsMapper analyticsMapper;
    private final ObjectMapper objectMapper;

    @Value("${app.analytics.stat-zone:Asia/Shanghai}")
    private String statZone;

    @RabbitListener(queues = "${app.mq.queue-visit:link.visit.queue}")
    @Transactional
    public void onMessage(Message message) {
        try {
            JsonNode root = objectMapper.readTree(message.getBody());
            JsonNode payload = root.has("payload") ? root.get("payload") : root;
            String eventId = root.path("eventId").asText();
            Long linkId = payload.path("linkId").asLong();
            Long ownerUserId = payload.path("ownerUserId").asLong();
            String visitorHash = payload.path("visitorHash").asText("");
            String sourceType = payload.path("sourceType").asText("DIRECT");
            String deviceType = payload.path("deviceType").asText("UNKNOWN");
            String browser = payload.path("browser").asText("");
            String os = payload.path("os").asText("");
            String referer = payload.path("referer").asText("");
            String ipHash = payload.path("ipHash").asText("");
            LocalDateTime eventTime = OffsetDateTime.parse(payload.path("eventTime").asText())
                    .atZoneSameInstant(ZoneId.of(statZone)).toLocalDateTime();
            LocalDate statDate = eventTime.toLocalDate();

            int inserted = analyticsMapper.insertEvent(eventId, linkId, ownerUserId, eventTime,
                    visitorHash, ipHash, referer, sourceType, deviceType, browser, os);
            if (inserted == 0) {
                log.debug("重复事件已忽略 eventId={}", eventId);
                return;
            }
            analyticsMapper.upsertPv(linkId, ownerUserId, statDate);
            int uvDelta = visitorHash.isEmpty() ? 0
                    : analyticsMapper.insertUv(linkId, statDate, visitorHash);
            analyticsMapper.upsertSource(linkId, ownerUserId, statDate, sourceType,
                    extractDomain(referer), uvDelta);
            analyticsMapper.upsertDevice(linkId, ownerUserId, statDate, deviceType, browser, os, uvDelta);
        } catch (Exception ex) {
            log.error("访问事件处理失败，交由重试/死信", ex);
            throw new IllegalStateException("visit event handle failed", ex);
        }
    }

    private String extractDomain(String referer) {
        if (referer == null || referer.isBlank()) {
            return "";
        }
        try {
            return java.net.URI.create(referer).getHost() == null ? "" : java.net.URI.create(referer).getHost();
        } catch (Exception ex) {
            return "";
        }
    }
}
