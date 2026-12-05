package com.aislp.security;

import com.aislp.core.api.BizException;
import com.aislp.core.api.ErrorCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Access Token 签发与校验（SRS 7.1.2：1800s、issuer=aislp）。
 */
@Service
public class JwtTokenService {

    private final JwtProperties properties;
    private final SecretKey key;

    public JwtTokenService(JwtProperties properties) {
        this.properties = properties;
        if (properties.getSecret() == null || properties.getSecret().isBlank()) {
            throw new IllegalStateException("环境变量 JWT_SECRET 未配置");
        }
        byte[] bytes = properties.getSecret().getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET 至少 32 字节");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
    }

    public String issueAccessToken(Long userId, String username, Set<String> roles) {
        Instant now = Instant.now();
        Instant exp = now.plusSeconds(properties.getAccessTokenTtlSeconds());
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(String.valueOf(userId))
                .issuer(properties.getIssuer())
                .claim("username", username)
                .claim("roles", roles == null ? List.of() : List.copyOf(roles))
                .issuedAt(Date.from(now))
                .expiration(Date.from(exp))
                .signWith(key)
                .compact();
    }

    @SuppressWarnings("unchecked")
    public JwtPrincipal parse(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .requireIssuer(properties.getIssuer())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            Object rawRoles = claims.get("roles");
            Set<String> roles = rawRoles instanceof List<?> list
                    ? list.stream().map(String::valueOf).collect(Collectors.toSet())
                    : Set.of();
            return new JwtPrincipal(Long.valueOf(claims.getSubject()),
                    claims.get("username", String.class), roles);
        } catch (ExpiredJwtException ex) {
            throw new BizException(ErrorCode.TOKEN_EXPIRED, "Token 已过期");
        } catch (JwtException | IllegalArgumentException ex) {
            throw new BizException(ErrorCode.TOKEN_INVALID, "Token 无效");
        }
    }

    public long accessTtlSeconds() {
        return properties.getAccessTokenTtlSeconds();
    }

    public record JwtPrincipal(Long userId, String username, Set<String> roles) {
    }
}
