package com.aislp.redirect.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 访问事件投递（TD 8.4）：有界队列 + 固定线程数，队列满或超时即丢弃并计数，绝不阻塞 302。
 */
@Slf4j
@Component
public class VisitEventPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final ThreadPoolExecutor executor;
    private final int queueCapacity;
    private final AtomicLong dropped = new AtomicLong();

    @Value("${app.mq.exchange-event:link.event.exchange}")
    private String exchange;

    @Value("${app.mq.routing-visit:link.visit}")
    private String routingKey;

    @Value("${app.mq.queue-visit:link.visit.queue}")
    private String queueName;

    public VisitEventPublisher(RabbitTemplate rabbitTemplate,
                               ObjectMapper objectMapper,
                               @Value("${app.event.queue-capacity:10000}") int queueCapacity,
                               @Value("${app.event.worker-threads:2}") int workerThreads) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.queueCapacity = queueCapacity;
        this.executor = new ThreadPoolExecutor(workerThreads, workerThreads, 60, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(queueCapacity), new ThreadPoolExecutor.AbortPolicy());
    }

    public void publish(Long linkId, Long ownerUserId, String shortCode, String sourceIp,
                        String userAgent, String referer) {
        try {
            executor.execute(() -> doPublish(linkId, ownerUserId, shortCode, sourceIp, userAgent, referer));
        } catch (Exception ex) {
            dropped.incrementAndGet();
            log.warn("访问事件队列已满，丢弃统计 linkId={} dropped={}", linkId, dropped.get());
        }
    }

    public long droppedCount() {
        return dropped.get();
    }

    public int queueSize() {
        return executor.getQueue().size();
    }

    public int queueCapacity() {
        return queueCapacity;
    }

    private void doPublish(Long linkId, Long ownerUserId, String shortCode, String sourceIp,
                           String userAgent, String referer) {
        try {
            Map<String, Object> event = new LinkedHashMap<>();
            event.put("eventId", "evt_" + UUID.randomUUID().toString().replace("-", ""));
            event.put("eventType", "LinkVisited");
            event.put("eventVersion", 1);
            event.put("occurredAt", OffsetDateTime.now().toString());
            event.put("producer", "redirect-service");
            event.put("traceId", "");
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("linkId", linkId);
            payload.put("ownerUserId", ownerUserId);
            payload.put("shortCode", shortCode);
            payload.put("eventTime", OffsetDateTime.now().toString());
            payload.put("visitorHash", HashUtils.hmac("visitor", sourceIp + "|" + userAgent));
            payload.put("ipHash", HashUtils.hmac("ip", sourceIp));
            payload.put("referer", referer);
            payload.put("sourceType", SourceClassifier.classify(referer));
            payload.put("deviceType", DeviceClassifier.classify(userAgent));
            payload.put("browser", null);
            payload.put("os", null);
            event.put("payload", payload);
            rabbitTemplate.convertAndSend(exchange, routingKey,
                    objectMapper.writeValueAsString(event));
        } catch (Exception ex) {
            dropped.incrementAndGet();
            log.warn("访问事件投递失败，丢弃统计 linkId={}", linkId, ex);
        }
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdown();
    }

    static final class HashUtils {
        private HashUtils() {
        }

        static String hmac(String secret, String value) {
            try {
                javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
                mac.init(new javax.crypto.spec.SecretKeySpec(
                        secret.getBytes(java.nio.charset.StandardCharsets.UTF_8), "HmacSHA256"));
                return java.util.Base64.getUrlEncoder().withoutPadding()
                        .encodeToString(mac.doFinal(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            } catch (Exception ex) {
                return "unknown";
            }
        }
    }

    static final class SourceClassifier {
        private SourceClassifier() {
        }

        static String classify(String referer) {
            if (referer == null || referer.isBlank()) {
                return "DIRECT";
            }
            String lower = referer.toLowerCase();
            if (lower.contains("baidu.") || lower.contains("google.") || lower.contains("bing.")) {
                return "SEARCH";
            }
            if (lower.contains("weibo.") || lower.contains("wechat.") || lower.contains("twitter.")) {
                return "SOCIAL";
            }
            return "REFERRAL";
        }
    }

    static final class DeviceClassifier {
        private DeviceClassifier() {
        }

        static String classify(String userAgent) {
            if (userAgent == null || userAgent.isBlank()) {
                return "UNKNOWN";
            }
            String ua = userAgent.toLowerCase();
            if (ua.contains("bot") || ua.contains("spider") || ua.contains("crawler")) {
                return "BOT";
            }
            if (ua.contains("mobile") || ua.contains("iphone") || ua.contains("android")) {
                return "MOBILE";
            }
            if (ua.contains("tablet") || ua.contains("ipad")) {
                return "TABLET";
            }
            return "DESKTOP";
        }
    }
}
