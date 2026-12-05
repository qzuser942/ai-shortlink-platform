package com.aislp.analytics.application;

import com.aislp.analytics.infrastructure.persistence.mapper.AnalyticsMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * TC-019~021：事件幂等、PV 累加、UV 去重与 UTC+08:00 归集（TD 8.5 / SRS 27）。
 */
@ExtendWith(MockitoExtension.class)
class VisitEventConsumerTest {

    @Mock
    private AnalyticsMapper analyticsMapper;

    private VisitEventConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new VisitEventConsumer(analyticsMapper, new ObjectMapper());
        ReflectionTestUtils.setField(consumer, "statZone", "Asia/Shanghai");
    }

    @Test
    @DisplayName("TC-019 首次事件：写明细 + PV 累加 + UV 去重 + 来源/设备维度")
    void firstEventAggregates() {
        when(analyticsMapper.insertEvent(anyString(), anyLong(), anyLong(), any(), anyString(),
                anyString(), anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(1);
        when(analyticsMapper.insertUv(anyLong(), any(), anyString())).thenReturn(1);

        consumer.onMessage(message("evt_1", "2026-12-05T10:00:00Z"));

        verify(analyticsMapper).insertEvent(anyString(), anyLong(), anyLong(), any(), anyString(),
                anyString(), anyString(), anyString(), anyString(), anyString(), anyString());
        ArgumentCaptor<LocalDate> dateCaptor = ArgumentCaptor.forClass(LocalDate.class);
        verify(analyticsMapper).upsertPv(anyLong(), anyLong(), dateCaptor.capture());
        assertThat(dateCaptor.getValue()).isEqualTo(LocalDate.of(2026, 12, 5));
        verify(analyticsMapper).upsertSource(anyLong(), anyLong(), any(), anyString(), anyString(), anyInt());
        verify(analyticsMapper).upsertDevice(anyLong(), anyLong(), any(), anyString(), anyString(),
                anyString(), anyInt());
    }

    @Test
    @DisplayName("TC-020 重复 eventId：明细插入 0 行，跳过全部聚合（幂等）")
    void duplicateEventSkipped() {
        when(analyticsMapper.insertEvent(anyString(), anyLong(), anyLong(), any(), anyString(),
                anyString(), anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(0);

        consumer.onMessage(message("evt_dup", "2026-12-05T10:00:00Z"));

        verify(analyticsMapper, never()).upsertPv(anyLong(), anyLong(), any());
        verifyNoMoreInteractions(analyticsMapper);
    }

    @Test
    @DisplayName("TC-021 跨日归集：UTC 16:30 → Asia/Shanghai 次日 stat_date")
    void statDateUsesStatZone() {
        when(analyticsMapper.insertEvent(anyString(), anyLong(), anyLong(), any(), anyString(),
                anyString(), anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(1);
        when(analyticsMapper.insertUv(anyLong(), any(), anyString())).thenReturn(0);

        consumer.onMessage(message("evt_2", "2026-12-05T16:30:00Z"));

        ArgumentCaptor<LocalDate> dateCaptor = ArgumentCaptor.forClass(LocalDate.class);
        verify(analyticsMapper).upsertPv(anyLong(), anyLong(), dateCaptor.capture());
        assertThat(dateCaptor.getValue()).isEqualTo(LocalDate.of(2026, 12, 6));
    }

    private Message message(String eventId, String eventTime) {
        String json = """
                {
                  "eventId": "%s",
                  "eventType": "LinkVisited",
                  "eventVersion": 1,
                  "occurredAt": "%s",
                  "producer": "redirect-service",
                  "traceId": "trace-1",
                  "payload": {
                    "linkId": 1,
                    "ownerUserId": 2,
                    "shortCode": "aB3xY9z",
                    "eventTime": "%s",
                    "visitorHash": "hash-visitor",
                    "ipHash": "hash-ip",
                    "referer": "https://www.google.com/search?q=aislp",
                    "sourceType": "SEARCH",
                    "deviceType": "MOBILE",
                    "browser": null,
                    "os": null
                  }
                }
                """.formatted(eventId, eventTime, eventTime);
        return new Message(json.getBytes(StandardCharsets.UTF_8), new MessageProperties());
    }
}
