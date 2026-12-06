# 配置项字典（P1 交付物）

本文件是全部配置项的**唯一索引**。后端配置项在 `backend/<service>/src/main/resources/application.yml` 中以 `${ENV:default}` 形式支持环境变量覆盖；部署类变量（宿主机端口、Grafana 管理员口令等）只在 `deploy/docker-compose.yml` 与 `.env.example` 中定义，不在后端 yml 内。

> 版本：V1.0.0 · 与 SRS/SAD/DDD/DB/API/TD V1.0.0-FROZEN 一致
> 原则：**任何配置项必须在本文登记**；新增配置项须同时更新本文与对应 `application.yml`。

## 1. 通用约定

| 规则 | 说明 |
| --- | --- |
| 覆盖方式 | 环境变量优先，格式 `${ENV_NAME:默认值}`；容器编排通过 `environment` 注入 |
| 密钥类 | `JWT_SECRET`、`VISITOR_HMAC_SECRET`、`IP_HMAC_SECRET`、`AI_API_KEY`、`MYSQL_PASSWORD`、`REDIS_PASSWORD`、`RABBITMQ_PASSWORD` 只允许由环境/密钥管理注入，**禁止提交真实值到 Git** |
| 单位 | 时间类后缀 `-seconds` / `-ms` / `-days` / `-minutes` 明确标注；数值不带单位时按后缀解释 |
| 时区 | 存储与传输一律 UTC；仅 `stat_date` 归集使用 `app.analytics.stat-zone` |

## 2. 端口与实例

| 配置项 | 默认值 | 服务 | 说明 |
| --- | --- | --- | --- |
| `SERVER_PORT` | 8080 / 8081 / 8082 / 8083 / 8084 / 8085 | gateway / user / link / redirect / analytics / ai | 与 Nginx upstream、Prometheus 抓取目标一致 |
| `SPRING_PROFILES_ACTIVE` | `local` / `test` / `prod` | 全部 | 环境标识（SRS 31.2 冻结三套环境）；`dev` 仅作本地默认值，不等于环境命名 |
| `spring.application.name` | `aislp-gateway`、`user-service`、`link-service`、`redirect-service`、`analytics-service`、`ai-service` | 全部 | Nacos 注册名，Feign `lb://` 使用该名 |
| `NACOS_ADDR` | `127.0.0.1:8848` | 全部 | 服务发现 + 配置中心地址 |
| `spring.cloud.gateway.server.webflux.routes` | 4 条（user/link/analytics/ai） | gateway | Spring Cloud Gateway 4.3 起路由前缀为 `server.webflux.routes`（旧 `spring.cloud.gateway.routes` 会导致启动失败） |
| `spring.cloud.gateway.server.webflux.httpclient.*` | connect 1000ms / response 10s | gateway | 下游调用超时 |

## 3. 数据源与迁移

| 配置项 | 默认值 | 服务 | 说明 |
| --- | --- | --- | --- |
| `MYSQL_HOST` / `MYSQL_PORT` | `127.0.0.1` / `3306` | user / link / analytics / ai | Redirect 不使用 MySQL |
| `MYSQL_USER` / `MYSQL_PASSWORD` | 账号 `aislp_user` / `aislp_link` / `aislp_analytics` / `aislp_ai`；**口令必须注入**（`MYSQL_APP_PASSWORD`，无默认值） | user / link / analytics / ai | 账号由 `deploy/mysql/05-create-app-users.sh` 按环境变量创建（`check_workspace.py` 第 6 项校验）；仓库不保存任何口令 |
| `spring.datasource.url` | 各库独立 | 同上 | `shortlink_user` / `shortlink_link` / `shortlink_analytics` / `shortlink_ai`，`serverTimezone=UTC` |
| `spring.datasource.hikari.maximum-pool-size` | user 10 / link 15 / analytics 15 / ai 10 | 同上 | 依据 SAD 容量目标 |
| `spring.datasource.hikari.connection-timeout` | 3000ms | 同上 | 超时快速失败 |
| `spring.flyway.enabled` | `true` | 同上 | 四个服务各自执行 `V1__init.sql` |
| `spring.flyway.locations` | `classpath:db/migration` | 同上 | 禁止修改历史脚本 |
| `spring.flyway.baseline-on-migrate` | `true` | 同上 | 与 `deploy/mysql/*.sql` 共存：库已有表时打基线，V2+ 增量执行（四个服务必须一致） |
| `spring.datasource.hikari.minimum-idle` | user/ai 2、link/analytics 3 | 同上 | 常驻连接下限 |

