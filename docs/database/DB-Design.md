DB Design V1.0.0-FROZEN · 基于 SRS-AISLP-001 V1.0.0-FROZEN、SAD-AISLP-001 V1.0.0-FROZEN、DDD-AISLP-001 V1.0.0-FROZEN

**设计定位：** 将 SRS 的业务需求、SAD 的微服务与数据所有权边界、DDD 的限界上下文与聚合模型，转化为可直接实施的 MySQL 数据库结构、字段定义、索引、约束、事务和初始化脚本规范。

**核心原则：SRS 决定存什么业务事实，SAD 决定数据归哪个服务，DDD 决定数据如何映射领域模型，DB Design 决定如何持久化。**

> **冻结声明：** 本 DB Design 已完成与 SRS、SAD、DDD、API Design、TD 的交叉校验，状态为**已冻结（FROZEN）**，冻结日期 2026-12-05。第十九章列出的 13 项"必须冻结事项"已全部关闭。**本文件是全部物理表名、字段名、类型、索引与约束的唯一权威来源**；其余五份文档如与本文件冲突，以本文件为准（已在各文档中同步修正）。

# **第一章：文档概述**
## **1.1 文档基本信息**
| 文档属性 | 内容 |
| --- | --- |
| 项目名称 | AI ShortLink Platform |
| 项目代号 | AI-SLP |
| 文档名称 | 企业级数据库详细设计说明书 |
| 文档编号 | DB-AISLP-001 |
| 文档版本 | V1.0.0-FROZEN |
| 关联需求文档 | SRS-AISLP-001 V1.0.0-FROZEN |
| 关联架构文档 | SAD-AISLP-001 V1.0.0-FROZEN |
| 关联领域文档 | DDD-AISLP-001 V1.0.0-FROZEN |
| 关联接口文档 | API-AISLP-001 V1.0.0-FROZEN |
| 关联技术文档 | TD-AISLP-001 V1.0.0-FROZEN |
| 数据库 | MySQL 8.x |
| 缓存 | Redis |
| 消息队列 | RabbitMQ |
| ORM | MyBatis-Plus |
| 字符集 | utf8mb4 |
| 存储引擎 | InnoDB |
| 文档状态 | 已冻结（FROZEN）· 冻结日期 2026-12-05 |
| 设计范围 | V1.0 业务数据库、索引、约束、事务、数据访问边界 |


## **1.2 设计目标**
本说明书需要解决以下问题：

1. 每个微服务究竟拥有哪些数据库和数据表？
2. DDD 中的聚合根、实体、值对象如何映射到数据库？
3. 每张表有哪些字段、字段类型、默认值和约束？
4. 如何保证用户名、邮箱、短码、事件 ID 等唯一性？
5. 如何支持短链接创建、修改、删除、封禁和跳转？
6. 如何支持 PV、UV、来源、设备和趋势统计？
7. 如何保存 AI 会话、消息、模型调用、Token 使用量和报告？
8. 如何落实 Outbox、RabbitMQ 和消费者幂等？
9. 如何通过索引支持实际业务查询？
10. 如何避免跨服务 JOIN、跨库外键和数据所有权混乱？
11. 如何处理数据保留、备份、恢复和后续演进？

## **1.3 上游文档约束**
| 上游文档 | 对 DB Design 的约束 |
| --- | --- |
| SRS | 业务字段、业务规则、功能范围、统计口径 |
| SAD | 微服务数量、数据库归属、技术选型、缓存和消息机制 |
| DDD | 限界上下文、聚合根、实体、值对象、事务边界 |


本设计严格沿用 SAD 的部署架构：

<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796440816138-0e38f77d-21a6-4115-84c3-242550eb5cec.png)

**1 个 Gateway + 5 个业务微服务**

**User Service**

shortlink_user

**Link Service**

shortlink_link

**Redirect Service**

无独立业务数据库

**Analytics Service**

shortlink_analytics

**AI Service**

shortlink_ai

Gateway 不持有业务数据库；Redirect Service 使用 Redis 缓存并通过 Link Service 回源。

## **1.4 数据库设计范围与非目标**
本次纳入：

+ 用户、角色、权限、用户角色关系、角色权限关系。
+ Refresh Token 持久化状态。
+ 短链接、标签、标签关联、分组字段。
+ 短链接风险记录。
+ 短链接操作审计。
+ Outbox 事件。
+ 访问事件、PV、UV、来源和设备统计。
+ AI 会话、消息、模型调用日志、Token 使用量、AI 报告。
+ 各服务必要的唯一约束、索引和数据生命周期设计。

本次不新增：

+ ShortCode Service。
+ Risk Service。
+ Report Service。
+ Audit Service。
+ 独立统计计算微服务。
+ Kafka、Elasticsearch、ClickHouse、Milvus。
+ Seata、Kubernetes、分布式数据库。

这些能力均由现有五个业务微服务内部承担。

## **1.5 上游文档可用性说明**
**本版已解决上游可用性问题。** 早期版本编制时未能读取 SRS 原始正文，只能以 SAD、DDD 中引用的业务约束为依据，因而在第十九章留下 13 项"待确认"事项。

本轮六文档交叉校验中，SRS 全文已完整可读并逐条核对，SRS 中的业务规则（短码长度、自定义短码、URL 长度上限、UV 口径、来源/设备分类、跳转状态码、接口清单、数据模型）均已与本文件逐项比对完毕。**第十九章的 13 项待确认事项全部给出冻结结论，本文件不再包含任何"待确认"项。**

# **第二章：数据库总体架构设计**
## **2.1 数据库实例与逻辑库**
V1.0 使用一个 MySQL 8.x 实例承载四个独立逻辑数据库。

| 逻辑数据库 | 所属服务 | 数据库账号 | 数据访问范围 |
| --- | --- | --- | --- |
| shortlink_user | User Service | user_db_user | 仅用户库 |
| shortlink_link | Link Service | link_db_user | 仅链接库 |
| shortlink_analytics | Analytics Service | analytics_db_user | 仅统计库 |
| shortlink_ai | AI Service | ai_db_user | 仅 AI 库 |


生产环境中可以进一步拆分 MySQL 实例，但不是 V1.0 的必要条件。

## **2.2 数据所有权总表**
| 数据类别 | 权威服务 | 逻辑数据库 |
| --- | --- | --- |
| 用户身份 | User | shortlink_user |
| 用户角色与权限 | User | shortlink_user |
| Refresh Token | User | shortlink_user |
| 用户认证审计 | User | shortlink_user |
| 短链接 | Link | shortlink_link |
| 短码 | Link | shortlink_link |
| 标签与标签关联 | Link | shortlink_link |
| 分组名称 | Link | shortlink_link |
| 风险记录 | Link（已冻结，SAD 4.1.4 路由已对齐） | shortlink_link |
| 短链接操作审计 | Link | shortlink_link |
| 缓存失效 Outbox | Link | shortlink_link |
| 访问事件 | Analytics | shortlink_analytics |
| PV、UV | Analytics | shortlink_analytics |
| 来源统计 | Analytics | shortlink_analytics |
| 设备统计 | Analytics | shortlink_analytics |
| AI 会话 | AI | shortlink_ai |
| AI 消息 | AI | shortlink_ai |
| AI 调用日志 | AI | shortlink_ai |
| Token 使用量 | AI | shortlink_ai |
| AI 报告 | AI | shortlink_ai |


**Redirect Service 不拥有短链接权威数据。AI Service 不拥有短链接和统计数据。**

## **2.3 数据库边界图**
<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796440778772-8c03ef11-b36d-40b7-9b89-2b0f7c2ac27e.png)

flowchart TB

    subgraph MYSQL["MySQL 8.x"]

        subgraph U["shortlink_user"]

            U1["sys_user"]

            U2["sys_role / sys_permission"]

            U3["sys_user_role / sys_role_permission"]

            U4["sys_refresh_token"]

            U5["sys_audit_log"]

        end



        subgraph L["shortlink_link"]

            L1["sl_link"]

            L2["sl_link_tag / sl_link_tag_relation"]

            L3["sl_risk_record"]

            L4["sl_link_audit_log"]

            L5["sl_outbox_event"]

        end



        subgraph A["shortlink_analytics"]

            A1["sl_visit_event"]

            A2["sl_visit_pv_daily"]

            A3["sl_visit_uv_daily"]

            A4["sl_visit_source_daily"]

            A5["sl_visit_device_daily"]

        end



        subgraph AI["shortlink_ai"]

            AI1["ai_conversation"]

            AI2["ai_message"]

            AI3["ai_request_log"]

            AI4["ai_token_usage"]

            AI5["ai_report"]

        end

    end



    R["Redirect Service"] -->|"Redis 缓存 / Link API 回源"| L1

    R -->|"访问事件"| A1

    AI1 -.->|"业务 API 查询"| L1

    AI1 -.->|"统计 API 查询"| A1

图中的虚线代表服务 API 或消息交互，不代表数据库直接访问。

## **2.4 数据库命名规范**
| 对象 | 规范 | 示例 |
| --- | --- | --- |
| 数据库 | `shortlink_业务` | shortlink_link |
| 表名 | 小写 + 下划线 | sl_link |
| 主键 | `id` | id |
| 外键逻辑字段 | `xxx_id` | user_id |
| 唯一索引 | `uk_字段` | uk_short_code |
| 普通索引 | `idx_字段` | idx_user_created |
| 创建时间 | `created_at` | DATETIME(3) |
| 更新时间 | `updated_at` | DATETIME(3) |
| 逻辑删除 | `deleted` | TINYINT |
| 乐观锁 | `version` | INT |
| 状态 | `status` | VARCHAR / TINYINT |


## **2.5 通用字段规范**
建议业务主表统一包含：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 数据库主键 |
| created_at | DATETIME(3) | 创建时间 |
| updated_at | DATETIME(3) | 更新时间 |


根据业务需要选择：

+ `deleted`：软删除标记。
+ `version`：乐观锁版本。
+ `created_by`：操作人 ID。
+ `updated_by`：最后修改人 ID。

并非每张表都必须机械添加全部字段。

## **2.6 类型与精度规范**
| 业务数据 | 推荐类型 | 原因 |
| --- | --- | --- |
| 主键 | BIGINT | 统一 ID 空间 |
| 用户 ID | BIGINT | 跨服务身份引用 |
| 状态 | VARCHAR(16) | 可读、可演进 |
| 短码 | VARCHAR(16) | 兼容当前 7 位和后续规则 |
| URL | VARCHAR(2048) | 满足 DDD URL 长度约束 |
| 时间 | DATETIME(3) | 毫秒精度 |
| 日期 | DATE | 统计日 |
| PV / UV | BIGINT UNSIGNED | 计数值 |
| Token 数量 | BIGINT UNSIGNED | 累计量 |
| 费用 | DECIMAL(18,8) | 避免浮点误差 |
| 事件内容 | JSON | 结构化事件载荷 |
| AI 消息 | MEDIUMTEXT | 支持较长消息 |


统一约定：数据库时间存 UTC，应用层使用 `Instant`，展示时根据用户时区转换。

# **第三章：数据模型与领域模型映射**
## **3.1 User Service 映射**
| 数据表 | 领域模型 | 类型 | 说明 |
| --- | --- | --- | --- |
| sys_user | User | 聚合根 | 用户身份和账号状态 |
| sys_role | Role | 聚合根 | 角色定义 |
| sys_permission | Permission | 聚合根 | 权限定义 |
| sys_user_role | User-Role | 关联实体 | 用户角色关系 |
| sys_role_permission | Role-Permission | 关联实体 | 角色权限关系 |
| sys_refresh_token | RefreshToken | 认证模型 | Token 轮换和撤销 |
| sys_audit_log | Authentication Audit | 审计记录 | 认证安全操作 |


## **3.2 Link Service 映射**
| 数据表 | 领域模型 | 类型 | 说明 |
| --- | --- | --- | --- |
| sl_link | Link | 聚合根 | 短链接核心数据 |
| sl_link_tag | Tag | 聚合根 | 用户标签 |
| sl_link_tag_relation | Link-Tag | 关联实体 | 标签与链接关系 |
| sl_risk_record | RiskRecord | 聚合根/业务记录 | 风险检测和复核 |
| sl_link_audit_log | OperationLog | 审计记录 | 短链接操作审计 |
| sl_outbox_event | Outbox | 基础设施模型 | 可靠发布集成事件 |


## **3.3 Redirect Service 映射**
Redirect Service 不创建独立 MySQL 业务表。

| 领域模型 | 存储位置 | 说明 |
| --- | --- | --- |
| RedirectEntry | Redis | 短链接跳转查询缓存 |
| RedirectDecision | 内存对象 | 当前请求的跳转决策 |
| VisitEvent | RabbitMQ 消息 | 交由 Analytics 持久化 |
| CacheInvalidationEvent | RabbitMQ 消息 | 缓存失效通知 |


