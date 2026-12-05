package com.aislp.analytics;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * Analytics Service 启动类。
 * <p>职责：访问事件消费、PV/UV 聚合、趋势、来源、设备、访问明细。
 * 依据：SAD 4.6、DDD 第八章、DB 第八章（sl_visit_* 共 5 张表）。
 */
@SpringBootApplication(scanBasePackages = "com.aislp")
@EnableFeignClients
@MapperScan("com.aislp.analytics.infrastructure.persistence.mapper")
public class AnalyticsServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AnalyticsServiceApplication.class, args);
    }
}