## 4. Redis

| 配置项 | 默认值 | 服务 | 说明 |
| --- | --- | --- | --- |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | `127.0.0.1` / `6379` / 空 | gateway / user / link / redirect / ai | analytics 不使用 Redis |
| `spring.data.redis.timeout` | 1000ms | 同上 | Redirect 依赖超时快速降级 |
| `app.redirect.cache-key-prefix` | `sl:link:` | redirect | 与 Link 侧失效前缀**必须完全一致**，否则缓存删不掉 |
| `app.redirect.negative-cache-key-prefix` | `sl:link:negative:` | redirect | 短码不存在负缓存 |
| `app.redirect.cache-ttl-seconds` | 300 | redirect | 与 SRS 9.2、SAD 4.4.4 一致 |
| `app.redirect.cache-ttl-jitter-seconds` | 30 | redirect | 防雪崩抖动上限 |
| `app.redirect.negative-cache-ttl-seconds` | 30 | redirect | 负缓存短 TTL |

## 5. 消息队列

| 配置项 | 默认值 | 服务 | 说明 |
| --- | --- | --- | --- |
| `RABBITMQ_HOST` / `RABBITMQ_PORT` | `127.0.0.1` / `5672` | link / redirect / analytics | |
| `RABBITMQ_USER` / `RABBITMQ_PASSWORD` | `guest` / `guest` | 同上 | 生产必须更换 |
| `spring.rabbitmq.publisher-confirm-type` | `correlated` | link / redirect | Publisher Confirm |
| `spring.rabbitmq.template.mandatory` | `true` | link | 不可路由消息回退 |
| `spring.rabbitmq.listener.simple.acknowledge-mode` | `manual` | redirect / analytics | 手动 ACK |
| `spring.rabbitmq.listener.simple.prefetch` | 20 | redirect / analytics | 工程调优默认值（TD 未冻结，可按吞吐调整） |
| `app.mq.exchange-event` | `link.event.exchange` | link / redirect / analytics | Topic Exchange |
| `app.mq.routing-visit` | `link.visit` | redirect / analytics | |
| `app.mq.queue-visit` | `link.visit.queue` | redirect / analytics | |
| `app.mq.queue-visit-dlq` | `link.visit.dlq` | analytics | |
| `app.mq.exchange-cache` | `link.cache.exchange` | link / redirect | |
| `app.mq.routing-cache-invalidate` | `link.cache.invalidate` | link | |
| `app.mq.queue-cache` | `link.cache.queue` | redirect | |
| `app.mq.consumer-retry-max` | 3 | analytics | 消费重试上限（TD 8.6 冻结） |
| `app.mq.retry-backoff-ms` | `1000,5000,15000` | analytics | 三次重试间隔 |
| `spring.rabbitmq.publisher-returns` | `true` | link | 不可路由消息回退给发布方（与 mandatory 配套） |
| `spring.rabbitmq.listener.simple.default-requeue-rejected` | `false` | analytics | 拒绝不重回队列，交由 DLQ 处理 |
| `spring.rabbitmq.listener.simple.retry.enabled` | `false` | analytics | 关闭框架重试，避免与 `app.mq.consumer-retry-max` 叠加成 3×N |

### 5.1 Outbox 发布（link-service）

| 配置项 | 默认值 | 说明 |
| --- | --- | --- |
| `app.outbox.publish-retry-max` | 5 | 发布失败重试上限（TD 8.6 冻结值，与消费重试 3 次区分） |
| `app.outbox.batch-size` | 100 | 单次扫描待发布记录数 |
| `app.outbox.fixed-delay-ms` | 2000 | 发布任务轮询间隔 |

## 6. 安全与认证

