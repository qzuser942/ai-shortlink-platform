package com.aislp.redirect.interfaces;

import com.aislp.core.api.Result;
import com.aislp.redirect.application.RedirectCacheService;
import com.aislp.redirect.application.RedirectCacheService.CachedLink;
import com.aislp.redirect.application.VisitEventPublisher;
import com.aislp.redirect.infrastructure.LinkClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 跳转入口（API 7.1）：不校验用户状态、零额外依赖；
 * 404 / 410 / 503 返回统一不可访问页 + X-Error-Code 机器可读业务码。
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class RedirectController {

    private static final Pattern SHORT_CODE = Pattern.compile("^[A-Za-z0-9]{4,16}$");

    private final RedirectCacheService cacheService;
    private final LinkClient linkClient;
    private final VisitEventPublisher eventPublisher;

    @GetMapping("/{shortCode}")
    public ResponseEntity<?> redirect(@PathVariable String shortCode,
                                      @org.springframework.web.bind.annotation.RequestHeader(
                                              value = "User-Agent", required = false) String userAgent,
                                      @org.springframework.web.bind.annotation.RequestHeader(
                                              value = "Referer", required = false) String referer,
                                      jakarta.servlet.http.HttpServletRequest request) {
        if (!SHORT_CODE.matcher(shortCode).matches()) {
            return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_JSON)
                    .body(Result.fail("INVALID_PARAMETER", "短码格式非法"));
        }
        if (cacheService.isNegative(shortCode)) {
            return unavailable(HttpStatus.NOT_FOUND, "LINK_NOT_FOUND");
        }

        Optional<CachedLink> cached = cacheService.get(shortCode);
        CachedLink link;
        if (cached.isPresent()) {
            link = cached.get();
        } else {
            try {
                Result<LinkClient.ResolvePayload> result = linkClient.resolve(shortCode);
                if (!result.success() || result.data() == null) {
                    cacheService.putNegative(shortCode);
                    return unavailable(HttpStatus.NOT_FOUND, "LINK_NOT_FOUND");
                }
                LinkClient.ResolvePayload payload = result.data();
                link = new CachedLink(payload.linkId(), payload.ownerUserId(), payload.originalUrl(),
                        payload.status(), payload.expireAt(), payload.version());
                if ("ACTIVE".equals(link.status())) {
                    cacheService.put(shortCode, link);
                }
            } catch (Exception ex) {
                log.warn("回源 Link Service 失败 shortCode={}", shortCode, ex);
                return unavailable(HttpStatus.SERVICE_UNAVAILABLE, "DEPENDENCY_UNAVAILABLE");
            }
        }

        String errorCode = evaluator(link);
        if (errorCode != null) {
            return unavailable(HttpStatus.GONE, errorCode);
        }
        eventPublisher.publish(link.linkId(), link.ownerUserId(), shortCode,
                clientIp(request), userAgent, referer);

        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(link.originalUrl()))
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .build();
    }

    private String evaluator(CachedLink link) {
        if ("BLOCKED".equals(link.status())) {
            return "LINK_BLOCKED";
        }
        if ("DISABLED".equals(link.status())) {
            return "LINK_DISABLED";
        }
        if ("EXPIRED".equals(link.status())) {
            return "LINK_EXPIRED";
        }
        if (link.expireAt() != null && !link.expireAt().isBlank()
                && LocalDateTime.parse(link.expireAt()).isBefore(LocalDateTime.now())) {
            return "LINK_EXPIRED";
        }
        return null;
    }

    private ResponseEntity<String> unavailable(HttpStatus status, String code) {
        return ResponseEntity.status(status)
                .contentType(MediaType.TEXT_HTML)
                .header("X-Error-Code", code)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body("<!doctype html><html><body><h1>链接不可访问</h1></body></html>");
    }

    private String clientIp(jakarta.servlet.http.HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
