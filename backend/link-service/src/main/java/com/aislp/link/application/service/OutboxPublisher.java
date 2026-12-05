package com.aislp.link.application.service;

import com.aislp.link.infrastructure.persistence.entity.SlOutboxEvent;
import com.aislp.link.infrastructure.persistence.mapper.SlOutboxEventMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Outbox 发布器（TD 8.6）：轮询 PENDING → 发 MQ → 标记 PUBLISHED；
 * 失败按 5 次上限重试并指数退避（1s/5s/15s…上限 60s）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxPublisher {

    private final SlOutboxEventMapper outboxMapper;
    private final RabbitTemplate rabbitTemplate;

    @Value("${app.mq.exchange-cache:link.cache.exchange}")
    private String exchange;

    @Value("${app.mq.routing-cache-invalidate:link.cache.invalidate}")
    private String routingKey;

    @Value("${app.outbox.batch-size:100}")
    private int batchSize;

    @Value("${app.outbox.publish-retry-max:5}")
    private int maxRetry;

    @Scheduled(fixedDelayString = "${app.outbox.fixed-delay-ms:2000}")
    public void publishPending() {
        List<SlOutboxEvent> events = outboxMapper.selectPending(batchSize);
        for (SlOutboxEvent event : events) {
            try {
                rabbitTemplate.convertAndSend(exchange, routingKey, event.getPayload());
                event.setStatus("PUBLISHED");
                event.setPublishedAt(LocalDateTime.now());
                outboxMapper.updateById(event);
            } catch (Exception ex) {
                int retry = event.getRetryCount() == null ? 0 : event.getRetryCount() + 1;
                event.setRetryCount(retry);
                if (retry >= maxRetry) {
                    event.setStatus("FAILED");
                } else {
                    long backoff = Math.min(60, (long) Math.pow(5, retry));
                    event.setNextRetryAt(LocalDateTime.now().plusSeconds(backoff));
                }
                outboxMapper.updateById(event);
                log.warn("Outbox 发布失败 eventId={} retry={}", event.getEventId(), retry, ex);
            }
        }
    }
}
