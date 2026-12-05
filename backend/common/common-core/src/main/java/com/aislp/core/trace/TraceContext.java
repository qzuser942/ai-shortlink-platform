package com.aislp.core.trace;

import org.slf4j.MDC;

import java.util.UUID;

/**
 * TraceId 贯穿：Gateway 生成 → 各服务从 X-Trace-Id 继承 → 日志/响应/事件携带。
 */
public final class TraceContext {

    public static final String HEADER = "X-Trace-Id";
    private static final String MDC_KEY = "traceId";
    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    private TraceContext() {
    }

    public static void set(String traceId) {
        CURRENT.set(traceId);
        MDC.put(MDC_KEY, traceId);
    }

    public static String current() {
        String traceId = CURRENT.get();
        return traceId != null ? traceId : "N/A";
    }

    public static String currentOrCreate() {
        String traceId = CURRENT.get();
        return traceId != null ? traceId : newTraceId();
    }

    public static String newTraceId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 32);
    }

    public static void clear() {
        CURRENT.remove();
        MDC.remove(MDC_KEY);
    }
}
