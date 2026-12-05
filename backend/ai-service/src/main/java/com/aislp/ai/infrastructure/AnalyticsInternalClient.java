package com.aislp.ai.infrastructure;

import com.aislp.core.api.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

@FeignClient(name = "analytics-service", path = "/internal/v1/analytics",
        configuration = AiFeignConfig.class)
public interface AnalyticsInternalClient {

    @GetMapping("/overview")
    Result<Map<String, Object>> overview(@RequestHeader("X-User-Id") Long userId,
                                         @RequestParam("startDate") String startDate,
                                         @RequestParam("endDate") String endDate);

    @GetMapping("/links")
    Result<List<Map<String, Object>>> links(@RequestHeader("X-User-Id") Long userId,
                                            @RequestParam("linkIds") String linkIds,
                                            @RequestParam("startDate") String startDate,
                                            @RequestParam("endDate") String endDate);
}