| 配置项 | 默认值 | 服务 | 说明 |
| --- | --- | --- | --- |
| `JWT_SECRET`（`app.security.jwt.secret`） | **必须注入（无默认值）** | gateway / user | HMAC 密钥，≥32 字节；缺失时启动失败 |
| `SERVICE_TOKEN`（`app.security.service-token`） | **必须注入（无默认值）** | 全部 | 内部接口 `X-Service-Token` 校验与 Feign 注入；六个服务必须一致 |
| `GRAFANA_ADMIN_USER` | `admin` | grafana | Grafana 管理员账号，生产建议改为非默认名 |
| `GRAFANA_ADMIN_PASSWORD` | **必须注入（无默认值）** | grafana | Grafana 管理员口令；不写入仓库，示例文件只给占位符 |
| `GRAFANA_HOST_PORT` | `3000` | grafana | Grafana 宿主机映射端口，冲突时改这里 |
| `app.security.jwt.issuer` | `aislp` | gateway / user | |
| `app.security.jwt.access-token-ttl-seconds` | 1800 | user | 冻结值（SRS 7.1.2） |
| `app.security.jwt.refresh-token-ttl-seconds` | 604800 | user | 冻结值，轮换使用 |
| `app.security.password-strength.min-length` / `max-length` | 8 / 64 | user | |
| `app.security.user-status-cache-ttl-seconds` | 1800 | gateway / user | `auth:user:status:{userId}` TTL，与 Access Token 对齐 |
| `app.rate-limit.enabled` | `true` | gateway | |
| `app.rate-limit.default-qps` | 50 | gateway | 普通业务 |
| `app.rate-limit.redirect-qps` | 200 | gateway | 跳转（SRS 11 章目标 200 QPS） |

## 7. 短链接与跳转

| 配置项 | 默认值 | 服务 | 说明 |
| --- | --- | --- | --- |
| `app.link.url-max-length` | 2048 | link | 与 DB `VARCHAR(2048)` 一致 |
| `app.link.default-page-size` / `max-page-size` | 20 / 100 | link | 与 API 分页约束一致 |
| `app.shortcode.auto-length` | 7 | link | 冻结值 |
| `app.shortcode.custom-min-length` / `custom-max-length` | 4 / 16 | link | 冻结值 |
| `app.shortcode.conflict-retry` | 5 | link | 冻结值（SRS 7.2.1） |
| `app.shortcode.reserved-words` | `api,admin,internal,health,actuator,static,assets,login,register,favicon.ico` | link | 保留字，禁止作为自定义短码 |
| `app.redirect.base-url` / `SHORTLINK_BASE_URL` | `https://s.example.com` | link / redirect | 拼装 `shortUrl`；不得硬编码在领域模型 |
| `app.redirect.link-service-timeout-ms` | 800 | redirect | 缓存未命中回源超时 |
| `app.event.queue-capacity`（`EVENT_QUEUE_CAPACITY`） | 10000 | redirect | 有界队列容量；TD 8.4 只要求"有界 + 满则丢弃并计数"，具体值属工程默认值 |
| `app.event.worker-threads` | 2 | redirect | 投递线程数（工程默认值） |
| `app.event.publish-timeout-ms` | 200 | redirect | 投递超时，超时即丢弃并计数（工程默认值；注意与"跳转 P99 ≤ 200ms"是不同指标，不可混用） |

## 8. 统计

| 配置项 | 默认值 | 服务 | 说明 |
| --- | --- | --- | --- |
| `STAT_ZONE`（`app.analytics.stat-zone`） | `Asia/Shanghai` | analytics | `stat_date` 归集时区（UTC+08:00），禁止用系统默认时区 |
| `VISITOR_HMAC_SECRET`（`app.analytics.visitor-hmac-secret`） | **必须注入（无默认值）** | analytics | UV 标识密钥，**每日轮换**；轮换按 UTC+08:00 自然日边界 |
| `IP_HMAC_SECRET`（`app.analytics.ip-hmac-secret`） | **必须注入（无默认值）** | analytics | `ipHash` 密钥，与 `visitor-hmac-secret` 必须不同 |
| `app.analytics.max-batch-link-ids` | 100 | analytics | 批量统计上限 |
| `app.analytics.top-links-limit` | 10 | analytics | 总览 TopN |

## 9. AI

