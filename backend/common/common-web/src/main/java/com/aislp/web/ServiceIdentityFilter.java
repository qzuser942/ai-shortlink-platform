package com.aislp.web;

import com.aislp.core.api.ErrorCode;
import com.aislp.core.api.Result;
import com.aislp.core.trace.TraceContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * 内部接口服务身份校验（API Design 10.5）：
 * /internal/** 必须携带 X-Service-Token，且与 app.security.service-token 一致。
 * 未配置该密钥时（本地空跑）放行并打印告警。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class ServiceIdentityFilter extends OncePerRequestFilter {

    public static final String HEADER_SERVICE_TOKEN = "X-Service-Token";

    private final ObjectMapper objectMapper;
    private final String expectedToken;

    public ServiceIdentityFilter(ObjectMapper objectMapper,
                                 @Value("${app.security.service-token:}") String expectedToken) {
        this.objectMapper = objectMapper;
        this.expectedToken = expectedToken;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (!request.getRequestURI().startsWith("/internal/")) {
            filterChain.doFilter(request, response);
            return;
        }
        if (!StringUtils.hasText(expectedToken)) {
            filterChain.doFilter(request, response);
            return;
        }
        String provided = request.getHeader(HEADER_SERVICE_TOKEN);
        if (!constantTimeEquals(expectedToken, provided)) {
            response.setStatus(ErrorCode.UNAUTHORIZED.httpStatus());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            objectMapper.writeValue(response.getWriter(),
                    Result.fail(ErrorCode.UNAUTHORIZED, "服务身份校验失败"));
            return;
        }
        filterChain.doFilter(request, response);
    }

    private boolean constantTimeEquals(String expected, String provided) {
        if (provided == null) {
            return false;
        }
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8));
    }

    static String traceId() {
        return TraceContext.current();
    }
}
