package com.aislp.web;

import com.aislp.core.context.UserContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 解析可信用户上下文。Gateway 负责删除客户端伪造的 X-User-Id；
 * 内部调用方必须同时携带 X-Service-Token（由 ServiceIdentityFilter 校验）。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class UserContextFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String rawUserId = request.getHeader(UserContext.HEADER_USER_ID);
        String rawRoles = request.getHeader(UserContext.HEADER_USER_ROLES);
        if (StringUtils.hasText(rawUserId)) {
            try {
                Set<String> roles = StringUtils.hasText(rawRoles)
                        ? Arrays.stream(rawRoles.split(",")).map(String::trim)
                        .filter(StringUtils::hasText).collect(Collectors.toSet())
                        : Set.of();
                UserContext.set(new UserContext(Long.valueOf(rawUserId), null, roles));
            } catch (NumberFormatException ignored) {
                // 非法头按"无上下文"处理，由业务层决定是否 401
            }
        }
        try {
            filterChain.doFilter(request, response);
        } finally {
            UserContext.clear();
        }
    }
}
