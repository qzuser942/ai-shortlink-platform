package com.aislp.redirect.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * 缓存失效消费（TD 8.3）：Link Service 发布 LinkChanged → 删除对应 Key，不重建。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CacheInvalidationListener {

    private final RedirectCacheService cacheService;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = "${app.mq.queue-cache:link.cache.queue}")
    public void onMessage(Message message) throws IOException {
        String body = new String(message.getBody());
        try {
            JsonNode node = objectMapper.readTree(body);
            String shortCode = node.path("shortCode").asText(null);
            if (shortCode == null && node.has("payload")) {
                shortCode = node.path("payload").path("shortCode").asText(null);
            }
            if (shortCode != null) {
                cacheService.evict(shortCode);
                log.debug("缓存已失效 shortCode={}", shortCode);
            }
        } catch (Exception ex) {
            log.warn("缓存失效消息处理失败，将进入重试/死信", ex);
            throw ex;
        }
    }
}