## **3.4 Analytics Service 映射**
| 数据表 | 领域模型 | 类型 |
| --- | --- | --- |
| sl_visit_event | VisitEvent | 事件记录 |
| sl_visit_pv_daily | DailyStats | 聚合统计 |
| sl_visit_uv_daily | VisitorIdentity / UV | 去重记录 |
| sl_visit_source_daily | SourceStats | 聚合统计 |
| sl_visit_device_daily | DeviceStats | 聚合统计 |


## **3.5 AI Service 映射**
| 数据表 | 领域模型 | 类型 |
| --- | --- | --- |
| ai_conversation | Conversation | 聚合根 |
| ai_message | Message | 会话内部实体 |
| ai_request_log | AIRequest | 调用记录 |
| ai_token_usage | TokenUsage | 用量记录 |
| ai_report | AIReport | 聚合根 |


**注意：** RiskAssessment 是 AI 分析结果，不代表 AI 可以直接持有 Link 的风险权威状态。AI 生成的风险建议由 Link Service 接收、复核并持久化为权威 RiskRecord。

# **第四章：User Service 数据库详细设计**
数据库：`shortlink_user`

User Service 是用户身份、角色权限和认证状态的唯一权威服务。

## **4.1 数据表清单**
| 序号 | 表名 | 核心职责 | 对应领域模型 |
| --- | --- | --- | --- |
| 1 | sys_user | 用户信息 | User |
| 2 | sys_role | 角色定义 | Role |
| 3 | sys_permission | 权限定义 | Permission |
| 4 | sys_user_role | 用户角色关系 | User-Role |
| 5 | sys_role_permission | 角色权限关系 | Role-Permission |
| 6 | sys_refresh_token | Refresh Token 持久化状态 | RefreshToken |
| 7 | sys_audit_log | 用户认证与安全审计 | Authentication Audit |


## **4.2 sys_user：用户表**
### **4.2.1 领域映射**
对应 DDD 的 `User Aggregate`。

核心职责：

+ 保存用户身份信息。
+ 保存用户名、邮箱和密码哈希。
+ 保存账号状态。
+ 支持用户资料修改。
+ 支持密码修改。
+ 支持管理员禁用、启用用户。
+ 支持用户逻辑删除。

### **4.2.2 字段设计**
| 字段 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | 是 | 自增 | 用户 ID |
| username | VARCHAR(32) | 是 | — | 用户名，4～32 字符 |
| email | VARCHAR(128) | 是 | — | 邮箱 |
| password_hash | VARCHAR(255) | 是 | — | BCrypt 密码哈希 |
| nickname | VARCHAR(64) | 否 | NULL | 昵称 |
| avatar_url | VARCHAR(512) | 否 | NULL | 头像地址 |
| status | VARCHAR(16) | 是 | NORMAL | 用户状态 |
| deleted | TINYINT | 是 | 0 | 逻辑删除 |
| created_at | DATETIME(3) | 是 | — | 创建时间 |
| updated_at | DATETIME(3) | 是 | — | 更新时间 |


用户状态：

| 状态 | 含义 |
| --- | --- |
| NORMAL | 正常 |
| DISABLED | 禁用 |
| DELETED | 已删除 |


密码规则：

+ 数据库只存储密码哈希。
+ 不存储明文密码。
+ 密码长度和复杂度由 SRS 规则及应用层校验执行。
+ 密码哈希算法按 SAD 使用 BCrypt。

### **4.2.3 索引设计**
| 索引 | 字段 | 类型 | 用途 |
| --- | --- | --- | --- |
| PRIMARY | id | 主键 | 用户查询 |
| uk_username | username | 唯一 | 用户名唯一 |
| uk_email | email | 唯一 | 邮箱唯一 |
| idx_status_created | status, created_at | 普通 | 管理员按状态筛选用户 |


用户名、邮箱唯一性必须由数据库约束保证，不能只依赖 Java 查询判断。

### **4.2.4 DDL**
```plain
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
```

**唯一性与逻辑删除说明：**

本设计选择用户名、邮箱在用户生命周期内保留唯一性。用户逻辑删除后，不允许新用户直接复用原用户名或邮箱，除非后续 SRS 明确增加账号回收规则。

## **4.3 sys_role：角色表**
对应 DDD 的 `Role Aggregate`。

V1.0 初始角色：

+ ROLE_USER
+ ROLE_ADMIN

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| role_code | VARCHAR(64) | 角色编码 |
| role_name | VARCHAR(64) | 角色名称 |
| description | VARCHAR(255) | 角色描述 |
| created_at | DATETIME(3) | 创建时间 |
| updated_at | DATETIME(3) | 更新时间 |


```plain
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
```

## **4.4 sys_permission：权限表**
对应 DDD 的 `Permission Aggregate`。

初始权限编码以 DDD/SRS 已列出的权限为准：

```plain
user:profile:read
user:profile:update

shortlink:create
shortlink:read
shortlink:update
shortlink:delete
shortlink:enable
shortlink:disable

analytics:read

ai:chat
ai:analyze

admin:user:manage
admin:shortlink:manage
admin:risk:manage
admin:system:manage
```

```plain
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
```

## **4.5 sys_user_role：用户角色关联表**
用户和角色是多对多关系。

```plain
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
```

设计说明：

+ 一个用户可以拥有多个角色。
+ 一个角色可以分配给多个用户。
+ `uk_user_role` 防止重复授权。
+ 外键只存在于 User Service 自己的数据库内部。

## **4.6 sys_role_permission：角色权限关联表**
```plain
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
```

## **4.7 sys_refresh_token：Refresh Token 表**
对应 DDD 的 `RefreshToken` 认证模型。

### **4.7.1 字段设计**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| token_id | VARCHAR(64) | Token 唯一标识 |
| user_id | BIGINT | 用户 ID |
| token_hash | VARCHAR(255) | Token 哈希，不存明文 |
| expires_at | DATETIME(3) | 过期时间 |
| revoked | TINYINT | 是否撤销 |
| created_at | DATETIME(3) | 创建时间 |
| last_used_at | DATETIME(3) | 最后使用时间 |


### **4.7.2 DDL**
```plain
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
```

### **4.7.3 Redis 与 MySQL 的职责**
为保持 SAD 的 Redis 认证状态设计与 DDD 的 RefreshToken 持久化模型一致：

+ MySQL 保存 Refresh Token 的持久化记录、哈希、有效期和撤销状态。
+ Redis 可保存短期 Token 状态缓存和必要的撤销辅助信息。
+ Redis 不保存明文 Refresh Token。
+ Refresh Token 轮换必须保证旧 Token 不再有效。
+ MySQL 是持久化记录的权威来源。

Access Token 初始有效期 30 分钟，Refresh Token 初始有效期 7 天，均按 SAD 作为可配置初始值，而不是在代码中硬编码。

## **4.8 sys_audit_log：认证与安全审计表**
User Service 只记录自身领域内的认证、安全操作，不记录短链接或 AI 领域操作。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| user_id | BIGINT | 用户 ID，可空 |
| operation_type | VARCHAR(64) | 操作类型，冻结取值见 API Design 4.4（USER 域 9 项） |
| result | VARCHAR(16) | SUCCESS / FAILURE |
| source_ip_hash | VARCHAR(128) | 匿名化来源标识 |
| user_agent | VARCHAR(512) | 客户端信息，按需脱敏 |
| detail | JSON | 安全审计详情 |
| created_at | DATETIME(3) | 操作时间 |


```plain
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
```

审计数据不应保存密码、明文 Token、Authorization Header 等敏感信息。

## **4.9 User Service 初始化数据**
以下为 V1.0 初始角色与权限数据。角色 ID 不作为跨服务业务标识使用。

```plain
INSERT INTO sys_role (role_code, role_name, description)
VALUES
('ROLE_USER', '普通用户', '普通平台用户'),
('ROLE_ADMIN', '管理员', '平台管理员');

INSERT INTO sys_permission (permission_code, permission_name)
VALUES
('user:profile:read', '查看个人资料'),
('user:profile:update', '修改个人资料'),

('shortlink:create', '创建短链接'),
('shortlink:read', '查看短链接'),
('shortlink:update', '修改短链接'),
('shortlink:delete', '删除短链接'),
('shortlink:enable', '启用短链接'),
('shortlink:disable', '禁用短链接'),

('analytics:read', '查看统计数据'),

('ai:chat', 'AI 对话'),
('ai:analyze', 'AI 数据分析'),

('admin:user:manage', '用户管理'),
('admin:shortlink:manage', '短链接管理'),
('admin:risk:manage', '风险管理'),
('admin:system:manage', '系统管理');
```

角色权限关联应由初始化脚本根据权限编码查询 ID 后插入，避免硬编码数据库自增 ID。

**重要：** 新用户默认分配 `ROLE_USER` 必须由 User Service 注册用例在本地事务中完成，不能由前端传入角色，也不能依赖数据库默认角色字段。

# **第五章：Link Service 数据库详细设计**
数据库：`shortlink_link`

Link Service 是短链接核心业务的唯一权威数据源。

## **5.1 数据表清单**
| 序号 | 表名 | 核心职责 |
| --- | --- | --- |
| 1 | sl_link | 短链接主表 |
| 2 | sl_link_tag | 用户标签 |
| 3 | sl_link_tag_relation | 短链接与标签关联 |
| 4 | sl_risk_record | 风险检测和复核记录 |
| 5 | sl_link_audit_log | 短链接操作审计 |
| 6 | sl_outbox_event | 可靠事件发布 |


## **5.2 sl_link：短链接主表**
### **5.2.1 领域映射**
对应 DDD 的 `Link Aggregate`。

```plain
Link
 ├── linkId
 ├── shortCode
 ├── originalUrl
 ├── userId
 ├── title
 ├── description
 ├── groupName
 ├── status
 ├── expireAt
 ├── version
 └── deleted
```

**命名口径（必须遵守，避免同名异义）：**

| 位置 | 字段名 | 语义 |
| --- | --- | --- |
| `sl_link`（主表） | `user_id` | 短链接的**当前**所有者，随归属变更而更新 |
| `sl_visit_event` 及各统计表 | `owner_user_id` | **事件发生时刻**的所有者快照，用于统计隔离，写入后不变 |
| API DTO | `ownerUserId` | 对应 `owner_user_id`（统计/事件语境） |

`sl_link` 用 `user_id` 表示"现在归谁"，统计表用 `owner_user_id` 表示"当时归谁"。**两者不可互换列名**，也不允许在统计表中改为 `user_id`——否则所有者变更后历史统计会被错误迁移到新所有者名下。

### **5.2.2 字段设计**
| 字段 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | 是 | 自增 | 短链接 ID |
| user_id | BIGINT | 是 | — | 所属用户 ID |
| short_code | VARCHAR(16) | 是 | — | 短码，列级排序规则 `utf8mb4_0900_bin`（大小写敏感） |
| original_url | VARCHAR(2048) | 是 | — | 原始 URL |
| title | VARCHAR(128) | 否 | NULL | 标题 |
| description | VARCHAR(512) | 否 | NULL | 描述 |
| group_name | VARCHAR(64) | 否 | NULL | 分组名称 |
| status | VARCHAR(16) | 是 | ACTIVE | 业务状态 |
| expire_at | DATETIME(3) | 否 | NULL | 过期时间 |
| deleted | TINYINT | 是 | 0 | 逻辑删除 |
| version | INT | 是 | 0 | 乐观锁版本 |
| created_at | DATETIME(3) | 是 | 当前时间 | 创建时间 |
| updated_at | DATETIME(3) | 是 | 当前时间 | 更新时间 |


### **5.2.3 状态定义**
| 状态 | 说明 | 是否允许跳转 |
| --- | --- | --- |
| ACTIVE | 正常有效 | 是，但必须未过期 |
| DISABLED | 用户主动禁用 | 否 |
| EXPIRED | 已过期 | 否 |
| BLOCKED | 管理员封禁 | 否 |
| DELETED | 已删除 | 否 |


数据库中的 `status` 和 `deleted` 是持久化状态，应用层必须保证二者一致：

+ 删除操作将 `deleted = 1`，并将状态置为 `DELETED`。
+ 非删除状态下 `deleted = 0`。
+ 不允许仅通过修改 `deleted` 绕过聚合行为。

### **5.2.4 分组字段说明**
SRS 有 `groupName` 和分组筛选能力，DDD 当前将 `groupName` 作为 Link 的普通属性。

因此 V1.0：

+ 不创建独立 `sl_link_group` 表。
+ 不创建 Group 聚合。
+ 不实现分组级权限。
+ 分组筛选通过 `group_name` 字段实现。

若未来需要独立分组生命周期，应先修改 SRS 和 DDD。

### **5.2.5 DDL**
```plain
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
```

### **5.2.6 关键约束**
**短码唯一性**

```plain
UNIQUE KEY uk_short_code (short_code)
```

短码全局唯一，不能仅在同一用户范围内唯一。

**短码长度与字符规则（已冻结）**

