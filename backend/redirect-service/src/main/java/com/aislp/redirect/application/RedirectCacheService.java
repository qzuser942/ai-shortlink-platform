package com.aislp.redirect.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 跳转缓存（SAD 4.4.4 / TD 7）：
 * Key 前缀与 Link 侧失效前缀必须一致，TTL 300s + 0~30s 抖动，不缓存已过期链接。
 */
@Service
@RequiredArgsConstructor
public class RedirectCacheService {

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    @Value("${app.redirect.cache-key-prefix:sl:link:}")
    private String cachePrefix;

    @Value("${app.redirect.negative-cache-key-prefix:sl:link:negative:}")
    private String negativePrefix;

    @Value("${app.redirect.cache-ttl-seconds:300}")
    private long ttlSeconds;

    @Value("${app.redirect.cache-ttl-jitter-seconds:30}")
    private long jitterSeconds;

    @Value("${app.redirect.negative-cache-ttl-seconds:30}")
    private long negativeTtlSeconds;

    public Optional<CachedLink> get(String shortCode) {
        String raw = redisTemplate.opsForValue().get(cachePrefix + shortCode);
        if (raw == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(raw, CachedLink.class));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    public void put(String shortCode, CachedLink link) {
        try {
            String payload = objectMapper.writeValueAsString(link);
            long ttl = ttlSeconds + ThreadLocalRandom.current().nextLong(Math.max(1, jitterSeconds));
            redisTemplate.opsForValue().set(cachePrefix + shortCode, payload, Duration.ofSeconds(ttl));
        } catch (Exception ignored) {
            // 缓存写入失败不影响跳转
        }
    }

    public void putNegative(String shortCode) {
        redisTemplate.opsForValue().set(negativePrefix + shortCode, "1",
                Duration.ofSeconds(negativeTtlSeconds));
    }

    public boolean isNegative(String shortCode) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(negativePrefix + shortCode));
    }

    public void evict(String shortCode) {
        redisTemplate.delete(cachePrefix + shortCode);
        redisTemplate.delete(negativePrefix + shortCode);
    }

    public record CachedLink(Long linkId, Long ownerUserId, String originalUrl,
                             String status, String expireAt, Integer version) {
    }
}
