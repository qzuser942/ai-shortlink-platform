package com.aislp.redirect;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * Redirect Service 启动类。
 * <p>职责：短码解析、缓存读取、302 跳转、访问事件有界异步投递。
 * <p>注意：本服务不持有 MySQL 业务库，不引入 Flyway。
 * 依据：SAD 4.4、DDD 第七章、TD 7.x / 8.x。
 */
@SpringBootApplication(scanBasePackages = "com.aislp")
@EnableFeignClients
public class RedirectServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(RedirectServiceApplication.class, args);
    }
}