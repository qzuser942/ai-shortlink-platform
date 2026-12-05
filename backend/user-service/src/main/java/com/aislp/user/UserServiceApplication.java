package com.aislp.user;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * User Service 启动类。
 * <p>职责：身份、认证、Token、RBAC、认证审计。
 * 依据：SAD 4.2、DDD 第五章、DB 第四章（sys_* 共 7 张表）。
 */
@SpringBootApplication(scanBasePackages = "com.aislp")
@EnableFeignClients
@MapperScan("com.aislp.user.infrastructure.persistence.mapper")
public class UserServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(UserServiceApplication.class, args);
    }
}