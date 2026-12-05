package com.aislp.redirect.infrastructure;

import com.aislp.core.api.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * 回源 Link Service（缓存未命中，超时 800ms，失败快速降级 503）。
 */
@FeignClient(name = "link-service", path = "/internal/v1",
        configuration = FeignInternalConfig.class)
public interface LinkClient {

    @GetMapping("/links/resolve/{shortCode}")
    Result<ResolvePayload> resolve(@PathVariable("shortCode") String shortCode);

    record ResolvePayload(Long linkId, Long ownerUserId, String originalUrl,
                          String expireAt, String status, Integer version) {
    }
}
