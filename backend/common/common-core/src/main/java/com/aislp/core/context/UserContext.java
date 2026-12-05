package com.aislp.core.context;

import com.aislp.core.api.BizException;
import com.aislp.core.api.ErrorCode;

import java.util.Set;

/**
 * 可信用户上下文：Gateway 校验 JWT 后写入 X-User-Id / X-User-Roles，
 * 内部调用由服务令牌 + X-User-Id 共同表达（API Design 10.5）。
 */
public record UserContext(Long userId, String username, Set<String> roles) {

    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_USER_ROLES = "X-User-Roles";

    private static final ThreadLocal<UserContext> CURRENT = new ThreadLocal<>();

    public static void set(UserContext context) {
        CURRENT.set(context);
    }

    public static UserContext get() {
        return CURRENT.get();
    }

    public static Long requireUserId() {
        UserContext context = CURRENT.get();
        if (context == null || context.userId() == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "缺少可信用户上下文");
        }
        return context.userId();
    }

    public static boolean hasRole(String role) {
        UserContext context = CURRENT.get();
        return context != null && context.roles() != null && context.roles().contains(role);
    }

    public static void clear() {
        CURRENT.remove();
    }
}
