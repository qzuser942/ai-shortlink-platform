package com.aislp.ai.infrastructure;

import com.aislp.core.api.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.Map;

@FeignClient(name = "link-service", path = "/internal/v1", configuration = AiFeignConfig.class)
public interface LinkInternalClient {

    @PostMapping("/links")
    Result<Map<String, Object>> create(@RequestHeader("X-User-Id") Long userId,
                                       @RequestHeader("Idempotency-Key") String idempotencyKey,
                                       @RequestBody CreateLinkRequest request);

    record CreateLinkRequest(String originalUrl, String title, String description,
                             String groupName, java.util.List<Long> tagIds, String expireAt) {
    }
}
