-- ============================================================================
-- AI ShortLink Platform · 逻辑库 shortlink_link 初始化脚本
-- 依据：DB-AISLP-001 V1.0.0-FROZEN（第五章 + 6.x），本文件由文档 DDL 逐字抽取生成
-- 表数量：6 张；字符集 utf8mb4；短码列使用 utf8mb4_0900_bin
-- 执行方：Flyway（link-service 独立 datasource），禁止手工改历史脚本
-- ============================================================================
SET NAMES utf8mb4;
-- 显式选中本库：Flyway 与 docker-entrypoint-initdb.d 两种执行方式都必须可用
USE shortlink_link;

-- ---------------------------------------------------------------- sl_link
CREATE TABLE sl_link (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '短链接ID',

    user_id BIGINT NOT NULL COMMENT '所属用户ID',

    short_code VARCHAR(16) COLLATE utf8mb4_0900_bin NOT NULL COMMENT '短码（大小写敏感）',
    original_url VARCHAR(2048) NOT NULL COMMENT '原始URL',

    title VARCHAR(128) DEFAULT NULL COMMENT '标题',
    description VARCHAR(512) DEFAULT NULL COMMENT '描述',

    group_name VARCHAR(64) DEFAULT NULL COMMENT '分组名称',

    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE'
        COMMENT 'ACTIVE/DISABLED/EXPIRED/BLOCKED/DELETED',

    expire_at DATETIME(3) DEFAULT NULL COMMENT '过期时间',

    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除',

    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',

    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),

    PRIMARY KEY (id),

    UNIQUE KEY uk_short_code (short_code),

    KEY idx_user_created (user_id, created_at, id),
    KEY idx_user_status_created (user_id, status, created_at, id),
    KEY idx_user_group_created (user_id, group_name, created_at, id),
    KEY idx_expire_at (expire_at),

    CONSTRAINT chk_link_deleted
        CHECK (deleted IN (0, 1))

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='短链接主表';

-- ---------------------------------------------------------------- sl_link_tag
CREATE TABLE sl_link_tag (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '标签ID',

    user_id BIGINT NOT NULL COMMENT '标签所属用户ID',

    tag_name VARCHAR(32) NOT NULL COMMENT '标签名称',

    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),

    PRIMARY KEY (id),

    UNIQUE KEY uk_user_tag_name (user_id, tag_name)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='用户标签表';

-- ---------------------------------------------------------------- sl_link_tag_relation
CREATE TABLE sl_link_tag_relation (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',

    link_id BIGINT NOT NULL COMMENT '短链接ID',
    tag_id BIGINT NOT NULL COMMENT '标签ID',

    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    PRIMARY KEY (id),

    UNIQUE KEY uk_link_tag (link_id, tag_id),
    KEY idx_tag_id (tag_id),

    CONSTRAINT fk_link_tag_link
        FOREIGN KEY (link_id) REFERENCES sl_link(id),

    CONSTRAINT fk_link_tag_tag
        FOREIGN KEY (tag_id) REFERENCES sl_link_tag(id)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='短链接与标签关联表';

-- ---------------------------------------------------------------- sl_risk_record
CREATE TABLE sl_risk_record (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',

    risk_record_id VARCHAR(64) NOT NULL COMMENT '风险记录业务ID',

    link_id BIGINT DEFAULT NULL COMMENT '关联短链接ID',
    user_id BIGINT NOT NULL COMMENT '发起用户ID',

    original_url_hash VARCHAR(128) NOT NULL COMMENT 'URL摘要',

    risk_level VARCHAR(16) NOT NULL COMMENT 'LOW/MEDIUM/HIGH',

    risk_score DECIMAL(6,4) DEFAULT NULL COMMENT '可选风险分值',

    risk_source VARCHAR(16) NOT NULL
        COMMENT 'RULE/AI/MANUAL',

    reason VARCHAR(1024) DEFAULT NULL COMMENT '风险原因',
    evidence JSON DEFAULT NULL COMMENT '结构化风险证据',

    review_status VARCHAR(16) NOT NULL DEFAULT 'PENDING'
        COMMENT 'PENDING/APPROVED/REJECTED/BLOCKED',

    reviewer_id BIGINT DEFAULT NULL COMMENT '复核管理员ID',
    review_comment VARCHAR(1024) DEFAULT NULL COMMENT '复核意见',
    reviewed_at DATETIME(3) DEFAULT NULL COMMENT '复核时间',

    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),

    PRIMARY KEY (id),

    UNIQUE KEY uk_risk_record_id (risk_record_id),

    KEY idx_link_created (link_id, created_at),
    KEY idx_user_created (user_id, created_at),
    KEY idx_review_status_created (review_status, created_at),
    KEY idx_risk_level_created (risk_level, created_at)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='短链接风险记录表';

-- ---------------------------------------------------------------- sl_link_audit_log
CREATE TABLE sl_link_audit_log (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',

    operator_id BIGINT NOT NULL COMMENT '操作人ID',
    link_id BIGINT DEFAULT NULL COMMENT '短链接ID',

    operation_type VARCHAR(64) NOT NULL COMMENT '操作类型',

    before_data JSON DEFAULT NULL COMMENT '变更前数据',
    after_data JSON DEFAULT NULL COMMENT '变更后数据',

    result VARCHAR(16) NOT NULL COMMENT 'SUCCESS/FAILURE',

    trace_id VARCHAR(64) DEFAULT NULL COMMENT 'TraceId',

    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    PRIMARY KEY (id),

    KEY idx_link_time (link_id, created_at),
    KEY idx_operator_time (operator_id, created_at),
    KEY idx_operation_time (operation_type, created_at)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='短链接操作审计表';

-- ---------------------------------------------------------------- sl_outbox_event
CREATE TABLE sl_outbox_event (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',

    event_id VARCHAR(64) NOT NULL COMMENT '事件唯一ID',

    aggregate_type VARCHAR(64) NOT NULL COMMENT '聚合类型',
    aggregate_id BIGINT NOT NULL COMMENT '聚合ID',

    event_type VARCHAR(64) NOT NULL COMMENT '事件类型',

    payload JSON NOT NULL COMMENT '事件载荷',

    status VARCHAR(16) NOT NULL DEFAULT 'PENDING'
        COMMENT 'PENDING/PUBLISHED/FAILED',

    retry_count INT NOT NULL DEFAULT 0 COMMENT '重试次数',

    next_retry_at DATETIME(3) DEFAULT NULL COMMENT '下次重试时间',

    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    published_at DATETIME(3) DEFAULT NULL COMMENT '发布时间',

    PRIMARY KEY (id),

    UNIQUE KEY uk_event_id (event_id),

    KEY idx_status_retry (status, next_retry_at, id),
    KEY idx_aggregate (aggregate_type, aggregate_id, created_at)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='Outbox可靠事件表';

