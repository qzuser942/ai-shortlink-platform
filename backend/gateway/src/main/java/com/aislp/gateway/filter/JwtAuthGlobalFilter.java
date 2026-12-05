package com.aislp.gateway.filter;

import com.aislp.core.context.UserContext;
import com.aislp.core.trace.TraceContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 网关鉴权（SAD 4.1.5）：
 * 1. 校验 JWT；2. 删除客户端伪造身份头；3. 注入可信 X-User-Id / X-User-Roles / X-Trace-Id。
 */
@Component
public class JwtAuthGlobalFilter implements GlobalFilter, Ordered {

    private static final List<String> WHITELIST = List.of(
            "/api/v1/auth/register",
            "/api/v1/auth/login",
            "/api/v1/auth/refresh"
    );

    private final SecretKey key;
    private final String issuer;
    private final ObjectMapper objectMapper;

    public JwtAuthGlobalFilter(@Value("${app.security.jwt.secret}") String secret,
                               @Value("${app.security.jwt.issuer:aislp}") String issuer,
                               ObjectMapper objectMapper) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("app.security.jwt.secret 至少 32 字节");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.issuer = issuer;
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getPath().value();
        if (isPublic(path)) {
            return chain.filter(removeSpoofedHeaders(exchange));
        }

        String authorization = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (!StringUtils.hasText(authorization) || !authorization.startsWith("Bearer ")) {
            return unauthorized(exchange, "UNAUTHORIZED", "缺少 Bearer Token");
        }
        try {
            Claims claims = Jwts.parser().verifyWith(key).requireIssuer(issuer).build()
                    .parseSignedClaims(authorization.substring(7)).getPayload();
            Set<String> roles = claims.get("roles") instanceof List<?> list
                    ? list.stream().map(String::valueOf).collect(Collectors.toSet())
                    : Set.of();
            String traceId = StringUtils.hasText(exchange.getRequest().getHeaders().getFirst(TraceContext.HEADER))
                    ? exchange.getRequest().getHeaders().getFirst(TraceContext.HEADER)
                    : TraceContext.newTraceId();

            ServerHttpRequest request = exchange.getRequest().mutate()
                    .headers(headers -> {
                        headers.remove(UserContext.HEADER_USER_ID);
                        headers.remove(UserContext.HEADER_USER_ROLES);
                        headers.set(UserContext.HEADER_USER_ID, claims.getSubject());
                        headers.set(UserContext.HEADER_USER_ROLES, String.join(",", roles));
                        headers.set(TraceContext.HEADER, traceId);
                    })
                    .build();
            return chain.filter(exchange.mutate().request(request).build());
        } catch (ExpiredJwtException ex) {
            return unauthorized(exchange, "TOKEN_EXPIRED", "Token 已过期");
        } catch (JwtException | IllegalArgumentException ex) {
            return unauthorized(exchange, "TOKEN_INVALID", "Token 无效");
        }
    }

    private boolean isPublic(String path) {
        return WHITELIST.contains(path) || path.startsWith("/actuator");
    }

    private ServerWebExchange removeSpoofedHeaders(ServerWebExchange exchange) {
        ServerHttpRequest request = exchange.getRequest().mutate()
                .headers(headers -> {
                    headers.remove(UserContext.HEADER_USER_ID);
                    headers.remove(UserContext.HEADER_USER_ROLES);
                })
                .build();
        return exchange.mutate().request(request).build();
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String code, String message) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        body.put("code", code);
        body.put("message", message);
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

    @Override
    public int getOrder() {
        return -100;
    }
}