| 配置项 | 默认值 | 服务 | 说明 |
| --- | --- | --- | --- |
| `AI_BASE_URL`（`spring.ai.openai.base-url`） | `https://api.openai.com` | ai | 模型供应商地址 |
| `AI_API_KEY`（`spring.ai.openai.api-key`） | **必须注入**（非 AI 联调可填 `sk-dummy`） | ai | 禁止入库、禁止入日志；留空会导致 ai-service 启动失败 |
| `AI_MODEL`（`spring.ai.openai.chat.options.model`） | `gpt-4o-mini` | ai | 单价配置化，不硬编码 |
| `spring.ai.openai.chat.options.temperature` | 0.2 | ai | 生成稳定性优先 |
| `spring.ai.openai.chat.options.max-tokens` | 2048 | ai | 单次生成上限，成本护栏 |
| `AI_TIMEOUT_MS`（`app.ai.request-timeout-ms`） | 15000 | ai | 非流式 P95 ≤ 15s |
| `app.ai.first-token-timeout-ms` | 5000 | ai | 首 Token 超时阈值（工程默认值，取值参照 SLO"首 Token P95 ≤ 5s"，但 SLO 不等于超时配置） |
| `app.ai.daily-quota-per-user`（`AI_DAILY_QUOTA`） | 200 | ai | 用户每日调用额度 |
| `app.ai.user-rate-per-minute` | 10 | ai | 用户级限流 |
| `app.ai.suggestion-ttl-minutes` | 30 | ai | 建议超时转 `EXPIRED` |
| `app.ai.max-context-messages` | 20 | ai | 上下文窗口 |
| `app.ai.tool-whitelist` | 8 个工具名 | ai | 与 SAD 8.4 / TD 11.1 一致，新增工具须同步文档 |
| `app.ai.price-per-1k-input` | 0.00015 | ai | 输入 Token 单价（USD/1K），用于 `ai_token_usage.estimated_cost` |
| `app.ai.price-per-1k-output` | 0.0006 | ai | 输出 Token 单价（USD/1K），换供应商时同步调整 |

## 10. 数据保留

| 配置项（yml 键 / 环境变量） | 默认值 | 服务 | 说明 |
| --- | --- | --- | --- |
| `app.retention.auth-audit-days` / `RETENTION_AUTH_AUDIT_DAYS` | 180 | user | `sys_audit_log` 保留天数 |
| `app.retention.visit-event-days` / `RETENTION_VISIT_EVENT_DAYS` | 365 | analytics | `sl_visit_event` |
| `app.retention.daily-stats-days` / `RETENTION_DAILY_STATS_DAYS` | 1095 | analytics | 各日统计表 |
| `app.retention.ai-conversation-days` / `RETENTION_AI_CONVERSATION_DAYS` | 90 | ai | `ai_conversation` / `ai_message` |
| `app.retention.ai-request-log-days` / `RETENTION_AI_REQUEST_LOG_DAYS` | 180 | ai | `ai_request_log` / `ai_token_usage` |

> **当前限制**：以上 6 个 `RETENTION_*` 仅是配置登记，**V1.0 未实现定时清理任务**，写入后不会自动删除历史数据（与 `setup-guide.md` 8.3 一致）。
>
> 宿主机端口变量：`MYSQL_HOST_PORT`、`REDIS_HOST_PORT`、`RABBITMQ_HOST_PORT`、`RABBITMQ_CONSOLE_PORT`、`NACOS_HOST_PORT`、`NACOS_GRPC_PORT`、`NGINX_HOST_PORT`、`PROMETHEUS_HOST_PORT`、`GRAFANA_HOST_PORT`，均只在 compose/`.env` 中生效，用于避开本机端口冲突。
| `app.retention.outbox-published-days` / `RETENTION_OUTBOX_PUBLISHED_DAYS` | 7 | link | 已发布 Outbox 记录清理 |

> 注：DB 19.3 的 DB-011 结论是"配置化、V1.0 不硬编码天数"。上表默认值仅为**可运行初值**，不代表业务承诺；生产值由运维按合规要求调整。

## 11. 可观测性

