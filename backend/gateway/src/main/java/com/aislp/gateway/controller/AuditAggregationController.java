package com.aislp.gateway.controller;

import com.aislp.core.api.BizException;
import com.aislp.core.api.ErrorCode;
import com.aislp.core.api.Result;
import com.aislp.core.context.UserContext;
import com.aislp.core.trace.TraceContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 审计聚合读模型（API 4.4 / SAD 4.1.4）：
 * 并发扇出 User / Link / AI 三处内部审计接口，归并后内存分页，部分失败降级返回 partial=true。
 */
@RestController
@RequestMapping("/api/v1/admin/audit-logs")
public class AuditAggregationController {

    private static final String ROLE_ADMIN = "ROLE_ADMIN";
    private static final int MAX_PAGE_SIZE = 100;

    private final WebClient.Builder webClientBuilder;
    private final String serviceToken;
    private final int aggregateMaxPageSize;

    private static final org.slf4j.Logger LOG =
            org.slf4j.LoggerFactory.getLogger(AuditAggregationController.class);

    private final com.aislp.gateway.security.JwtRolesResolver rolesResolver;

    public AuditAggregationController(WebClient.Builder webClientBuilder,
                                      @Value("${app.security.service-token:}") String serviceToken,
                                      @Value("${app.audit.aggregate-max-page-size:50}")
                                      int aggregateMaxPageSize,
                                      com.aislp.gateway.security.JwtRolesResolver rolesResolver) {
        this.webClientBuilder = webClientBuilder;
        this.serviceToken = serviceToken;
        this.aggregateMaxPageSize = aggregateMaxPageSize;
        this.rolesResolver = rolesResolver;
    }

    @GetMapping
    public Mono<Result<Map<String, Object>>> query(
            @RequestHeader(value = UserContext.HEADER_USER_ROLES, required = false) String roles,
            @RequestHeader(value = org.springframework.http.HttpHeaders.AUTHORIZATION, required = false)
            String authorization,
            @RequestParam(required = false) String service,
            @RequestParam(required = false) String operationType,
            @RequestParam(required = false) Long operatorId,
            @RequestParam OffsetDateTime startTime,
            @RequestParam OffsetDateTime endTime,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        // 本地控制器不经过 GlobalFilter，X-User-Roles 可能不存在，回退到直接解析 JWT
        java.util.Set<String> roleSet = roles != null && !roles.isBlank()
                ? java.util.Set.of(roles.split(","))
                : rolesResolver.rolesOf(authorization);
        requireAdmin(roleSet);
        if (page < 1 || size < 1 || size > MAX_PAGE_SIZE || (long) page * size > 1000) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "分页参数非法：page×size ≤ 1000");
        }

        List<DomainCall> calls = new ArrayList<>();
        if (service == null || "USER".equalsIgnoreCase(service)) {
            calls.add(new DomainCall("USER", "user-service"));
        }
        if (service == null || "LINK".equalsIgnoreCase(service)) {
            calls.add(new DomainCall("LINK", "link-service"));
        }
        if (service == null || "AI".equalsIgnoreCase(service)) {
            calls.add(new DomainCall("AI", "ai-service"));
        }
        if (calls.isEmpty()) {
            throw new BizException(ErrorCode.INVALID_PARAMETER, "service 取值必须是 USER/LINK/AI");
        }

        String callerId = rolesResolver.subjectOf(authorization);
        List<Mono<DomainResult>> monos = calls.stream()
                .map(call -> fetchDomain(call, operationType, operatorId, startTime, endTime, callerId)
                        .onErrorResume(ex -> {
                            LOG.warn("审计聚合扇出失败 service={} : {}", call.service(), ex.toString());
                            return Mono.just(new DomainResult(call.service(), List.of(), false));
                        }))
                .toList();

        return Mono.zip(monos, results -> {
            List<Map<String, Object>> records = new ArrayList<>();
            List<String> failed = new ArrayList<>();
            for (Object item : results) {
                DomainResult result = (DomainResult) item;
                if (!result.success()) {
                    failed.add(result.service());
                }
                result.records().forEach(record -> records.add(normalize(record, result.service())));
            }
            records.sort(Comparator.comparing(
                    (Map<String, Object> record) -> String.valueOf(record.getOrDefault("createdAt", "")),
                    Comparator.reverseOrder()));

            int total = records.size();
            int from = Math.min((page - 1) * size, total);
            int to = Math.min(from + size, total);
            List<Map<String, Object>> pageRecords = records.subList(from, to);

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("records", pageRecords);
            data.put("page", page);
            data.put("size", size);
            data.put("total", total);
            data.put("pages", (total + size - 1) / size);
            data.put("partial", !failed.isEmpty());
            data.put("failedServices", failed);
            return Result.ok(data);
        });
    }

    @SuppressWarnings("unchecked")
    private Mono<DomainResult> fetchDomain(DomainCall call, String operationType, Long operatorId,
                                           OffsetDateTime startTime, OffsetDateTime endTime,
                                           String callerId) {
        return webClientBuilder.build()
                .get()
                .uri(uriBuilder -> uriBuilder
                        .scheme("http").host(call.host()).path("/internal/v1/audit-logs")
                        .queryParamIfPresent("operationType",
                                java.util.Optional.ofNullable(operationType))
                        .queryParamIfPresent("operatorId", java.util.Optional.ofNullable(operatorId))
                        .queryParam("startTime", startTime.toString())
                        .queryParam("endTime", endTime.toString())
                        .queryParam("page", 1)
                        .queryParam("size", aggregateMaxPageSize)
                        .build())
                .header("X-Service-Token", serviceToken)
                .header(UserContext.HEADER_USER_ID, callerId == null ? "" : callerId)
                .header(TraceContext.HEADER, TraceContext.current())
                .retrieve()
                .bodyToMono(Result.class)
                .timeout(java.time.Duration.ofSeconds(3))
                .map(body -> {
                    Object data = body.data();
                    if (!(data instanceof Map<?, ?> map)) {
                        return new DomainResult(call.service(), List.of(), false);
                    }
                    Object raw = map.get("records");
                    List<Map<String, Object>> list = raw instanceof List<?> items
                            ? (List<Map<String, Object>>) items
                            : List.<Map<String, Object>>of();
                    return new DomainResult(call.service(), list, true);
                });
    }

    private Map<String, Object> normalize(Map<String, Object> record, String service) {
        Map<String, Object> normalized = new LinkedHashMap<>(record);
        normalized.put("service", service);
        normalized.putIfAbsent("operationType", "");
        normalized.putIfAbsent("result", "SUCCESS");
        normalized.putIfAbsent("resourceType", "");
        normalized.putIfAbsent("resourceId", "");
        normalized.putIfAbsent("traceId", "");
        normalized.putIfAbsent("createdAt", "");
        return normalized;
    }

    private void requireAdmin(java.util.Set<String> roles) {
        if (roles == null || !roles.contains(ROLE_ADMIN)) {
            throw new BizException(ErrorCode.FORBIDDEN, "需要管理员权限");
        }
    }

    private record DomainCall(String service, String host) {
    }

    private record DomainResult(String service, List<Map<String, Object>> records, boolean success) {
    }
}