+ 自动生成短码：固定 7 位 Base62（`SecureRandom`，冲突最多重试 5 次）。
+ 自定义短码：4–16 位 Base62，首字符必须为字母或数字，大小写敏感，禁用系统保留字。
+ 数据库字段 `VARCHAR(16)` 是存储容量上限，与应用层 4–16 位规则并存，二者不冲突。
+ 应用层必须执行自定义短码规则（`ShortCode` 值对象）。
+ 自定义短码与随机短码共用全局唯一索引 `uk_short_code`。

**短码列排序规则（必须）**

`short_code` 列必须使用 **`utf8mb4_0900_bin`**（大小写敏感）比较规则。原因：Base62 语义下 `abc123A` 与 `abc123a` 是两个不同短码；若沿用表默认的 `utf8mb4_0900_ai_ci`，唯一索引会把二者判为冲突，导致 62⁷ 的理论空间实际退化，创建冲突率异常升高，且随机短码重试次数显著增加。该规则已写入 5.2.5 DDL。

**URL 长度**

SRS/DDD 对原始 URL 的初始上限为 2048，因此数据库字段为 `VARCHAR(2048)`。API、值对象和数据库字段必须保持一致。

**过期判断**

不能只依赖定时任务更新状态。Redirect Service 每次做最终跳转判断时，仍需校验 `expire_at`。

### **5.2.7 查询场景与索引**
| 查询场景 | SQL 条件 | 使用索引 |
| --- | --- | --- |
| 短码查询（跳转 / 详情） | `short_code = ?` | `uk_short_code` |
| 用户短链接列表 | `user_id = ? AND deleted = 0 ORDER BY created_at DESC, id DESC` | `idx_user_created` |
| 用户状态筛选 | `user_id = ? AND status = ?` | `idx_user_status_created` |
| 用户分组筛选 | `user_id = ? AND group_name = ?` | `idx_user_group_created` |
| 到期任务扫描 | `expire_at <= ? AND status = 'ACTIVE'` | `idx_expire_at` |

### **5.3 sl_link_tag：用户标签表**
对应 DDD 的 `Tag Aggregate`（聚合根）。

标签属于创建它的用户；同一用户下标签名唯一，不同用户可重名。

| 字段 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | 是 | 自增 | 标签 ID |
| user_id | BIGINT | 是 | — | 标签所属用户 |
| tag_name | VARCHAR(32) | 是 | — | 标签名称 |
| created_at | DATETIME(3) | 是 | 当前时间 | 创建时间 |
| updated_at | DATETIME(3) | 是 | 当前时间 | 更新时间 |

```plain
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
```

### **5.4 sl_link_tag_relation：短链接与标签关联表**
| 字段 | 类型 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | 是 | 自增 | 主键 |
| link_id | BIGINT | 是 | — | 短链接 ID |
| tag_id | BIGINT | 是 | — | 标签 ID |
| created_at | DATETIME(3) | 是 | 当前时间 | 创建时间 |

```plain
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
```

**标签表的补写说明：** 原 DB Design 在 3.2 领域映射、5.1 表清单、12.2 ER 图中都列出了 `sl_link_tag` 与 `sl_link_tag_relation`，但**从未给出字段设计与 DDL**（章节编号从 5.2 直接跳到 6.2）。这会导致建库时缺两张表，而 API Design 的标签接口与 DDD 的 Tag 聚合都依赖它们。现补齐 5.3 / 5.4 两节。

**外键说明：** 两张表都在 `shortlink_link` 库内部，不涉及跨服务，因此允许物理外键；这与 21.3「不存在跨服务外键」不矛盾。

# **第六章：风险记录与审计设计**

## **6.1 风险记录的权威归属**

**RiskRecord 归 Link Service，AI 只提供 `RiskAssessment` 建议。**

职责划分：

| 能力 | 所属服务 |
| --- | --- |
| URL 风险辅助分析 | AI Service |
| 风险建议输出（不落权威数据） | AI Service |
| 最终风险决策 | Link Service |
| 风险记录持久化 | Link Service |
| 风险记录查询 | Link Service |
| 管理员风险复核 | Link Service |
| 短链接状态封禁 | Link Service |

**该归属已完成上游修订（原为"修订建议"）：** SAD 4.1.4 的路由表、4.3.8 的数据所有权表、21.1 的需求追踪矩阵均已修订为 Link Service；DDD 4.1/6.12/21.3 已同步。本节的归属即为冻结事实，不再是待确认建议。

## **6.2 sl_risk_record：风险记录表**
### **6.2.1 设计目标**
记录短链接创建过程中或后续治理中产生的风险分析与复核事实。

风险等级：

+ LOW
+ MEDIUM
+ HIGH

风险处理状态：

+ PENDING
+ APPROVED
+ REJECTED
+ BLOCKED

### **6.2.2 字段设计**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| risk_record_id | VARCHAR(64) | 风险记录业务 ID |
| link_id | BIGINT | 关联短链接 ID，可空 |
| user_id | BIGINT | 发起用户 ID |
| original_url_hash | VARCHAR(128) | URL 摘要，不必重复存完整 URL |
| risk_level | VARCHAR(16) | 风险等级 |
| risk_score | DECIMAL(6,4) | 可选风险分值 |
| risk_source | VARCHAR(16) | RULE / AI / MANUAL |
| reason | VARCHAR(1024) | 风险原因 |
| evidence | JSON | 结构化证据 |
| review_status | VARCHAR(16) | 复核状态 |
| reviewer_id | BIGINT | 复核管理员 |
| review_comment | VARCHAR(1024) | 复核意见 |
| reviewed_at | DATETIME(3) | 复核时间 |
| created_at | DATETIME(3) | 创建时间 |
| updated_at | DATETIME(3) | 更新时间 |


### **6.2.3 DDL**
```plain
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
```

### **6.2.4 重要约束**
1. 风险记录可以在短链接创建前产生，因此 `link_id` 允许为空。
2. URL 不需要在风险表中重复保存明文。
3. AI 风险结果必须标记来源为 AI。
4. AI 结果不能自动绕过 Link Service 的确定性业务规则。
5. 管理员复核必须记录操作人、复核结果和时间。
6. 风险记录不能直接修改短链接状态；必须由 Link Service 的应用服务执行 Link 聚合状态转换。

## **6.3 sl_link_audit_log：短链接操作审计表**
Link Service 只记录短链接领域操作：

+ 创建。
+ 修改。
+ 删除。
+ 启用。
+ 禁用。
+ 管理员封禁。
+ 解除封禁。
+ 风险复核。

### **6.3.1 字段设计**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| operator_id | BIGINT | 操作人 |
| link_id | BIGINT | 短链接 ID |
| operation_type | VARCHAR(64) | 操作类型，冻结取值见 API Design 4.4（LINK 域 8 项，`LINK_*` / `RISK_REVIEW`） |
| before_data | JSON | 变更前快照 |
| after_data | JSON | 变更后快照 |
| result | VARCHAR(16) | 操作结果 |
| trace_id | VARCHAR(64) | 链路追踪 ID |
| created_at | DATETIME(3) | 操作时间 |


### **6.3.2 DDL**
```plain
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
```

审计日志只追加，不允许普通业务流程修改历史审计记录。

## **6.4 OperationLog 的最终处理**
不创建跨服务共享的 `operation_log` 表。

各服务在自己的数据库内记录各自操作：

| 审计数据 | 所属表 | 所属服务 |
| --- | --- | --- |
| 用户登录、认证、密码变更 | sys_audit_log | User |
| 短链接创建、修改、删除、封禁 | sl_link_audit_log | Link |
| AI 会话、工具调用和模型调用 | ai_request_log / ai_message | AI |


这样解决 DDD 中 `operation_log` 归属不明确的问题：

+ 不引入 Audit Service。
+ 不允许多个服务写同一张数据库表。
+ 不把所有业务审计强行塞进 Link Service。
+ 每个服务拥有自己领域内审计事实的权威记录。

如果未来需要统一审计查询，可以通过已有服务的 API 聚合查询，或在既有服务中建设只读投影；不能直接跨库 JOIN。

# **第七章：Outbox 事件表设计**
## **7.1 设计目标**
Outbox 用于解决：

**业务数据库提交成功，但 RabbitMQ 消息发布失败的问题。**

Link Service 在修改短链接的同一事务中：

1. 更新 `sl_link`。
2. 插入 `sl_outbox_event`。
3. 提交本地事务。

后续由 Outbox Publisher 发布事件。

## **7.2 sl_outbox_event：Outbox 表**
### **7.2.1 字段设计**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| event_id | VARCHAR(64) | 事件唯一 ID |
| aggregate_type | VARCHAR(64) | 聚合类型 |
| aggregate_id | BIGINT | 聚合 ID |
| event_type | VARCHAR(64) | 事件类型 |
| payload | JSON | 事件载荷 |
| status | VARCHAR(16) | PENDING / PUBLISHED / FAILED |
| retry_count | INT | 重试次数 |
| next_retry_at | DATETIME(3) | 下次重试时间 |
| created_at | DATETIME(3) | 创建时间 |
| published_at | DATETIME(3) | 发布成功时间 |


### **7.2.2 DDL**
```plain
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
```

## **7.3 事件类型**
V1.0 至少需要：

| 事件类型 | 触发时机 | 消费方 |
| --- | --- | --- |
| LinkCreated | 创建短链接 | Redirect |
| LinkUpdated | 修改短链接 | Redirect |
| LinkDisabled | 用户禁用 | Redirect |
| LinkEnabled | 用户启用 | Redirect |
| LinkBlocked | 管理员封禁 | Redirect |
| LinkDeleted | 删除短链接 | Redirect |
| LinkExpired | 过期状态更新 | Redirect |


其中，所有会影响跳转缓存的事件都需要触发缓存失效。

## **7.4 事件载荷设计**
建议统一事件结构：

```plain
{
  "eventId": "01JEXAMPLEEVENTID",
  "eventType": "LinkUpdated",
  "aggregateType": "Link",
  "aggregateId": 10001,
  "aggregateVersion": 3,
  "occurredAt": "2026-12-05T10:00:00Z",
  "payload": {
    "linkId": 10001,
    "shortCode": "a8Kx92B",
    "userId": 1002,
    "status": "ACTIVE"
  }
}
```

注意：

+ `eventId` 必须全局唯一。
+ `aggregateVersion` 用于识别事件版本。
+ Redirect 不应该使用事件中的任意数据直接覆盖较新缓存。
+ 缓存失效优先采用删除 Key 的方式。
+ 事件载荷只传递消费者需要的最小字段。
+ 不传递密码、Token、敏感认证信息。

## **7.5 Outbox 发布流程**
<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796440723426-5bceea85-fc50-4654-9afd-dedf74c63ec7.png)

sequenceDiagram

    participant L as Link Application

    participant DB as Link MySQL

    participant P as Outbox Publisher

    participant MQ as RabbitMQ

    participant R as Redirect Service



    L->>DB: BEGIN

    L->>DB: UPDATE sl_link

    L->>DB: INSERT sl_outbox_event

    L->>DB: COMMIT



    P->>DB: 查询待发布事件

    DB-->>P: PENDING Events

    P->>MQ: Publish

    MQ-->>P: Publisher Confirm

    P->>DB: 标记 PUBLISHED



    MQ->>R: LinkChanged Event

    R->>R: 幂等删除缓存

Outbox 发布器不能在未收到 RabbitMQ Publisher Confirm 时就标记事件发布成功。

发布器需要：

+ 有界批量拉取。
+ 有限重试。
+ 指数退避。
+ 失败记录。
+ 告警。
+ 处理进程崩溃后重复发布。

**Outbox 保证业务记录与待发布事件在同一个本地事务中，不代表消息端到端 Exactly Once。**

# **第八章：Analytics Service 数据库详细设计**
数据库：`shortlink_analytics`

Analytics Service 是访问事件和统计数据的唯一权威服务。

## **8.1 数据表清单**
| 序号 | 表名 | 职责 |
| --- | --- | --- |
| 1 | sl_visit_event | 访问事件明细 |
| 2 | sl_visit_pv_daily | 每日 PV |
| 3 | sl_visit_uv_daily | 每日 UV 去重 |
| 4 | sl_visit_source_daily | 每日来源统计 |
| 5 | sl_visit_device_daily | 每日设备统计 |


V1.0 不引入独立统计计算服务，不引入 ClickHouse 等 OLAP 系统，先使用 MySQL 明细表与聚合表完成业务闭环。

## **8.2 sl_visit_event：访问事件表**
### **8.2.1 领域映射**
对应 DDD 的 `VisitEvent`。

事件由 Redirect Service 产生，通过 RabbitMQ 异步发送给 Analytics Service。

事件必须携带：

+ eventId。
+ linkId。
+ ownerUserId。
+ 短码或必要的访问标识。
+ eventTime。
+ 访问来源。
+ 设备信息。
+ 匿名访客标识。

`owner_user_id` 是事件发生时的归属快照，用于统计数据隔离，Analytics 不需要查询 User Service 或 Link Service 数据库。

