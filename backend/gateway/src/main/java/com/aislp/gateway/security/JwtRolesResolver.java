package com.aislp.gateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 从 JWT 解析角色。
 *
 * <p>{@code GlobalFilter} 只对「已路由」的请求生效；网关自身的本地控制器
 * （如审计聚合 {@code /api/v1/admin/audit-logs}）走的是 RequestMappingHandlerMapping，
 * 不经过 GlobalFilter，拿不到注入的 {@code X-User-Roles}。这里提供同一套解析逻辑给它们复用。</p>
 */
@Component
public class JwtRolesResolver {

    private final SecretKey key;
    private final String issuer;

    public JwtRolesResolver(@Value("${app.security.jwt.secret}") String secret,
                            @Value("${app.security.jwt.issuer:aislp}") String issuer) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.issuer = issuer;
    }

    /** 取调用者 userId（JWT subject），内部接口用它标记操作人。 */
    public String subjectOf(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return null;
        }
        try {
            return Jwts.parser().verifyWith(key).requireIssuer(issuer).build()
                    .parseSignedClaims(authorization.substring(7)).getPayload().getSubject();
        } catch (RuntimeException ex) {
            return null;
        }
    }

    public Set<String> rolesOf(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return Collections.emptySet();
        }
        try {
            Claims claims = Jwts.parser().verifyWith(key).requireIssuer(issuer).build()
                    .parseSignedClaims(authorization.substring(7)).getPayload();
            return claims.get("roles") instanceof List<?> list
                    ? list.stream().map(String::valueOf).collect(Collectors.toSet())
                    : Collections.emptySet();
        } catch (RuntimeException ex) {
            return Collections.emptySet();
        }
    }
}
