package com.aislp.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * API Gateway 启动类。
 * <p>职责：统一路由、认证前置校验、限流、TraceId 注入、审计日志聚合读模型。
 * 依据：SAD 4.1.4 路由表、API Design 4.1 / 4.4。
 */
@SpringBootApplication(scanBasePackages = "com.aislp")
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}