### **8.2.2 字段设计**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 数据库主键 |
| event_id | VARCHAR(64) | 事件唯一 ID |
| link_id | BIGINT | 短链接 ID |
| owner_user_id | BIGINT | 链接所有者 ID |
| event_time | DATETIME(3) | 访问发生时间 |
| visitor_hash | VARCHAR(128) | 每日匿名访客标识 |
| ip_hash | VARCHAR(128) | 匿名化来源标识 |
| referer | VARCHAR(1024) | 来源地址 |
| source_type | VARCHAR(32) | 来源分类 |
| device_type | VARCHAR(32) | 设备类型 |
| browser | VARCHAR(64) | 浏览器 |
| os | VARCHAR(64) | 操作系统 |
| created_at | DATETIME(3) | 入库时间 |


### **8.2.3 DDL**
```plain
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
```

### **8.2.4 幂等处理**
`uk_event_id` 是访问事件幂等的最终数据库约束。

消费逻辑：

```plain
收到 RabbitMQ 消息
        │
        ▼
开始本地事务
        │
        ▼
插入 sl_visit_event
        │
        ├── 成功
        │     │
        │     ▼
        │   更新 PV
        │     │
        │     ▼
        │   更新 UV
        │     │
        │     ▼
        │   更新来源与设备统计
        │     │
        │     ▼
        │   COMMIT
        │     │
        │     ▼
        │   ACK
        │
        └── event_id 唯一冲突
                  │
                  ▼
             识别为重复消息
                  │
                  ▼
                 ACK
```

**访问事件明细、PV、UV、来源和设备聚合必须在同一个 Analytics 本地事务中完成。**

不能先提交访问明细，后续聚合失败却仍然 ACK，否则会造成统计不完整。

## **8.3 sl_visit_pv_daily：每日 PV 统计表**
### **8.3.1 领域映射**
对应 DDD 的 `DailyStats` 中 PV 统计部分。

统计维度：

+ link_id。
+ owner_user_id。
+ stat_date。

### **8.3.2 字段设计**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| link_id | BIGINT | 短链接 ID |
| owner_user_id | BIGINT | 链接所有者 |
| stat_date | DATE | 统计日期 |
| pv | BIGINT UNSIGNED | PV |
| created_at | DATETIME(3) | 创建时间 |
| updated_at | DATETIME(3) | 更新时间 |


### **8.3.3 DDL**
```plain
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
```

### **8.3.4 PV 更新**
每个成功写入的新访问事件，在同一事务中执行：

```plain
INSERT INTO sl_visit_pv_daily (
    link_id,
    owner_user_id,
    stat_date,
    pv
)
VALUES (
    #{linkId},
    #{ownerUserId},
    #{statDate},
    1
)
ON DUPLICATE KEY UPDATE
    pv = pv + 1,
    updated_at = CURRENT_TIMESTAMP(3);
```

由于事件明细先执行唯一插入，重复 eventId 不会再次执行 PV 累加。

## **8.4 sl_visit_uv_daily：每日 UV 去重表**
### **8.4.1 领域映射**
对应 DDD 的：

+ VisitorId。
+ VisitorIdentityPolicy。
+ UVCalculationPolicy。

UV 不等于真实自然人数，而是按约定匿名访客标识计算的去重访问量。

### **8.4.2 字段设计**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| link_id | BIGINT | 短链接 ID |
| stat_date | DATE | 统计日期 |
| visitor_hash | VARCHAR(128) | 每日匿名访客标识 |
| created_at | DATETIME(3) | 首次访问时间 |


### **8.4.3 DDL**
```plain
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
```

### **8.4.4 UV 计算流程**
```plain
收到新访问事件
      │
      ▼
计算 visitor_hash
      │
      ▼
INSERT UV 去重记录
      │
      ├── 插入成功
      │      │
      │      ▼
      │   UV + 1
      │
      └── 唯一键冲突
             │
             ▼
          UV 不变
```

推荐 SQL：

```plain
INSERT IGNORE INTO sl_visit_uv_daily (
    link_id,
    stat_date,
    visitor_hash
)
VALUES (
    #{linkId},
    #{statDate},
    #{visitorHash}
);
```

应用层通过受影响行数判断是否首次出现：

+ 插入 1 行：UV 增加 1。
+ 插入 0 行：重复访客，UV 不增加。

UV 增量更新必须与该插入处于同一事务中。

### **8.4.5 Visitor Hash 隐私规则（已冻结）**
**冻结算法：**

```plain
visitor_hash =
HMAC-SHA256(
    daily_secret,
    client_ip + "|" + user_agent
)
```

设计约束（全部为冻结项）：

1. 不将原始 IP 直接作为 UV 唯一标识。
2. **分析域**（`sl_visit_event` 及各统计表）不长期存储明文 IP，也不存储原始 User-Agent。
3. HMAC 密钥（`daily_secret`）不得写入 Git，通过环境变量或密钥管理注入。
4. 密钥每日轮换；轮换按自然日边界执行，保证同一自然日内口径稳定。
5. 每日去重标识与统计日期绑定（`stat_date` 参与唯一键）。
6. 跨自然日重新计数：同一访客次日重新计为 1 UV。
7. 去重维度为短链接（`link_id`），不是全平台合并去重。
8. `stat_date` 按 UTC+08:00（Asia/Shanghai）计算；`event_time` / `created_at` 仍存 UTC。

**第 2 条的例外（安全审计域）：** `sys_audit_log.user_agent` 用于登录设备与异常行为追溯，需要保留原始 UA，按 `app.retention.auth-audit-days` 保留并可按需截断。该例外仅适用于认证审计，不适用于任何访问统计表。

**关闭说明：** 原文本标为"待确认"（DB-004/DB-005、API-007、TD-BL-005）。经六文档校验，SRS 7.4.3 已给出与本节一致的冻结口径，故此处同步转为确定规则，不再是建议实现。

## **8.5 sl_visit_source_daily：每日来源统计表**
### **8.5.1 设计目标**
支持：

+ 来源分类。
+ 来源域名分析。
+ 每日来源 PV。
+ 每日来源 UV。

### **8.5.2 字段设计**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| link_id | BIGINT | 短链接 ID |
| owner_user_id | BIGINT | 链接所有者 |
| stat_date | DATE | 统计日期 |
| source_type | VARCHAR(32) | 来源分类 |
| source_domain | VARCHAR(255) | 来源域名 |
| pv | BIGINT UNSIGNED | 来源 PV |
| uv | BIGINT UNSIGNED | 来源 UV |
| created_at | DATETIME(3) | 创建时间 |
| updated_at | DATETIME(3) | 更新时间 |


### **8.5.3 DDL**
```plain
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
```

来源类型采用**冻结枚举**（与 SRS 7.4.5、API 11.4、TD 9.7 一致）：

| 枚举值 | 业务含义 | SRS 业务分类映射 |
| --- | --- | --- |
| `DIRECT` | 直接访问 | 直接访问（Referer 为空） |
| `SEARCH` | 搜索引擎 | 搜索引擎 |
| `SOCIAL` | 社交渠道 | 微信、QQ |
| `REFERRAL` | 外站引荐 | 浏览器内置页、其他网站 |
| `OTHER` | 未知来源 | Referer 被隐私策略隐藏或无法解析 |

分类规则属于 Analytics Service 的应用策略，**不允许 AI 参与分类**；枚举本身不允许各服务自行扩展。

### **8.5.4 UV 更新注意事项**
来源 UV 不能直接使用 PV 逻辑累加。

正确实现需要在事务内：

1. 通过 `(link_id, stat_date, visitor_hash)` 判断访客是否首次出现。
2. 通过该访问事件的来源分类确定对应来源。
3. 只有首次出现的访客才对来源 UV 加 1。

如果同一访客同一天通过不同来源访问同一短链接：

+ 链接级 UV 只增加一次。
+ 来源级 UV **采用首次来源归因**：只有该访客当日首次到达时所命中的 `source_type` / `source_domain` 行才 `uv + 1`，后续来源行只累加 `pv`。

**冻结说明（关闭 DB-006 / API-008）：** SRS 7.4.3 已确认"首次来源归因"为本版统计口径，本节不再是"建议"。

## **8.6 sl_visit_device_daily：每日设备统计表**
### **8.6.1 字段设计**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| link_id | BIGINT | 短链接 ID |
| owner_user_id | BIGINT | 链接所有者 |
| stat_date | DATE | 统计日期 |
| device_type | VARCHAR(32) | 设备类型 |
| browser | VARCHAR(64) | 浏览器 |
| os | VARCHAR(64) | 操作系统 |
| pv | BIGINT UNSIGNED | PV |
| uv | BIGINT UNSIGNED | UV |
| created_at | DATETIME(3) | 创建时间 |
| updated_at | DATETIME(3) | 更新时间 |


### **8.6.2 DDL**
```plain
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
```

### **8.6.3 统计一致性**
访问事件、PV、UV、来源和设备聚合必须在同一事务中提交。

不能出现：

+ 明细已写入但 PV 没增加。
+ PV 增加但 UV 去重失败。
+ 来源 PV 增加但设备统计未更新。
+ 事务失败后消息已经 ACK。

## **8.7 Analytics 数据库查询模型**
Analytics 不直接 JOIN `shortlink_link.sl_link`。

如果前端需要展示短链接标题、短码：

+ 通过 Link Service 对外查询接口获取。
+ 或使用明确设计的只读数据投影。
+ 不能通过跨服务数据库连接绕过数据所有权。

AI 统计问答同样调用 Analytics Service 的查询 API，而不是直接访问统计数据库。

# **第九章：AI Service 数据库详细设计**
数据库：`shortlink_ai`

AI Service 只保存 AI 自身产生的数据和调用记录。

**AI 不复制短链接主表，不保存统计事实的权威副本。**

## **9.1 数据表清单**
| 序号 | 表名 | 核心职责 | 领域模型 |
| --- | --- | --- | --- |
| 1 | ai_conversation | AI 会话 | Conversation |
| 2 | ai_message | 会话消息 | Message |
| 3 | ai_request_log | 模型和工具调用记录 | AIRequest |
| 4 | ai_token_usage | Token 用量和费用 | TokenUsage |
| 5 | ai_report | AI 运营报告 | AIReport |


## **9.2 ai_conversation：AI 会话表**
### **9.2.1 字段设计**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| conversation_id | VARCHAR(64) | 会话业务 ID |
| user_id | BIGINT | 会话所属用户 |
| title | VARCHAR(128) | 会话标题 |
| status | VARCHAR(16) | ACTIVE / ARCHIVED |
| created_at | DATETIME(3) | 创建时间 |
| updated_at | DATETIME(3) | 更新时间 |


### **9.2.2 DDL**
```plain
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
```

会话查询必须同时校验：

```plain
conversation_id = ?
AND user_id = 当前可信用户ID
```

不能仅凭前端传入的 conversationId 读取会话。

## **9.3 ai_message：AI 消息表**
### **9.3.1 字段设计**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| message_id | VARCHAR(64) | 消息业务 ID |
| conversation_id | VARCHAR(64) | 会话 ID |
| role | VARCHAR(16) | SYSTEM / USER / ASSISTANT / TOOL |
| content | MEDIUMTEXT | 消息内容 |
| content_type | VARCHAR(16) | `TEXT / TOOL_CALL / LINK_SUGGESTION` |
| structured_content | JSON | 结构化内容（AI 创建建议、工具结果等） |
| suggestion_id | VARCHAR(64) | 关联的创建建议 ID，可空 |
| tool_name | VARCHAR(128) | 工具名称 |
| tool_call_id | VARCHAR(128) | 工具调用 ID |
| token_count | INT | Token 数量 |
| sequence_no | BIGINT | 会话消息顺序 |
| created_at | DATETIME(3) | 创建时间 |

**`content_type` / `structured_content` / `suggestion_id` 的引入理由（关闭 TD-BL-006）：** AI 智能创建必须满足"建议 → 用户确认 → Link Service 创建"的闭环，且本设计**不新增 `ai_link_suggestion` 表**（TD 11.4 已明确不擅自加表）。若 `ai_message` 只有纯文本 `content`，则 `suggestionId` 没有权威落点，AI Service 无法在确认时校验"该建议是否属于当前用户、是否已被消费"。因此在不新增表的前提下，用 `structured_content`(JSON) + `suggestion_id` 承载建议内容与索引关联，`content_type` 区分消息种类。

**建议状态不落库为独立状态机表的理由：** 建议状态的流转记录在 `structured_content.status` 与 `ai_request_log`（含 `suggestion_id`、`status`）中，保证可查询、可审计；不再额外建状态表，避免"同一事实存两份"。

状态取值严格限定为 6 个（与 DDD 9.5、API 9.6、TD 11.4 完全一致）：

```plain
PENDING_CONFIRMATION ──┬──▶ PROCESSING ──┬──▶ COMPLETED
                       │                 └──▶ FAILED
                       ├──▶ REJECTED
                       └──▶ EXPIRED
```

