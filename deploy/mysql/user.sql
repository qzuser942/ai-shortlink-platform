-- ============================================================================
-- AI ShortLink Platform · 逻辑库 shortlink_user 初始化脚本
-- 依据：DB-AISLP-001 V1.0.0-FROZEN（第四章 + 4.7），本文件由文档 DDL 逐字抽取生成
-- 表数量：7 张；字符集 utf8mb4；短码列使用 utf8mb4_0900_bin
-- 执行方：Flyway（user-service 独立 datasource），禁止手工改历史脚本
-- ============================================================================
SET NAMES utf8mb4;
-- 显式选中本库：Flyway 与 docker-entrypoint-initdb.d 两种执行方式都必须可用
USE shortlink_user;

-- ---------------------------------------------------------------- sys_user
CREATE TABLE sys_user (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '用户ID',

    username VARCHAR(32) NOT NULL COMMENT '用户名',
    email VARCHAR(128) NOT NULL COMMENT '邮箱',

    password_hash VARCHAR(255) NOT NULL COMMENT 'BCrypt密码哈希',

    nickname VARCHAR(64) DEFAULT NULL COMMENT '昵称',
    avatar_url VARCHAR(512) DEFAULT NULL COMMENT '头像地址',

    status VARCHAR(16) NOT NULL DEFAULT 'NORMAL'
        COMMENT 'NORMAL/DISABLED/DELETED',

    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',

    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),

    PRIMARY KEY (id),

    UNIQUE KEY uk_username (username),
    UNIQUE KEY uk_email (email),

    KEY idx_status_created (status, created_at)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='用户表';

-- ---------------------------------------------------------------- sys_role
CREATE TABLE sys_role (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '角色ID',

    role_code VARCHAR(64) NOT NULL COMMENT '角色编码',
    role_name VARCHAR(64) NOT NULL COMMENT '角色名称',
    description VARCHAR(255) DEFAULT NULL COMMENT '角色描述',

    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),

    PRIMARY KEY (id),
    UNIQUE KEY uk_role_code (role_code)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='角色表';

-- ---------------------------------------------------------------- sys_permission
CREATE TABLE sys_permission (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '权限ID',

    permission_code VARCHAR(128) NOT NULL COMMENT '权限编码',
    permission_name VARCHAR(128) NOT NULL COMMENT '权限名称',
    description VARCHAR(255) DEFAULT NULL COMMENT '权限描述',

    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),

    PRIMARY KEY (id),
    UNIQUE KEY uk_permission_code (permission_code)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='权限表';

-- ---------------------------------------------------------------- sys_user_role
CREATE TABLE sys_user_role (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',

    user_id BIGINT NOT NULL COMMENT '用户ID',
    role_id BIGINT NOT NULL COMMENT '角色ID',

    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    PRIMARY KEY (id),

    UNIQUE KEY uk_user_role (user_id, role_id),
    KEY idx_role_id (role_id),

    CONSTRAINT fk_user_role_user
        FOREIGN KEY (user_id) REFERENCES sys_user(id),

    CONSTRAINT fk_user_role_role
        FOREIGN KEY (role_id) REFERENCES sys_role(id)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='用户角色关联表';

-- ---------------------------------------------------------------- sys_role_permission
CREATE TABLE sys_role_permission (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',

    role_id BIGINT NOT NULL COMMENT '角色ID',
    permission_id BIGINT NOT NULL COMMENT '权限ID',

    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    PRIMARY KEY (id),

    UNIQUE KEY uk_role_permission (role_id, permission_id),
    KEY idx_permission_id (permission_id),

    CONSTRAINT fk_role_permission_role
        FOREIGN KEY (role_id) REFERENCES sys_role(id),

    CONSTRAINT fk_role_permission_permission
        FOREIGN KEY (permission_id) REFERENCES sys_permission(id)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='角色权限关联表';

-- ---------------------------------------------------------------- sys_refresh_token
CREATE TABLE sys_refresh_token (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',

    token_id VARCHAR(64) NOT NULL COMMENT 'Token唯一标识',
    user_id BIGINT NOT NULL COMMENT '用户ID',

    token_hash VARCHAR(255) NOT NULL COMMENT 'Refresh Token哈希',

    expires_at DATETIME(3) NOT NULL COMMENT '过期时间',

    revoked TINYINT NOT NULL DEFAULT 0 COMMENT '是否撤销',

    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    last_used_at DATETIME(3) DEFAULT NULL COMMENT '最后使用时间',

    PRIMARY KEY (id),

    UNIQUE KEY uk_token_id (token_id),
    KEY idx_user_revoked (user_id, revoked),
    KEY idx_expires_at (expires_at)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='Refresh Token持久化记录';

-- ---------------------------------------------------------------- sys_audit_log
CREATE TABLE sys_audit_log (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',

    user_id BIGINT DEFAULT NULL COMMENT '用户ID',

    operation_type VARCHAR(64) NOT NULL COMMENT '操作类型',
    result VARCHAR(16) NOT NULL COMMENT 'SUCCESS/FAILURE',

    source_ip_hash VARCHAR(128) DEFAULT NULL COMMENT '匿名化来源标识',
    user_agent VARCHAR(512) DEFAULT NULL COMMENT '客户端信息',

    detail JSON DEFAULT NULL COMMENT '审计详情',

    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    PRIMARY KEY (id),

    KEY idx_user_time (user_id, created_at),
    KEY idx_operation_time (operation_type, created_at)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='用户认证与安全审计表';

