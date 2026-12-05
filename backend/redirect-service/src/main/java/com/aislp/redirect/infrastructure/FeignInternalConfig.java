package com.aislp.redirect.infrastructure;

import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;

/**
 * 内部调用注入服务令牌（API 10.5）。
 */
public class FeignInternalConfig {

    @Bean
    public RequestInterceptor serviceTokenInterceptor(
            @Value("${app.security.service-token:}") String serviceToken) {
        return template -> {
            if (!serviceToken.isEmpty()) {
                template.header("X-Service-Token", serviceToken);
            }
        };
    }
}
