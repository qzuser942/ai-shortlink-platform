package com.aislp.link;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Link Service 启动类。
 * <p>职责：短链接、短码、标签、风险记录、短链接审计、Outbox 发布。
 * 依据：SAD 4.3、DDD 第六章、DB 第五章（sl_* 共 6 张表）。
 */
@SpringBootApplication(scanBasePackages = "com.aislp")
@EnableFeignClients
@EnableScheduling
@MapperScan("com.aislp.link.infrastructure.persistence.mapper")
public class LinkServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(LinkServiceApplication.class, args);
    }
}