| 配置项 | 默认值 | 服务 | 说明 |
| --- | --- | --- | --- |
| `management.endpoints.web.exposure.include` | `health,info,prometheus,metrics` | 全部 | |
| `management.tracing.sampling.probability` | 0.1 | 全部 | 等价 `TRACE_SAMPLING` |
| `TRACE_SAMPLING` | `0.1` | 全部 | 采样率，生产按流量调整 |
| `logging.level.root` | `INFO` | 全部 | |
| `spring.config.import` | `optional:nacos:${spring.application.name}.yaml` | 全部 | 配置中心可选导入，Nacos 不可用不阻断启动（SAD 22.2） |
| `spring.cloud.nacos.config.server-addr` | `${NACOS_ADDR}` | 全部 | 复用注册中心地址 |
| `spring.cloud.nacos.config.file-extension` | `yaml` | 全部 | 与 Nacos 上的 Data ID 后缀一致 |
| `mybatis-plus.configuration.map-underscore-to-camel-case` | `true` | 4 个有库服务 | 与 snake_case 列名匹配 |
| `mybatis-plus.global-config.db-config.logic-delete-field` | `deleted` | 4 个有库服务 | `deleted=1` 视为已删除 |

## 12. 审计聚合（Gateway）

| 配置项 | 默认值 | 服务 | 说明 |
| --- | --- | --- | --- |
| `app.audit.page-max-window-days` | 31 | gateway / user | 审计查询时间跨度上限 |
| `app.audit.aggregate-max-page-size` | 50 | gateway | 扇出单域最大条数，`page × size ≤ 1000` 由此推出 |

## 12.1 内部服务地址（`app.services.*`）

Feign 使用 Nacos 服务名，不使用硬编码地址；下列键仅用于声明依赖与本地调试覆写。

| 配置项 | 默认值 | 服务 | 说明 |
| --- | --- | --- | --- |
| `app.services.user` | `user-service` | gateway / ai | 内部用户状态查询目标 |
| `app.services.link` | `link-service` | gateway / ai | 短链接内部创建与解析 |
| `app.services.analytics` | `analytics-service` | gateway / ai | 统计查询目标 |
| `app.services.ai` | `ai-service` | gateway | AI 路由目标 |

## 12.5 与搭建手册的关系

本文只回答「有哪些配置项、取值与生效范围」；**如何生成 `.env`、如何初始化数据、三套环境差异、启动与排错**见
[`setup-guide.md`](./setup-guide.md)（《项目环境搭建与数据初始化手册》）。

## 13. 配置项自检

两个脚本共同覆盖配置一致性，修改配置结构后必须重跑：

```bash
python scripts/check_contracts.py         # 必需键是否齐备、OpenAPI/事件/迁移是否通过
python scripts/check_workspace.py         # app.* 是否全部登记、数据源账号是否与建库脚本一致、编排挂载是否齐全
python scripts/check_secrets.py           # 密钥/明文口令/PII 扫描（防止配置里的口令进仓库）
python scripts/check_frontend_contract.py # 前端调用与 OpenAPI 端点比对
```

`check_contracts.py` 校验每个服务 `application.yml` 的必需键（缺一项即 FAIL）；`check_workspace.py` 校验 `app.*` 叶子键在本文的登记情况（未登记即 FAIL）。

## 14. 数值来源分级（避免"SLO 当配置"）

| 分级 | 含义 | 本文件中的例子 |
| --- | --- | --- |
| **文档冻结值** | SRS/SAD/DDD/DB/API/TD 明确写死，改动须走变更流程 | Access 1800s、Refresh 604800s、缓存 300s、短码 7 位、冲突重试 5、消费重试 3（1s/5s/15s）、Outbox 重试 5、审计窗口 31 天、AI 工具 8 个、批量上限 100 |
| **工程默认值** | 文档只给方向或未点名，取值由工程侧确定，可随压测调整 | `prefetch=20`、`queue-capacity=10000`、`publish-timeout-ms=200`、`first-token-timeout-ms=5000`、`hikari.minimum-idle`、`temperature/max-tokens`、线程数类参数 |
| **环境变量占位** | 必须由环境/密钥管理注入，默认值仅用于本地 | `JWT_SECRET`、`VISITOR_HMAC_SECRET`、`IP_HMAC_SECRET`、`AI_API_KEY`、各类密码 |

> 原则：**SLO（如"首 Token P95 ≤ 5s"）不能直接当作超时配置**；超时值是工程护栏，需留出重试与降级余量。