`PROCESSING` 由条件更新（`WHERE status='PENDING_CONFIRMATION'`）进入，是"一次性消费"的并发控制点。


### **9.3.2 DDL**
```plain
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
```

说明：

+ 会话消息顺序由应用层分配。
+ `sequence_no` 保证会话内消息顺序唯一。
+ 消息读取必须先验证会话归属。
+ 工具调用的请求和结果应保留必要的结构化内容。
+ 不应把完整敏感凭证或模型密钥写入消息内容。

## **9.4 ai_request_log：AI 调用日志表**
### **9.4.1 设计目标**
记录：

+ 模型调用。
+ Tool Calling。
+ 调用耗时。
+ 调用结果。
+ 错误信息。
+ 供应商和模型。
+ 关联用户和会话。

### **9.4.2 字段设计**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| request_id | VARCHAR(64) | 请求 ID |
| user_id | BIGINT | 用户 ID |
| conversation_id | VARCHAR(64) | 会话 ID |
| suggestion_id | VARCHAR(64) | 关联创建建议 ID，可空 |
| call_type | VARCHAR(32) | MODEL / TOOL |
| provider | VARCHAR(64) | 模型供应商 |
| model_name | VARCHAR(128) | 模型名称 |
| tool_name | VARCHAR(128) | 工具名称 |
| status | VARCHAR(16) | SUCCESS / FAILURE |
| duration_ms | BIGINT | 调用耗时 |
| error_code | VARCHAR(64) | 错误码 |
| error_message | VARCHAR(1024) | 脱敏错误信息 |
| trace_id | VARCHAR(64) | Trace ID |
| created_at | DATETIME(3) | 创建时间 |


### **9.4.3 DDL**
```plain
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
```

## **9.5 ai_token_usage：Token 使用量表**
### **9.5.1 字段设计**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| call_id | VARCHAR(64) | 模型调用 ID（唯一）；一次模型调用一行 |
| request_id | VARCHAR(64) | 所属 AI 请求 ID（普通索引）；一请求可多行 |
| user_id | BIGINT | 用户 ID |
| provider | VARCHAR(64) | 供应商 |
| model_name | VARCHAR(128) | 模型 |
| prompt_tokens | BIGINT UNSIGNED | 输入 Token |
| completion_tokens | BIGINT UNSIGNED | 输出 Token |
| total_tokens | BIGINT UNSIGNED | 总 Token |
| estimated_cost | DECIMAL(18,8) | 估算费用 |
| currency | VARCHAR(8) | 费用币种 |
| created_at | DATETIME(3) | 创建时间 |


### **9.5.2 DDL**
```plain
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
```

**粒度修正（关闭 TD-BL-007）：** 原设计把 `request_id` 设为唯一键，等于假设"一次 AI 请求 = 一次模型调用"。但一次用户请求可能包含多次模型调用（工具调用前一轮、工具结果回灌后一轮），此时第二次调用的用量会因唯一键冲突而丢失，造成成本统计偏低。现引入 `call_id`（模型调用 ID）作为唯一键，`request_id` 降为普通索引，形成"请求 1 : 调用 N"的父子关系，与 TD 11.9 一致。

费用计算必须基于选定模型的实际价格配置。

模型价格可能变化，因此不应该把价格永久硬编码在 SQL 或 Java 代码中。

`estimated_cost` 表示估算费用，不等于供应商最终账单。

## **9.6 ai_report：AI 运营报告表**
### **9.6.1 领域映射**
对应 DDD 的 `AIReport Aggregate`。

报告内容由 AI Service 生成，但原始统计数据必须来自 Analytics Service。

### **9.6.2 字段设计**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| report_id | VARCHAR(64) | 报告业务 ID |
| user_id | BIGINT | 报告所属用户 |
| report_type | VARCHAR(32) | 报告类型 |
| title | VARCHAR(128) | 报告标题 |
| period_start | DATETIME(3) | 统计开始时间 |
| period_end | DATETIME(3) | 统计结束时间 |
| source_data | JSON | 统计数据快照 |
| content | MEDIUMTEXT | AI 生成报告 |
| status | VARCHAR(16) | GENERATING / SUCCESS / FAILED |
| model_name | VARCHAR(128) | 生成模型 |
| created_at | DATETIME(3) | 创建时间 |
| updated_at | DATETIME(3) | 更新时间 |


### **9.6.3 DDL**
```plain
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
```

### **9.6.4 报告数据可信性**
AI 报告必须区分：

+ 统计事实：来自 Analytics Service 的真实返回值。
+ 分析结论：LLM 对统计事实的解释。
+ 建议：LLM 给出的运营建议。

不能将模型推测的 PV、UV、转化率等写成真实统计事实。

`source_data` 保存必要的统计快照，以便报告可追溯。

## **9.7 AI Service 数据归属边界**
AI Service 不得创建：

+ `sl_link` 的副本。
+ `sl_visit_event` 的副本。
+ `sl_visit_pv_daily` 的副本。
+ 用户完整身份档案副本。

AI 只保存 AI 自身业务数据、工具调用必要的结果快照和 Token 成本记录。

# **第十章：Redis 数据结构与缓存设计**
Redis 是基础设施，不是第五个或第六个业务数据库。

## **10.1 Redis 数据所有权**
| Redis Key 前缀 | 使用服务 | 用途 |
| --- | --- | --- |
| sl:link: | Redirect / Link | 短链接缓存 |
| sl:link:negative: | Redirect | 短码负缓存 |
| auth:refresh: | User | Refresh Token 状态缓存 |
| ai:rate: | AI | AI 请求限流辅助 |
| ai:request: | AI | 必要的短期请求状态 |


共享 Redis 实例不代表所有服务可以访问所有 Key。

应按服务配置独立访问权限或至少按网络与代码边界隔离。

## **10.2 短链接缓存**
建议 Key：

```plain
sl:link:{shortCode}
```

缓存 Value：

```plain
{
  "linkId": 10001,
  "shortCode": "a8Kx92B",
  "originalUrl": "https://example.com/article",
  "status": "ACTIVE",
  "expireAt": "2026-12-31T23:59:59Z",
  "deleted": false,
  "version": 3
}
```

字段说明：

| 字段 | 作用 |
| --- | --- |
| linkId | 业务记录 ID |
| shortCode | 短码 |
| originalUrl | 目标 URL |
| status | 链接状态 |
| expireAt | 过期时间 |
| deleted | 删除标记 |
| version | 数据版本 |


缓存只保存 Redirect 所需的最小数据，不保存完整 Link 聚合。

## **10.3 缓存 TTL**
建议：

+ 正常链接：设置有限 TTL，并加入随机抖动。
+ 不存在短码：使用短 TTL 负缓存。
+ 已过期或封禁链接：由失效事件及时删除缓存。
+ Redis 故障：按 SAD 的有界回源策略处理。

具体 TTL 属于运行参数，需要通过压测和实际流量确定，不能将某个示例数值当成 SRS 硬性需求。

## **10.4 缓存一致性**
```plain
Link Service
    │
    ▼
更新 MySQL + 写 Outbox
    │
    ▼
事务提交
    │
    ▼
Outbox 发布事件
    │
    ▼
RabbitMQ
    │
    ▼
Redirect Service
    │
    ▼
删除 sl:link:{shortCode}
```

需要明确：

+ 普通缓存失效是最终一致性。
+ TTL 是兜底。
+ Outbox 负责补偿发布失败。
+ 消费者必须幂等。
+ 封禁不能被描述为绝对即时生效，除非另行设计强一致状态校验。

## **10.5 Refresh Token Redis 缓存**
Redis 只缓存 Token 状态，不保存明文 Refresh Token。

建议：

```plain
auth:refresh:{tokenId}
```

Value 示例：

```plain
{
  "userId": 1001,
  "revoked": false,
  "expiresAt": "2026-12-12T10:00:00Z"
}
```

Redis 缓存必须设置过期时间。

# **第十一章：数据库事务与一致性设计**
## **11.1 事务总原则**
本项目采用：

**服务内本地事务 + Outbox + RabbitMQ + 消费幂等。**

不引入 Seata，不建立跨服务数据库事务。

## **11.2 各服务事务边界**
| 用例 | 所属服务 | 本地事务范围 |
| --- | --- | --- |
| 用户注册 | User | sys_user + sys_user_role |
| 用户资料修改 | User | sys_user |
| 用户角色分配 | User | sys_user_role |
| Refresh Token 轮换 | User | sys_refresh_token |
| 短链接创建 | Link | sl_link + 标签关系 + 审计 + Outbox |
| 短链接修改 | Link | sl_link + 审计 + Outbox |
| 短链接删除 | Link | sl_link + 审计 + Outbox |
| 短链接封禁 | Link | sl_link + 风险记录 + 审计 + Outbox |
| 风险复核 | Link | 风险记录 + 必要链接状态变更 + 审计 + Outbox |
| 访问事件消费 | Analytics | 事件明细 + PV + UV + 来源 + 设备 |
| AI 会话保存 | AI | ai_conversation + ai_message |
| AI 调用记录 | AI | ai_request_log |
| AI Token 记录 | AI | ai_token_usage |
| AI 报告保存 | AI | ai_report |


## **11.3 短链接创建事务**
```plain
BEGIN
  │
  ├── 校验当前用户身份
  │
  ├── 校验 URL
  │
  ├── 校验短码
  │
  ├── 校验风险策略
  │
  ├── INSERT sl_link
  │
  ├── INSERT sl_link_tag_relation
  │
  ├── INSERT sl_link_audit_log
  │
  └── INSERT sl_outbox_event
  │
COMMIT
```

风险分析可能涉及 AI Service，不能把外部模型调用放进数据库长事务。

正确顺序是：

1. 在事务外完成必要的风险分析或规则校验。
2. Link Service 根据可信结果作出业务决策。
3. 开启本地事务保存业务数据。
4. 同一事务写入审计与 Outbox。
5. 提交事务。

AI 调用失败是否允许继续创建，必须遵循 SRS 的风险策略，不能由 DB 层决定。

## **11.4 统计消费事务**
```plain
BEGIN
  │
  ├── INSERT sl_visit_event
  │
  ├── INSERT/UPDATE sl_visit_pv_daily
  │
  ├── INSERT sl_visit_uv_daily
  │
  ├── INSERT/UPDATE sl_visit_source_daily
  │
  └── INSERT/UPDATE sl_visit_device_daily
  │
COMMIT
  │
  ▼
RabbitMQ ACK
```

如果事务提交失败，消息不能 ACK，应由 RabbitMQ 重试机制处理。

## **11.5 幂等设计总表**
| 场景 | 幂等键/约束 |
| --- | --- |
| 用户注册 | username、email 唯一索引 |
| 角色授权 | user_id + role_id 唯一索引 |
| 短码创建 | short_code 唯一索引 |
| Outbox 事件 | event_id 唯一索引 |
| 访问事件 | event_id 唯一索引 |
| 每日 UV | link_id + stat_date + visitor_hash 唯一索引 |
| AI 请求记录 | request_id 唯一索引（请求级） |
| AI Token 记录 | **call_id 唯一索引**（调用级；request_id 仅普通索引） |
| AI 会话消息 | message_id、conversation_id + sequence_no 唯一 |
| AI 创建建议确认 | message_id 上的 `suggestion_id` + `structured_content.status` 一次性消费 |


注意：数据库唯一索引解决并发重复写入，不等于所有业务请求都天然幂等。对外创建 API 如需请求级幂等，还需要结合 SRS 是否定义 Idempotency-Key 进行设计。

# **第十二章：ER 关系与数据库关系设计**
## **12.1 User Service ER 图**
<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796440678374-bbe9b3bb-ff56-4555-bb3a-5b09e1902a11.png)

