-- ============================================================================
-- AI ShortLink Platform · 逻辑库 shortlink_ai 初始化脚本
-- 依据：DB-AISLP-001 V1.0.0-FROZEN（第九章），本文件由文档 DDL 逐字抽取生成
-- 表数量：5 张；字符集 utf8mb4；短码列使用 utf8mb4_0900_bin
-- 执行方：Flyway（ai-service 独立 datasource），禁止手工改历史脚本
-- ============================================================================
SET NAMES utf8mb4;
-- 显式选中本库：Flyway 与 docker-entrypoint-initdb.d 两种执行方式都必须可用
USE shortlink_ai;

-- ---------------------------------------------------------------- ai_conversation
CREATE TABLE ai_conversation (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',

    conversation_id VARCHAR(64) NOT NULL COMMENT '会话业务ID',
    user_id BIGINT NOT NULL COMMENT '会话所属用户ID',

    title VARCHAR(128) DEFAULT NULL COMMENT '会话标题',

    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE'
        COMMENT 'ACTIVE/ARCHIVED',

    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),

    PRIMARY KEY (id),

    UNIQUE KEY uk_conversation_id (conversation_id),

    KEY idx_user_updated (user_id, updated_at, id)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='AI会话表';

-- ---------------------------------------------------------------- ai_message
CREATE TABLE ai_message (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',

    message_id VARCHAR(64) NOT NULL COMMENT '消息业务ID',

    conversation_id VARCHAR(64) NOT NULL COMMENT '会话业务ID',

    role VARCHAR(16) NOT NULL
        COMMENT 'SYSTEM/USER/ASSISTANT/TOOL',

    content MEDIUMTEXT DEFAULT NULL COMMENT '消息内容',

    content_type VARCHAR(16) NOT NULL DEFAULT 'TEXT'
        COMMENT 'TEXT/TOOL_CALL/LINK_SUGGESTION',

    structured_content JSON DEFAULT NULL COMMENT '结构化内容（创建建议等）',

    suggestion_id VARCHAR(64) DEFAULT NULL COMMENT '关联创建建议ID',

    tool_name VARCHAR(128) DEFAULT NULL COMMENT '工具名称',
    tool_call_id VARCHAR(128) DEFAULT NULL COMMENT '工具调用ID',

    token_count INT NOT NULL DEFAULT 0 COMMENT 'Token数量',

    sequence_no BIGINT NOT NULL COMMENT '会话内消息序号',

    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    PRIMARY KEY (id),

    UNIQUE KEY uk_message_id (message_id),

    UNIQUE KEY uk_conversation_sequence (
        conversation_id,
        sequence_no
    ),

    KEY idx_conversation_time (
        conversation_id,
        created_at
    ),

    KEY idx_suggestion_id (suggestion_id)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='AI会话消息表';

-- ---------------------------------------------------------------- ai_request_log
CREATE TABLE ai_request_log (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',

    request_id VARCHAR(64) NOT NULL COMMENT 'AI请求ID',

    user_id BIGINT NOT NULL COMMENT '用户ID',
    conversation_id VARCHAR(64) DEFAULT NULL COMMENT '会话ID',
    suggestion_id VARCHAR(64) DEFAULT NULL COMMENT '关联创建建议ID',

    call_type VARCHAR(32) NOT NULL COMMENT 'MODEL/TOOL',

    provider VARCHAR(64) DEFAULT NULL COMMENT '模型供应商',
    model_name VARCHAR(128) DEFAULT NULL COMMENT '模型名称',

    tool_name VARCHAR(128) DEFAULT NULL COMMENT '工具名称',

    status VARCHAR(16) NOT NULL COMMENT 'SUCCESS/FAILURE',

    duration_ms BIGINT DEFAULT NULL COMMENT '调用耗时',

    error_code VARCHAR(64) DEFAULT NULL COMMENT '错误码',
    error_message VARCHAR(1024) DEFAULT NULL COMMENT '脱敏错误信息',

    trace_id VARCHAR(64) DEFAULT NULL COMMENT 'TraceId',

    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    PRIMARY KEY (id),

    UNIQUE KEY uk_request_id (request_id),

    KEY idx_user_time (user_id, created_at),
    KEY idx_conversation_time (conversation_id, created_at),
    KEY idx_call_type_status (call_type, status, created_at),
    KEY idx_suggestion_id (suggestion_id)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='AI模型与工具调用日志';

-- ---------------------------------------------------------------- ai_token_usage
CREATE TABLE ai_token_usage (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',

    call_id VARCHAR(64) NOT NULL COMMENT '模型调用ID',
    request_id VARCHAR(64) NOT NULL COMMENT '所属AI请求ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',

    provider VARCHAR(64) NOT NULL COMMENT '模型供应商',
    model_name VARCHAR(128) NOT NULL COMMENT '模型名称',

    prompt_tokens BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '输入Token',
    completion_tokens BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '输出Token',
    total_tokens BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '总Token',

    estimated_cost DECIMAL(18,8) NOT NULL DEFAULT 0 COMMENT '估算费用',
    currency VARCHAR(8) NOT NULL DEFAULT 'USD' COMMENT '币种',

    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    PRIMARY KEY (id),

    UNIQUE KEY uk_call_id (call_id),

    KEY idx_request_id (request_id),
    KEY idx_user_time (user_id, created_at),
    KEY idx_model_time (provider, model_name, created_at)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='AI Token用量与费用记录';

-- ---------------------------------------------------------------- ai_report
CREATE TABLE ai_report (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',

    report_id VARCHAR(64) NOT NULL COMMENT '报告业务ID',

    user_id BIGINT NOT NULL COMMENT '报告所属用户ID',

    report_type VARCHAR(32) NOT NULL COMMENT '报告类型',

    title VARCHAR(128) NOT NULL COMMENT '报告标题',

    period_start DATETIME(3) DEFAULT NULL COMMENT '统计开始时间',
    period_end DATETIME(3) DEFAULT NULL COMMENT '统计结束时间',

    source_data JSON DEFAULT NULL COMMENT 'Analytics返回的统计快照',

    content MEDIUMTEXT DEFAULT NULL COMMENT 'AI报告正文',

    status VARCHAR(16) NOT NULL DEFAULT 'GENERATING'
        COMMENT 'GENERATING/SUCCESS/FAILED',

    model_name VARCHAR(128) DEFAULT NULL COMMENT '生成模型',

    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),

    PRIMARY KEY (id),

    UNIQUE KEY uk_report_id (report_id),

    KEY idx_user_created (user_id, created_at),
    KEY idx_user_type_created (user_id, report_type, created_at)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='AI运营报告表';

