package com.aislp.ai;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * AI Service 启动类。
 * <p>职责：会话、创建建议、统计问答、运营报告、风险辅助、Token 用量与费用。
 * 依据：SAD 4.7、DDD 第九章、DB 第九章（ai_* 共 5 张表）。
 */
@SpringBootApplication(scanBasePackages = "com.aislp")
@EnableFeignClients
@MapperScan("com.aislp.ai.infrastructure.persistence.mapper")
public class AiServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiServiceApplication.class, args);
    }
}