erDiagram

    SYS_USER ||--o{ SYS_USER_ROLE : assigned

    SYS_ROLE ||--o{ SYS_USER_ROLE : contains

    SYS_ROLE ||--o{ SYS_ROLE_PERMISSION : grants

    SYS_PERMISSION ||--o{ SYS_ROLE_PERMISSION : included

    SYS_USER ||--o{ SYS_REFRESH_TOKEN : owns

    SYS_USER ||--o{ SYS_AUDIT_LOG : generates



    SYS_USER {

        bigint id PK

        varchar username UK

        varchar email UK

        varchar password_hash

        varchar status

    }



    SYS_ROLE {

        bigint id PK

        varchar role_code UK

        varchar role_name

    }



    SYS_PERMISSION {

        bigint id PK

        varchar permission_code UK

        varchar permission_name

    }



    SYS_USER_ROLE {

        bigint id PK

        bigint user_id FK

        bigint role_id FK

    }



    SYS_ROLE_PERMISSION {

        bigint id PK

        bigint role_id FK

        bigint permission_id FK

    }



    SYS_REFRESH_TOKEN {

        bigint id PK

        varchar token_id UK

        bigint user_id

    }



    SYS_AUDIT_LOG {

        bigint id PK

        bigint user_id

        varchar operation_type

    }

## **12.2 Link Service ER 图**
<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796440651736-07bfa399-435c-427d-b7e8-37ba4152c4e7.png)

erDiagram

    SL_LINK ||--o{ SL_LINK_TAG_RELATION : tagged

    SL_LINK_TAG ||--o{ SL_LINK_TAG_RELATION : assigned

    SL_LINK ||--o{ SL_RISK_RECORD : assessed

    SL_LINK ||--o{ SL_LINK_AUDIT_LOG : audited

    SL_LINK ||--o{ SL_OUTBOX_EVENT : emits



    SL_LINK {

        bigint id PK

        bigint user_id

        varchar short_code UK

        varchar original_url

        varchar status

        datetime expire_at

        tinyint deleted

        int version

    }



    SL_LINK_TAG {

        bigint id PK

        bigint user_id

        varchar tag_name

    }



    SL_LINK_TAG_RELATION {

        bigint id PK

        bigint link_id FK

        bigint tag_id FK

    }



    SL_RISK_RECORD {

        bigint id PK

        varchar risk_record_id UK

        bigint link_id

        bigint user_id

        varchar risk_level

        varchar review_status

    }



    SL_LINK_AUDIT_LOG {

        bigint id PK

        bigint operator_id

        bigint link_id

        varchar operation_type

    }



    SL_OUTBOX_EVENT {

        bigint id PK

        varchar event_id UK

        bigint aggregate_id

        varchar event_type

    }

`sl_link` 与 `sl_risk_record` 的关系允许风险记录先于短链接存在，因此实际数据库不建立强制外键。

## **12.3 Analytics Service ER 图**
<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796440623064-d04af739-9aac-41f8-a627-38564c977adb.png)

erDiagram

    SL_VISIT_EVENT ||--o{ SL_VISIT_PV_DAILY : aggregates

    SL_VISIT_EVENT ||--o{ SL_VISIT_UV_DAILY : deduplicates

    SL_VISIT_EVENT ||--o{ SL_VISIT_SOURCE_DAILY : groups

    SL_VISIT_EVENT ||--o{ SL_VISIT_DEVICE_DAILY : groups



    SL_VISIT_EVENT {

        bigint id PK

        varchar event_id UK

        bigint link_id

        bigint owner_user_id

        datetime event_time

        varchar visitor_hash

    }



    SL_VISIT_PV_DAILY {

        bigint id PK

        bigint link_id

        bigint owner_user_id

        date stat_date

        bigint pv

    }



    SL_VISIT_UV_DAILY {

        bigint id PK

        bigint link_id

        date stat_date

        varchar visitor_hash

    }



    SL_VISIT_SOURCE_DAILY {

        bigint id PK

        bigint link_id

        date stat_date

        varchar source_type

        bigint pv

        bigint uv

    }



    SL_VISIT_DEVICE_DAILY {

        bigint id PK

        bigint link_id

        date stat_date

        varchar device_type

        bigint pv

        bigint uv

    }

注意：图中表示逻辑统计关系，不代表每个聚合统计表都与访问事件明细建立数据库外键。统计聚合通过 Analytics Service 的事务逻辑维护。

## **12.4 AI Service ER 图**
<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796440595774-711bca4f-189c-4aff-809f-de398c0dd64d.png)

erDiagram

    AI_CONVERSATION ||--o{ AI_MESSAGE : contains

    AI_CONVERSATION ||--o{ AI_REQUEST_LOG : records

    AI_REPORT }o--|| SYS_USER : owned_by



    AI_CONVERSATION {

        bigint id PK

        varchar conversation_id UK

        bigint user_id

        varchar title

        varchar status

    }



    AI_MESSAGE {

        bigint id PK

        varchar message_id UK

        varchar conversation_id

        varchar role

        bigint sequence_no

    }



    AI_REQUEST_LOG {

        bigint id PK

        varchar request_id UK

        bigint user_id

        varchar call_type

        varchar status

    }



    AI_TOKEN_USAGE {

        bigint id PK

        varchar call_id UK

        bigint request_id

        bigint user_id

        bigint total_tokens

        decimal estimated_cost

    }



    AI_REPORT {

        bigint id PK

        varchar report_id UK

        bigint user_id

        varchar report_type

        varchar status

    }

`AI_REPORT` 不强制绑定某个会话：运营报告可以由用户主动发起，也可以在会话中生成。

# **第十三章：索引设计与 SQL 查询规范**
## **13.1 索引设计原则**
1. 优先为高频查询条件建立索引。
2. 组合索引遵循最左前缀原则。
3. 唯一索引优先承担业务唯一性约束。
4. 避免为低频字段盲目创建索引。
5. 不要给每个字段都建立单列索引。
6. 写入频繁的统计表需要控制索引数量。
7. 使用 `EXPLAIN` 验证实际执行计划。
8. 索引设计必须结合真实 SQL，而不是只看表字段。

## **13.2 核心查询与索引映射**
| 服务 | 查询 | 索引 |
| --- | --- | --- |
| User | 用户名登录 | uk_username |
| User | 邮箱登录 | uk_email |
| User | 查询用户角色 | uk_user_role |
| Link | 短码解析 | uk_short_code |
| Link | 用户短链接列表 | idx_user_created |
| Link | 用户状态筛选 | idx_user_status_created |
| Link | 用户分组筛选 | idx_user_group_created |
| Link | 过期链接扫描 | idx_expire_at |
| Analytics | 访问事件去重 | uk_event_id |
| Analytics | 单链接趋势 | uk_link_date |
| Analytics | 用户统计概览 | idx_owner_date |
| Analytics | UV 去重 | uk_link_date_visitor |
| AI | 用户会话列表 | idx_user_updated |
| AI | 会话消息查询 | uk_conversation_sequence |
| AI | 用户 Token 统计 | idx_user_time |
| AI | 用户报告列表 | idx_user_created |


## **13.3 避免低效查询**
不推荐：

```plain
SELECT *
FROM sl_link
WHERE DATE(created_at) = '2026-12-05';
```

在索引列上使用函数，可能导致索引无法有效使用。

推荐：

```plain
SELECT id, short_code, title, status, created_at
FROM sl_link
WHERE created_at >= '2026-12-05 00:00:00'
  AND created_at <  '2026-12-06 00:00:00';
```

不推荐：

```plain
SELECT *
FROM sl_link
WHERE user_id = 1001
ORDER BY created_at DESC;
```

在正式接口中应明确选择字段，避免将不需要的长 URL、描述等内容全部读取。

推荐：

```plain
SELECT
    id,
    short_code,
    title,
    description,
    status,
    expire_at,
    created_at
FROM sl_link
WHERE user_id = #{userId}
  AND deleted = 0
ORDER BY created_at DESC, id DESC
LIMIT #{offset}, #{size};
```

深分页建议使用游标分页：

```plain
SELECT
    id,
    short_code,
    title,
    status,
    created_at
FROM sl_link
WHERE user_id = #{userId}
  AND (
      created_at < #{lastCreatedAt}
      OR (
          created_at = #{lastCreatedAt}
          AND id < #{lastId}
      )
  )
ORDER BY created_at DESC, id DESC
LIMIT #{size};
```

## **13.4 统计查询规范**
用户统计查询必须限定：

```plain
WHERE owner_user_id = #{currentUserId}
```

不能信任前端任意传入的 `ownerUserId`。

对于管理员全局统计，必须经过管理员权限校验。

# **第十四章：数据生命周期与隐私保护**
## **14.1 数据生命周期分类**
| 数据 | 类型 | 生命周期策略 |
| --- | --- | --- |
| 用户 | 核心业务数据 | 按账号生命周期管理 |
| 角色、权限 | 配置数据 | 长期保留 |
| Refresh Token | 认证状态 | 过期后清理 |
| 短链接 | 核心业务数据 | 逻辑删除，按业务策略保留 |
| 标签 | 用户业务数据 | 删除前检查关联关系 |
| 风险记录 | 安全治理数据 | 按审计和风险保留策略管理 |
| 操作审计 | 审计数据 | 按安全策略保留 |
| 访问事件 | 统计明细 | 配置化保留周期 |
| PV/UV 聚合 | 统计结果 | 可长期保留或按策略归档 |
| AI 会话 | 用户数据 | 支持按产品规则清理 |
| AI 消息 | 用户数据 | 与会话生命周期协调 |
| AI 调用日志 | 运维与成本数据 | 配置化保留 |
| AI Token 记录 | 成本数据 | 按财务和运营需要保留 |
| AI 报告 | 用户业务数据 | 支持删除和生命周期管理 |


具体保留天数必须以 SRS 或后续产品确认结果为准，当前不擅自指定固定天数。

## **14.2 隐私保护要求**
### **用户信息**
+ 密码只保存哈希。
+ 不记录明文 Token。
+ 认证日志不记录密码。
+ 不向其他服务开放用户数据库。

### **访问数据**
+ 不长期保存明文 IP。
+ 访客标识使用 HMAC 匿名化。
+ Referer 可能包含查询参数或敏感信息，应进行截断、清洗或脱敏。
+ 不将完整 User-Agent 无限期保存到日志系统。

### **AI 数据**
+ 不将模型 API Key 存储在数据库。
+ 不在日志中保存 Authorization Header。
+ Tool Calling 参数必须经过 Schema 校验。
+ AI 会话只允许所属用户访问。
+ AI 报告只允许所属用户或具备相应权限的管理员访问。

## **14.3 备份与恢复**
SAD 采用 Docker Compose 单机部署，因此数据库备份是必须实现的运维能力。

建议：

1. 定期进行 MySQL 逻辑备份或物理备份。
2. 备份文件保存到持久化卷之外的安全位置。
3. 备份文件加密。
4. 定期验证备份可恢复性。
5. RabbitMQ 持久化队列和消息配置纳入恢复检查。
6. Redis 是否持久化根据其缓存和认证状态用途分别配置。
7. 恢复演练必须检查四个逻辑数据库的数据一致性。

不能将“备份文件生成成功”视为“数据恢复能力已验证”。

# **第十五章：数据库初始化与迁移规范**
## **15.1 初始化脚本目录**
严格沿用 SAD 的工程结构：

```plain
deploy/
└── mysql/
    ├── user.sql
    ├── link.sql
    ├── analytics.sql
    └── ai.sql
```

其中：

| 脚本 | 初始化内容 |
| --- | --- |
| user.sql | 用户库、角色权限、Token、认证审计 |
| link.sql | 短链接、标签、风险、审计、Outbox |
| analytics.sql | 访问事件和统计表 |
| ai.sql | 会话、消息、调用日志、Token、报告 |


## **15.2 数据库创建脚本**
```plain
CREATE DATABASE IF NOT EXISTS shortlink_user
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

CREATE DATABASE IF NOT EXISTS shortlink_link
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

CREATE DATABASE IF NOT EXISTS shortlink_analytics
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

CREATE DATABASE IF NOT EXISTS shortlink_ai
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;
```

生产环境应使用独立数据库账号和最小权限。

示例：

```plain
CREATE USER 'user_db_user'@'%'
IDENTIFIED BY 'REPLACE_WITH_SECRET';

GRANT SELECT, INSERT, UPDATE, DELETE
ON shortlink_user.*
TO 'user_db_user'@'%';
```

其余三个服务采用同样的最小权限原则。

生产密码必须通过安全配置注入，不能提交到 Git。

## **15.3 数据库版本管理**
建议使用 Flyway 管理数据库版本。

每个微服务维护自己的迁移脚本。

```plain
user-service/
└── src/main/resources/db/migration/
    ├── V1__init_user_tables.sql
    ├── V2__init_rbac_data.sql
    └── V3__add_user_indexes.sql

link-service/
└── src/main/resources/db/migration/
    ├── V1__init_link_tables.sql
    ├── V2__init_risk_audit_tables.sql
    └── V3__init_outbox_table.sql

analytics-service/
└── src/main/resources/db/migration/
    ├── V1__init_visit_tables.sql
    └── V2__add_analytics_indexes.sql

ai-service/
└── src/main/resources/db/migration/
    ├── V1__init_ai_tables.sql
    └── V2__add_ai_report_tables.sql
```

Flyway 只是数据库迁移工具，不是新增微服务，也不改变 SAD 的技术架构。

## **15.4 数据库变更原则**
禁止直接修改已经发布的历史迁移脚本。

正确流程：

```plain
发现数据库变更需求
        │
        ▼
确认 SRS 是否允许
        │
        ▼
检查 SAD 数据所有权
        │
        ▼
检查 DDD 领域模型
        │
        ▼
编写新迁移脚本
        │
        ▼
测试环境执行
        │
        ▼
验证数据兼容性
        │
        ▼
生产环境发布
```

对于字段重命名、类型缩小、非空约束增加等破坏性变更，应先采用兼容性迁移，再逐步切换代码。

# **第十六章：数据库与消息队列协同设计**
## **16.1 访问事件消息结构**
Redirect Service 发送的访问事件**冻结为**以下结构（与 API Design 11.4、TD 8.2 完全一致）：

```plain
{
  "eventId": "01JEXAMPLEVISIT001",
  "eventType": "LinkVisited",
  "linkId": 10001,
  "ownerUserId": 1002,
  "shortCode": "a8Kx92B",
  "eventTime": "2026-12-05T10:00:00Z",
  "visitorHash": "hmac-sha256-value",
  "ipHash": "anonymous-ip-hash",
  "referer": "https://example.com/",
  "sourceType": "REFERRAL",
  "deviceType": "DESKTOP",
  "browser": "Chrome",
  "os": "Windows"
}
```

该消息是跨服务集成契约，不是数据库 Entity。

## **16.2 RabbitMQ 消息可靠性**
遵循 SAD：

+ Durable Exchange。
+ Durable Queue。
+ 持久化消息。
+ Publisher Confirm。
+ 手动 ACK。
+ 有限重试。
+ Dead Letter Queue。
+ 消费幂等。

访问统计不能阻塞 HTTP 302 跳转。

## **16.3 消息失败处理**
| 失败情况 | 处理方式 |
| --- | --- |
| Publisher 失败 | 有界重试、记录异常 |
| RabbitMQ 不可用 | 有界异步处理和降级 |
| Analytics 消费失败 | NACK/重试 |
| 数据库临时异常 | 有限重试 |
| 重复事件 | eventId 唯一约束去重 |
| 永久无法处理 | DLQ、告警、人工排查 |


不宣称绝对零丢失或端到端 Exactly Once。

# **第十七章：数据库容量与性能设计**
## **17.1 容量规划原则**
SAD 的初始性能目标：

| 指标 | 初始目标 |
| --- | --- |
| 短链接跳转 | P95 ≤ 100ms |
| 短链接跳转 | P99 ≤ 200ms |
| 初始跳转吞吐 | 200 QPS |
| 普通业务接口 | P95 ≤ 500ms |
| 普通业务吞吐 | 50 QPS |
| 统计更新延迟 | P95 ≤ 10s |


这些是待压测验证的设计目标，不是数据库单机性能承诺。

## **17.2 表增长风险**
| 表 | 增长特征 | 主要风险 |
| --- | --- | --- |
| sys_user | 慢速增长 | 通常较小 |
| sl_link | 持续增长 | 列表查询与索引维护 |
| sl_link_audit_log | 持续增长 | 审计数据膨胀 |
| sl_outbox_event | 持续增长 | 已发布事件堆积 |
| sl_visit_event | 高速增长 | 明细表膨胀 |
| sl_visit_uv_daily | 高速增长 | 去重记录增长 |
| sl_visit_pv_daily | 中低速增长 | 聚合数据增长 |
| ai_message | 持续增长 | 长文本存储 |
| ai_request_log | 持续增长 | 调用日志膨胀 |
| ai_token_usage | 持续增长 | 成本明细增长 |


## **17.3 初期不引入分库分表**
V1.0 不引入：

+ ShardingSphere。
+ MySQL 分布式集群。
+ ClickHouse。
+ Elasticsearch。

原因：

+ 当前项目规模较小。
+ 当前业务量目标有限。
+ 增加分片会提高事务、分页、运维复杂度。
+ 现阶段优先保证业务正确性和服务边界。

## **17.4 后续容量瓶颈处理顺序**
建议：

1. 检查慢 SQL。
2. 检查索引选择。
3. 优化统计聚合 SQL。
4. 增加批量写入和合理批次大小。
5. 控制访问明细保留周期。
6. 对历史数据归档。
7. 根据真实数据量评估分区或分表。
8. 确认单机 MySQL 无法满足需求后再评估独立分析存储。

不能仅因为存在访问事件表就提前引入 OLAP 系统。

# **第十八章：SRS → SAD → DDD → DB Design 需求追踪矩阵**
## **18.1 用户与权限**
| 需求 | SAD | DDD | 数据表 |
| --- | --- | --- | --- |
| 用户注册 | User Service | User Aggregate | sys_user |
| 用户登录 | Security + JWT | User、RefreshToken | sys_user、sys_refresh_token |
| Token 刷新 | User Service | RefreshToken | sys_refresh_token |
| Token 注销 | User Service | RefreshToken | sys_refresh_token |
| 用户资料 | User Service | User | sys_user |
| 用户禁用 | User Service | User.disable | sys_user |
| 角色管理 | User Service | Role | sys_role |
| 权限管理 | User Service | Permission | sys_permission |
| 用户角色 | RBAC | User-Role | sys_user_role |
| 角色权限 | RBAC | Role-Permission | sys_role_permission |
| 认证审计 | User Service | Authentication Audit | sys_audit_log |


## **18.2 短链接管理**
| 需求 | SAD | DDD | 数据表 |
| --- | --- | --- | --- |
| 创建短链接 | Link Service | Link Aggregate | sl_link |
| 随机短码 | SecureRandom + Base62 | ShortCode | sl_link |
| 自定义短码 | 唯一索引 | ShortCode | sl_link |
| URL 校验 | Link Service | OriginalUrl | sl_link |
| 修改短链接 | Link Service | Link.change | sl_link |
| 删除短链接 | 软删除 | Link.delete | sl_link |
| 启用/禁用 | Link Service | Link 状态行为 | sl_link |
| 过期管理 | expireAt | LinkExpirationPolicy | sl_link |
| 标签 | Link Service | Tag Aggregate | sl_link_tag |
| 标签关联 | Link Service | Link-Tag | sl_link_tag_relation |
| 分组 | Link Service | Link.groupName | sl_link |
| 管理员封禁 | Link + Outbox | Link.block | sl_link、sl_outbox_event |
| 风险记录 | Link 权威数据 | RiskRecord | sl_risk_record |
| 操作审计 | Link Service | OperationLog | sl_link_audit_log |


## **18.3 跳转与统计**
| 需求 | SAD | DDD | 数据表/存储 |
| --- | --- | --- | --- |
| 短码解析 | Redirect Service | RedirectEntry | Redis |
| 状态检查 | RedirectPolicy | RedirectDecision | Redis + Link API |
| 302 跳转 | Redirect Service | RedirectPolicy | 不需要业务表 |
| 缓存失效 | Outbox + MQ | LinkChanged | sl_outbox_event |
| 访问事件 | RabbitMQ | VisitEvent | sl_visit_event |
| 事件幂等 | eventId 唯一索引 | VisitEvent | sl_visit_event |
| PV | Analytics | DailyStats | sl_visit_pv_daily |
| UV | Analytics | UVCalculationPolicy | sl_visit_uv_daily |
| 来源分析 | Analytics | SourceStats | sl_visit_source_daily |
| 设备分析 | Analytics | DeviceStats | sl_visit_device_daily |
| 趋势查询 | Analytics | DailyStats | 聚合表 |


## **18.4 AI**
| 需求 | SAD | DDD | 数据表 |
| --- | --- | --- | --- |
| AI 多轮会话 | Spring AI | Conversation | ai_conversation |
| 消息历史 | AI Service | Message | ai_message |
| AI 智能创建建议 | Tool Calling + 用户确认 | LinkCreationSuggestion | ai_message / ai_request_log |
| AI 统计查询 | Tool Calling | AnalyticsQueryIntent | ai_request_log |
| AI 运营报告 | AI + Analytics | AIReport | ai_report |
| URL 风险辅助 | AI + Link | RiskAssessment | sl_risk_record |
| Tool Calling 日志 | AI Service | AIRequest | ai_request_log |
| Token 统计 | AI Service | TokenUsage | ai_token_usage |
| 成本估算 | AI Service | TokenUsage | ai_token_usage |


# **第十九章：文档一致性审查与冻结结论**
本章区分三类内容：

+ **已对齐：** SRS、SAD、DDD 已经明确，DB Design 直接落实。
+ **设计细化：** 上游没有规定具体数据库实现，本文件补充合理实现。
+ **冻结结论：** 上游原存在缺口或冲突，经六文档交叉校验已给出唯一结论（19.3），**本章不再存在"待确认"项**。

## **19.1 已对齐事项**
| 事项 | 统一结论 |
| --- | --- |
| 微服务数量 | Gateway + 五个业务服务 |
| 数据库技术 | MySQL 8.x |
| 用户数据 | User 独占 |
| 短链接数据 | Link 独占 |
| Redirect 数据 | 不拥有独立业务数据库 |
| 统计数据 | Analytics 独占 |
| AI 数据 | AI 独占 |
| 短码生成 | SecureRandom + 7 位 Base62 |
| 短码唯一性 | MySQL 唯一索引 |
| URL | HTTP/HTTPS，长度初始上限 2048 |
| 缓存一致性 | Cache Aside + Outbox |
| 消息机制 | RabbitMQ |
| 事务 | 服务内本地事务 |
| 幂等 | eventId 唯一索引 |
| AI 数据安全 | AI 不直接访问业务数据库 |


## **19.2 设计细化事项**
| 事项 | 本 DB Design 的处理 |
| --- | --- |
| 数据库命名 | shortlink_user/link/analytics/ai |
| 字段命名 | 小写下划线 |
| 时间类型 | DATETIME(3)，UTC |
| 主键 | BIGINT AUTO_INCREMENT |
| 软删除 | deleted |
| 乐观锁 | Link.version |
| 迁移管理 | Flyway |
| 风险记录 | sl_risk_record |
| 审计日志 | 服务内独立审计表 |
| AI 报告 | ai_report |
| Outbox | sl_outbox_event |
| 访问事件 | sl_visit_event |
| UV 去重 | sl_visit_uv_daily |


这些是详细设计层面的实现选择，不改变业务范围和微服务数量。

## **19.3 曾需冻结的事项（已全部关闭）**
| 编号 | 事项 | 冻结结论 | 状态 |
| --- | --- | --- | --- |
| DB-001 | 自定义短码长度与字符规则 | 4–16 位 Base62，首字符字母或数字，大小写敏感，保留字清单；自动短码固定 7 位 | 已关闭 |
| DB-002 | 删除后是否允许恢复 | 不支持恢复，`DELETED` 为终态，短码不重新分配 | 已关闭 |
| DB-003 | 解除封禁后恢复何种状态 | `expire_at` 为空或未到期 → `ACTIVE`；已到期 → `EXPIRED` | 已关闭 |
| DB-004 | UV 访客标识算法 | `HMAC-SHA256(daily_secret, ip + "\|" + userAgent)`，密钥每日轮换 | 已关闭 |
| DB-005 | UV 跨日去重规则 | 自然日重新计数；`stat_date` 按 UTC+08:00 计算 | 已关闭 |
| DB-006 | 来源 UV 归因方式 | 首次来源归因 | 已关闭 |
| DB-007 | 用户禁用的即时传播 | Redis `auth:user:status:{userId}` + 敏感写操作 fail-closed（SAD 9.7） | 已关闭 |
| DB-008 | 风险记录权威归属 | **Link Service**（`sl_risk_record`） | 已关闭 |
| DB-009 | 管理员风险路由 | `/api/v1/admin/risks/**` → **Link Service**，SAD 已修订 | 已关闭 |
| DB-010 | 审计统一查询 | 各服务本地权威记录；统一查询由 Gateway 聚合读模型实现 | 已关闭 |
| DB-011 | 数据保留周期 | 配置化（`app.retention.*`），V1.0 不硬编码天数 | 已关闭 |
| DB-012 | 风险复核状态与等级 | 等级 `LOW/MEDIUM/HIGH`；复核 `PENDING/APPROVED/REJECTED/BLOCKED`；来源 `RULE/AI/MANUAL` | 已关闭 |
| DB-013 | AI 报告类型 | `report_type` 枚举 `DAILY/WEEKLY/MONTHLY/CUSTOM`；`status` 为 `GENERATING/SUCCESS/FAILED` | 已关闭 |

## **19.4 SAD 同步修订结果（已完成）**

原 SAD 4.1.4 将 `/api/v1/admin/risks/**` 指向 Analytics Service，与本文件的数据所有权冲突。**该修订已在本轮校验中完成**，现状如下：

```plain
/api/v1/admin/risks/**
          │
          ▼
      Gateway
          │
          ▼
      Link Service
          │
          ▼
      sl_risk_record
```

已完成同步修改：

| 序号 | 文档与位置 | 修改内容 |
| --- | --- | --- |
| 1 | SAD 4.1.4 Gateway 路由表 | `/api/v1/admin/risks/**` → Link Service |
| 2 | SAD 4.3.8 数据所有权 | 补入 `sl_risk_record` |
| 3 | SAD 21.1 需求追踪矩阵 | 风险复核归属改为 Link |
| 4 | SAD 20.1 服务调用关系 | 风险相关调用归 Link |
| 5 | DDD 4.1 / 6.12 / 21.3 | RiskRecord 归属改为 Link Management，标记冻结 |
| 6 | SRS 10.15 / 22 | 从需求层确认风险记录归 Link Service |

**结论：RiskRecord 归属已无残留不一致，本节不再是"待修订建议"。**

## **19.5 本版修订记录（交叉校验修正）**

| 编号 | 修正位置 | 原内容 | 修正后 | 依据 |
| --- | --- | --- | --- | --- |
| DB-C01 | 文档头 / 1.1 | 版本 V1.0.0 | V1.0.0-FROZEN + 冻结声明 | 六文档统一版本 |
| DB-C02 | 1.5 | "未找到 SRS 原始文件" | SRS 已全文核对，第 19 章 13 项全部关闭 | 本轮校验 |
| DB-C03 | 5.2.2 / 5.2.5 / 5.2.6 | `short_code` 无列级排序规则 | `COLLATE utf8mb4_0900_bin` | TD 6.5（关闭 TD-BL-008） |
| DB-C04 | 5.2.6 | 自定义短码"尚未冻结" | 4–16 位 Base62 + 保留字清单 | SRS 7.2.1（关闭 DB-001） |
| DB-C05 | 5.2.7 | 表格断裂（末行"到期任务扫描 \| expire_at 推荐的数据权威归属"） | 修复为完整 5 行索引映射表 | 文档缺陷修复 |
| DB-C06 | 新增 5.3 / 5.4 | 有表清单与 ER 图，但无字段设计与 DDL | 补齐 `sl_link_tag`、`sl_link_tag_relation` 完整字段与 DDL | DDD 6.7、API 6.5 |
| DB-C07 | 新增 6.1 | 第六章缺 6.1 标题，风险归属段落悬空在 5.2.7 下 | 新增「6.1 风险记录的权威归属」并归位 | 文档缺陷修复 |
| DB-C08 | 6.1 | "需同步修订 SAD…属修订建议" | 改为已完成的冻结事实 | SAD/DDD 已修订 |
| DB-C09 | 8.4.5 | UV 标识"待确认" | 冻结算法 + 8 条约束 | SRS 7.4.3 |
| DB-C10 | 8.5.3 | 来源枚举"建议采用" | 冻结 5 枚举 + SRS 映射表 | SRS 7.4.5 |
| DB-C11 | 8.5.4 | 来源 UV"建议首次归因" | 冻结为首次归因 | SRS 7.4.3 |
| DB-C12 | 9.3.1 / 9.3.2 | `ai_message` 无建议承载字段 | 增加 `content_type` / `structured_content` / `suggestion_id` + 索引 | TD 11.4（关闭 TD-BL-006） |
| DB-C13 | 9.4 | `ai_request_log` 无建议关联 | 增加 `suggestion_id` + 索引 | API 9.6 |
| DB-C14 | 9.5 | `ai_token_usage` 用 `request_id` 唯一 | 改用 `call_id` 唯一，`request_id` 普通索引 | TD 11.9（关闭 TD-BL-007） |
| DB-C15 | 11.5 | 幂等表写 `request_id` 唯一 | 改为 `call_id` 唯一并补建议确认幂等 | 与 C14 一致 |
| DB-C16 | 19.3 / 19.4 | 13 项待确认 + 待修订建议 | 全部关闭，改为冻结结论与完成清单 | 本轮校验成果 |
| DB-C17 | 21.1 表清单 | 23 张（缺标签表 DDL 但已计入数量） | 保持 23 张，与 DDL 实际数量一致 | 与 C06 一致 |
| DB-C18 | 5.2.1 | 未说明 `sl_link.user_id` 与统计表 `owner_user_id` 的差异 | 补"当前所有者 vs 事件快照所有者"命名口径表 | 本文 8.2 |
| DB-C19 | 9.3 | 建议状态只列 3 个流转 | 补全 6 状态图与一次性消费 CAS 说明 | DDD 9.5、API 9.6 |
| DB-C20 | 16.1 | "访问事件建议采用" | 改为冻结结构，与 API 11.4、TD 8.2 对齐 | 本版冻结 |
| DB-C21 | 19 章标题 / 19 章导语 | "待确认事项" | 改为"冻结结论"，导语三类口径同步 | 19.3 全部关闭 |
| DB-C22 | 21.4 实施顺序 | 第 1 步仍是"冻结待确认事项" | 改为"直接生成 Flyway 迁移脚本"，后续步骤重排 | 19.3 全部关闭 |
| DB-C23 | 1.1 文档信息 | 版本列 V1.0.0；只列三份上游文档 | 版本改 V1.0.0-FROZEN，补 API/TD 两份关联文档 | 六文档统一版本 |
| DB-C24 | 8.4.5 约束 2 | "不长期存储明文 IP，也不存储原始 User-Agent"未限定作用域，与 `sys_audit_log.user_agent` 冲突 | 限定为分析域，并说明安全审计域例外 | 本文 4.8 |
| DB-C25 | 4.8.1 / 6.3.1 | `operation_type` 仅写"操作类型"，无取值约束，三域易各造同义词 | 指向 API Design 4.4 的冻结取值清单（USER 9 项 / LINK 8 项） | API 4.4 |

# **第二十章：DB Design 验收标准**
| 编号 | 验收内容 | 验收标准 |
| --- | --- | --- |
| DB-001 | 数据库隔离 | 四个逻辑库独立 |
| DB-002 | 数据所有权 | 每张业务表有唯一权威服务 |
| DB-003 | 用户数据 | 用户名、邮箱唯一 |
| DB-004 | 密码安全 | 不保存明文密码 |
| DB-005 | RBAC | 角色和权限关系完整 |
| DB-006 | Token | Refresh Token 支持撤销与轮换 |
| DB-007 | 短码 | 全局唯一约束有效 |
| DB-008 | URL | 字段长度与业务限制一致 |
| DB-009 | 链接状态 | 状态枚举与 DDD 一致 |
| DB-010 | 标签 | 用户数据隔离有效 |
| DB-011 | 分组 | groupName 与 DDD 一致 |
| DB-012 | 风险 | RiskRecord 归属唯一 |
| DB-013 | 审计 | 各服务审计边界明确 |
| DB-014 | Outbox | 业务数据和事件同事务提交 |
| DB-015 | 访问事件 | eventId 唯一 |
| DB-016 | PV | 新事件只增加一次 |
| DB-017 | UV | 每日访客去重有效 |
| DB-018 | 来源 | 来源维度统计可查询 |
| DB-019 | 设备 | 设备维度统计可查询 |
| DB-020 | AI 会话 | 用户会话隔离有效 |
| DB-021 | AI 消息 | 会话内消息顺序唯一 |
| DB-022 | AI 调用 | `ai_request_log.request_id` 唯一；`ai_token_usage.call_id` 唯一 |
| DB-023 | Token | 用量和成本可追踪 |
| DB-024 | AI 报告 | 原始统计数据来源可追溯 |
| DB-025 | 索引 | 高频查询有对应索引 |
| DB-026 | 事务 | 不存在跨服务事务 |
| DB-027 | 外键 | 不存在跨服务外键 |
| DB-028 | 隐私 | IP、Token、密码等敏感信息得到保护 |
| DB-029 | 迁移 | Flyway 迁移脚本可重复部署 |
| DB-030 | 恢复 | 备份可以实际恢复 |


# **第二十一章：最终数据库架构定稿**
## **21.1 最终数据库表清单**
V1.0 数据库设计基线

| 数据库 | 所属服务 | 表 |
| --- | --- | --- |
| shortlink_user | User | sys_user |
| shortlink_user | User | sys_role |
| shortlink_user | User | sys_permission |
| shortlink_user | User | sys_user_role |
| shortlink_user | User | sys_role_permission |
| shortlink_user | User | sys_refresh_token |
| shortlink_user | User | sys_audit_log |
| shortlink_link | Link | sl_link |
| shortlink_link | Link | sl_link_tag |
| shortlink_link | Link | sl_link_tag_relation |
| shortlink_link | Link | sl_risk_record |
| shortlink_link | Link | sl_link_audit_log |
| shortlink_link | Link | sl_outbox_event |
| shortlink_analytics | Analytics | sl_visit_event |
| shortlink_analytics | Analytics | sl_visit_pv_daily |
| shortlink_analytics | Analytics | sl_visit_uv_daily |
| shortlink_analytics | Analytics | sl_visit_source_daily |
| shortlink_analytics | Analytics | sl_visit_device_daily |
| shortlink_ai | AI | ai_conversation |
| shortlink_ai | AI | ai_message |
| shortlink_ai | AI | ai_request_log |
| shortlink_ai | AI | ai_token_usage |
| shortlink_ai | AI | ai_report |


## **21.2 表数量小结**
**V1.0 详细设计中的业务与技术表共 23 张**

四个逻辑数据库；Redirect Service 不建立独立业务库。

**冻结状态：** 本表清单与全部字段、索引、约束已随本文件一同冻结（V1.0.0-FROZEN）。原"仍需经过上游待确认事项冻结后，才能标记为生产最终版"的表述已失效——上游 13 项待确认事项见 19.3，全部关闭。表数量核对：User 7 + Link 6 + Analytics 5 + AI 5 = 23。

## **21.2 最终数据流**
<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796440522270-98bdfbeb-1907-4916-a846-c22252a56ae9.png)

flowchart TB

    USER["用户请求"]

    GW["API Gateway"]



    US["User Service"]

    LS["Link Service"]

    RS["Redirect Service"]

    AS["Analytics Service"]

    AIS["AI Service"]



    UDB[("shortlink_user")]

    LDB[("shortlink_link")]

    ADB[("shortlink_analytics")]

    AIDB[("shortlink_ai")]



    REDIS[("Redis")]

    MQ[("RabbitMQ")]



    USER --> GW



    GW --> US

    GW --> LS

    GW --> AS

    GW --> AIS



    US --> UDB

    LS --> LDB

    AS --> ADB

    AIS --> AIDB



    RS --> REDIS

    RS -->|"Cache Miss"| LS

    RS -->|"访问事件"| MQ

    LS -->|"Outbox"| MQ



    MQ -->|"访问事件"| AS

    MQ -->|"缓存失效事件"| RS



    AIS -->|"业务工具调用"| LS

    AIS -->|"统计工具调用"| AS

## **21.3 最终设计约束**
本项目数据库设计必须遵循以下原则：

1. 四个业务逻辑数据库分别属于 User、Link、Analytics、AI。
2. Redirect Service 不持有短链接权威数据库。
3. Gateway 不持有业务数据库。
4. 不允许跨服务直接访问数据库。
5. 不允许跨服务数据库外键。
6. 用户身份由 User Service 管理。
7. 短链接数据由 Link Service 管理。
8. 短码唯一性由 MySQL 唯一索引兜底。
9. 标签和分组属于 Link Service。
10. 风险记录归属 Link Service（已冻结，SAD 4.1.4 路由、DDD 21.3、API 4.2 均已对齐）。
11. 审计日志按业务数据所有权分散存储。
12. Outbox 与 Link 业务表处于同一个本地事务。
13. 访问事件由 Analytics Service 权威持久化。
14. PV、UV、来源和设备统计由 Analytics Service 维护。
15. AI 只持有 AI 自身数据，不持有其他领域的权威数据。
16. AI 报告中的统计事实必须可追溯到 Analytics。
17. 所有跨服务数据交互使用 API 或集成事件。
18. 所有消息消费者必须考虑重复投递。
19. 不宣称端到端 Exactly Once。
20. 不为了数据库设计额外增加微服务或中间件。

## **21.4 后续实施顺序**
DB Design 已冻结，下一步不应立即把所有 SQL 和 Java Entity 一次性写完。

按以下顺序推进：

1. **生成正式数据库迁移脚本（现在可执行）**

自定义短码、UV 口径、用户禁用传播、风险记录归属、审计与数据保留规则**均已冻结**（见 19.3），可直接将本说明书的 DDL 整理成四个服务独立的 Flyway Migration，并完成 MySQL 8.x 实际执行验证。

2. **落地 API 契约**

按 API-AISLP-001 V1.0.0-FROZEN 生成 OpenAPI 描述文件，与本章字段逐项比对，确保 DTO 与列类型一致。

3. **输出核心技术详细设计**

优先完成短码生成与冲突处理、缓存一致性、Outbox 发布、访问事件消费幂等、PV/UV 口径和 AI Tool Calling 权限隔离（TD-AISLP-001 已给出方案）。

4. **工程骨架与编码实现**

按 User → Link → Redirect → Analytics → AI 的依赖顺序推进，并为每个服务配置独立数据库账号。

**最终结论：本 DB Design 已将 SRS、SAD、DDD 中明确的核心数据模型转化为四个逻辑数据库、23 张设计表及其字段、索引、约束和事务边界。**

**V1.0.0-FROZEN 定稿说明：** 第十九章曾列出的 13 项待确认事项已全部关闭，RiskRecord 归属与管理员风险路由已在 SAD/DDD 中同步修订完成。本文件的表结构、字段、索引、约束与 DDL 已可**直接固化为 Flyway SQL 基线**，不再存在阻碍建库的未决项。后续任何结构调整必须走 SRS 第 32 章变更流程，并以新版本迁移脚本（而非修改历史脚本）的方式落地。

