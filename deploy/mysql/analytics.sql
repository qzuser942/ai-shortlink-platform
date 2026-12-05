-- ============================================================================
-- AI ShortLink Platform · 逻辑库 shortlink_analytics 初始化脚本
-- 依据：DB-AISLP-001 V1.0.0-FROZEN（第八章），本文件由文档 DDL 逐字抽取生成
-- 表数量：5 张；字符集 utf8mb4；短码列使用 utf8mb4_0900_bin
-- 执行方：Flyway（analytics-service 独立 datasource），禁止手工改历史脚本
-- ============================================================================
SET NAMES utf8mb4;
-- 显式选中本库：Flyway 与 docker-entrypoint-initdb.d 两种执行方式都必须可用
USE shortlink_analytics;

-- ---------------------------------------------------------------- sl_visit_event
CREATE TABLE sl_visit_event (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',

    event_id VARCHAR(64) NOT NULL COMMENT '访问事件唯一ID',

    link_id BIGINT NOT NULL COMMENT '短链接ID',
    owner_user_id BIGINT NOT NULL COMMENT '事件发生时的链接所有者',

    event_time DATETIME(3) NOT NULL COMMENT '访问发生时间',

    visitor_hash VARCHAR(128) DEFAULT NULL COMMENT '匿名访客标识',
    ip_hash VARCHAR(128) DEFAULT NULL COMMENT '匿名IP标识',

    referer VARCHAR(1024) DEFAULT NULL COMMENT '来源地址',
    source_type VARCHAR(32) DEFAULT NULL COMMENT '来源分类',

    device_type VARCHAR(32) DEFAULT NULL COMMENT '设备类型',
    browser VARCHAR(64) DEFAULT NULL COMMENT '浏览器',
    os VARCHAR(64) DEFAULT NULL COMMENT '操作系统',

    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    PRIMARY KEY (id),

    UNIQUE KEY uk_event_id (event_id),

    KEY idx_link_time (link_id, event_time),
    KEY idx_owner_time (owner_user_id, event_time),
    KEY idx_event_time (event_time)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='访问事件明细表';

-- ---------------------------------------------------------------- sl_visit_pv_daily
CREATE TABLE sl_visit_pv_daily (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',

    link_id BIGINT NOT NULL COMMENT '短链接ID',
    owner_user_id BIGINT NOT NULL COMMENT '链接所有者ID',

    stat_date DATE NOT NULL COMMENT '统计日期',

    pv BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '页面访问量',

    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),

    PRIMARY KEY (id),

    UNIQUE KEY uk_link_date (link_id, stat_date),

    KEY idx_owner_date (owner_user_id, stat_date)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='短链接每日PV统计表';

-- ---------------------------------------------------------------- sl_visit_uv_daily
CREATE TABLE sl_visit_uv_daily (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',

    link_id BIGINT NOT NULL COMMENT '短链接ID',
    stat_date DATE NOT NULL COMMENT '统计日期',

    visitor_hash VARCHAR(128) NOT NULL COMMENT '匿名访客标识',

    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    PRIMARY KEY (id),

    UNIQUE KEY uk_link_date_visitor (
        link_id,
        stat_date,
        visitor_hash
    ),

    KEY idx_stat_date (stat_date)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='短链接每日UV去重表';

-- ---------------------------------------------------------------- sl_visit_source_daily
CREATE TABLE sl_visit_source_daily (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',

    link_id BIGINT NOT NULL COMMENT '短链接ID',
    owner_user_id BIGINT NOT NULL COMMENT '链接所有者ID',

    stat_date DATE NOT NULL COMMENT '统计日期',

    source_type VARCHAR(32) NOT NULL COMMENT '来源分类',
    source_domain VARCHAR(255) NOT NULL DEFAULT '' COMMENT '来源域名',

    pv BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '来源PV',
    uv BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '来源UV',

    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),

    PRIMARY KEY (id),

    UNIQUE KEY uk_link_date_source (
        link_id,
        stat_date,
        source_type,
        source_domain
    ),

    KEY idx_owner_date (owner_user_id, stat_date)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='短链接每日来源统计表';

-- ---------------------------------------------------------------- sl_visit_device_daily
CREATE TABLE sl_visit_device_daily (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',

    link_id BIGINT NOT NULL COMMENT '短链接ID',
    owner_user_id BIGINT NOT NULL COMMENT '链接所有者ID',

    stat_date DATE NOT NULL COMMENT '统计日期',

    device_type VARCHAR(32) NOT NULL COMMENT '设备类型',
    browser VARCHAR(64) NOT NULL DEFAULT '' COMMENT '浏览器',
    os VARCHAR(64) NOT NULL DEFAULT '' COMMENT '操作系统',

    pv BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '设备PV',
    uv BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '设备UV',

    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),

    PRIMARY KEY (id),

    UNIQUE KEY uk_link_date_device (
        link_id,
        stat_date,
        device_type,
        browser,
        os
    ),

    KEY idx_owner_date (owner_user_id, stat_date)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='短链接每日设备统计表';

