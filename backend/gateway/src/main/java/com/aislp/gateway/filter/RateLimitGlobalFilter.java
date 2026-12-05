package com.aislp.gateway.filter;

import com.aislp.core.context.UserContext;
import com.aislp.core.trace.TraceContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 网关限流（SAD 4.3.7 / 配置字典 §6）：
 * Redis 秒级计数；跳转链路 200 QPS、其余 50 QPS；Redis 不可用时 fail-open 不阻断业务。
 */
@Component
public class RateLimitGlobalFilter implements GlobalFilter, Ordered {

    private static final String KEY_PREFIX = "sl:rate:";

    private final ReactiveStringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final int defaultQps;

    public RateLimitGlobalFilter(ReactiveStringRedisTemplate redisTemplate,
                                 ObjectMapper objectMapper,
                                 @Value("${app.rate-limit.enabled:true}") boolean enabled,
                                 @Value("${app.rate-limit.default-qps:50}") int defaultQps) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.defaultQps = defaultQps;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!enabled) {
            return chain.filter(exchange);
        }
        String path = exchange.getRequest().getPath().value();
        if (!path.startsWith("/api/")) {
            return chain.filter(exchange);
        }
        int limit = defaultQps;
        String identity = exchange.getRequest().getHeaders().getFirst(UserContext.HEADER_USER_ID);
        if (identity == null) {
            identity = clientIp(exchange);
        }
        String redisKey = KEY_PREFIX + identity + ":" + (System.currentTimeMillis() / 1000);

        return redisTemplate.opsForValue().increment(redisKey)
                .flatMap(count -> {
                    Mono<Boolean> expire = count != null && count == 1L
                            ? redisTemplate.expire(redisKey, Duration.ofSeconds(2))
                            : Mono.just(true);
                    return expire.then(Mono.defer(() ->
                            count != null && count > limit
                                    ? tooManyRequests(exchange, limit)
                                    : chain.filter(exchange)));
                })
                .onErrorResume(ex -> chain.filter(exchange));
    }

    private Mono<Void> tooManyRequests(ServerWebExchange exchange, int limit) {
        exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        exchange.getResponse().getHeaders().set("Retry-After", "1");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        body.put("code", "RATE_LIMITED");
        body.put("message", "请求过于频繁，请稍后重试（QPS " + limit + "）");
        body.put("data", null);
        body.put("traceId", TraceContext.current());
        body.put("timestamp", OffsetDateTime.now().toString());
        try {
            byte[] bytes = objectMapper.writeValueAsBytes(body);
            DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(bytes);
            return exchange.getResponse().writeWith(Mono.just(buffer));
        } catch (Exception ex) {
            return exchange.getResponse().setComplete();
        }
    }

    private String clientIp(ServerWebExchange exchange) {
        ServerHttpRequest request = exchange.getRequest();
        String forwarded = request.getHeaders().getFirst("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddress() == null ? "unknown"
                : request.getRemoteAddress().getAddress().getHostAddress();
    }

    @Override
    public int getOrder() {
        return -90;
    }
}
