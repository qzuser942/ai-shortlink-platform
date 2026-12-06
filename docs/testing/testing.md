# 测试策略与用例映射（V1.0）

> 依据：SRS 26（测试分层）、SRS 27/28（TC-001~025、TC-AI-001~013）、API 15（分层测试职责）、TD 21（核心技术测试矩阵）、TD 29.2（门禁）。
> 本文补的是"怎么测、在哪测、怎么判定"，不重复 SRS 里已冻结的业务预期。

## 1. 分层与职责

| 层 | 覆盖对象 | 工具 | 放置位置 | 是否进 CI |
| --- | --- | --- | --- | --- |
| 单元测试 | 聚合不变量、状态机、领域服务、应用服务编排（Mock 依赖） | JUnit 5 + Mockito | `backend/<svc>/src/test/java/.../domain`、`.../application` | 是 |
| 集成测试 | Repository SQL 与索引、Redis Key 语义、RabbitMQ 投递与 ACK、Feign 契约 | Spring Boot Test + Testcontainers（MySQL 8 / Redis 7 / RabbitMQ 3.13） | `src/test/java/.../infrastructure` | **否（规划中，当前无 Testcontainers 用例）** |
| 契约测试 | 实际响应与 `docs/api/openapi/*.yaml` 一致（字段、状态码、错误码） | springdoc 生成 + 静态契约比对 | `src/test/java/.../contract` | **否（springdoc 生成式契约测试未实现；当前以静态脚本替代）** |
| 静态校验 | OpenAPI/事件 Schema/配置键/迁移表数/账号/编排/密钥 PII/前端调用 | `scripts/check_contracts.py`、`check_workspace.py`、`check_secrets.py`、`check_frontend_contract.py` | `scripts/` | 是 |
| 性能与安全 | 跳转 QPS 与 P95/P99、越权、Token 失效、限流 | JMeter/Gatling + 手工安全用例 | `perf/`（上线前建） | 否（发布前执行） |

## 2. 用例映射（SRS 用例 → 实现层 → 验证方式）

| SRS 用例 | 关键路径 | 主要验证层 | 断言要点 |
| --- | --- | --- | --- |
| TC-001~003 注册/登录/Token 刷新 | user-service | 单元 + 集成 | 密码 BCrypt、Refresh 轮换后旧 token 失效、Access 1800s |
| TC-004~007 RBAC 与禁用 | user-service、gateway | 集成 | 角色码 `ROLE_USER/ROLE_ADMIN`、禁用后敏感写 fail-closed 503 |
| TC-008~012 创建/修改/删除短链 | link-service | 单元 + 契约 | 短码 7 位、冲突重试 5、`version` 乐观锁 409、Outbox 同事务 |
| TC-013~015 跳转与优先级 | redirect-service | 单元 + 集成 | 过期/禁用/封禁 → 410，不存在 → 404，缓存 TTL ≤ 剩余有效期 |
| TC-016~018 缓存一致性 | link → redirect | 集成（Testcontainers） | Outbox 事件后 `sl:link:` Key 被删且不重建 |
| TC-019~021 统计 PV/UV | analytics-service | 集成 | 唯一键 `(link_id, stat_date, visitor_hash)`、UTC+08:00 归集 |
| TC-022~025 审计与风险复核 | gateway、link | 契约 + 集成 | 审计聚合分页 `page×size≤1000`、部分域失败返回 `partial=true` |
| TC-AI-001~013 | ai-service | 单元 + 契约 | 工具白名单 8 项、建议 30 分钟过期、确认创建走内部接口 + 幂等键 |

## 3. 契约测试要点（静态校验已接入 CI；生成式契约测试未实现）

1. 每个 Controller 方法必须能映射到 `docs/api/openapi` 中的 `operationId`，命名一致。
2. 统一响应体断言 `success/code/message/data/traceId/timestamp` 六字段齐全，错误响应 `data == null`。
3. 错误码必须是 `API 3.4` 已登记字符串码，不得新增未登记码。
4. 内部接口断言 `X-Service-Token` 缺失 → 401；需要用户上下文的接口缺 `X-User-Id` → 400。
5. 创建类接口断言 `Idempotency-Key` 重复提交返回首次结果，不产生第二条记录。

## 4. 数据与环境

- 集成测试使用 Testcontainers 拉起独立 MySQL 8 / Redis 7 / RabbitMQ 3.13，端口随机，不依赖开发者本机环境。
- 迁移脚本必须由 Flyway 在容器内执行，禁止在测试里 `CREATE TABLE` 手写 DDL。
- 测试数据统一走 Fixture 构建器，禁止跨用例共享可变数据。

## 5. 覆盖率与门禁

| 指标 | 基线 | 说明 |
| --- | --- | --- |
| 新增/变更代码行覆盖率 | ≥ 60% | 首月达成；低于基线需在 PR 说明 |
| Domain 层覆盖率 | ≥ 80% | 聚合不变量必须覆盖 |
| 契约漂移 | 0 | 契约测试失败即阻断 |

## 6. 联调步骤（可直接执行）

```bash
# 0. 准备环境变量（口令全部来自 .env，仓库无默认值）
cp .env.example .env && ${EDITOR:-vi} .env      # 至少填 5 个必填项

# 1. 启动全栈（Docker Desktop 必须先运行）
scripts/start.sh

# 2. 等待 6 个服务 UP
scripts/health-check.sh --wait

# 3. 一键冒烟：注册 → 登录 → 建链 → 幂等重放 → 跳转 → 404 → 统计 → 审计权限
scripts/smoke-test.sh
```

**验证管理员与审计聚合**（V2 只初始化角色权限，不创建默认管理员，避免弱口令账号进入仓库）：

```sql
-- 先注册普通账号，再提升为管理员
INSERT IGNORE INTO sys_user_role (user_id, role_id)
SELECT u.id, r.id FROM sys_user u CROSS JOIN sys_role r
WHERE u.username = 'smoke<时间戳>' AND r.role_code = 'ROLE_ADMIN';
```

之后用该账号登录调用 `GET /api/v1/admin/audit-logs?startTime=...&endTime=...`，应返回三域归并结果；停掉任一域服务再调，应返回 `partial=true` 与 `failedServices`。

## 7. 前端验收（Vue3）

| # | 场景 | 期望 |
| --- | --- | --- |
| FE-01 | 注册 → 自动登录 | 跳转总览，右上角显示用户名与「用户」标识 |
| FE-02 | 登录失败 | 表单内提示错误，不跳转 |
| FE-03 | 新建短链 | 提交带 `Idempotency-Key`，成功后可复制 `shortUrl` |
| FE-04 | 编辑短链 | 携带 `version`；并发修改时提示「版本冲突，请刷新后重试」 |
| FE-05 | 禁用 / 启用 | 列表状态实时变化，状态徽标颜色正确 |
| FE-06 | 总览切换 7/30 天 | PV/UV/趋势/来源/设备同步刷新 |
| FE-07 | AI 对话 | 消息流式占位「思考中」，无 Key 时提示 503 且不清空输入 |
| FE-08 | 生成报告 | 同步返回 201，详情弹窗展示正文 |
| FE-09 | 普通用户访问 `/admin` | 路由守卫拦截，回到总览 |
| FE-10 | 管理员审计查询 | 展示三域记录；停掉某域时顶部出现「部分服务不可用」提示 |
| FE-11 | Token 过期 | 任意接口 401 时自动清理本地 Token 并跳登录 |
| FE-12 | 组件库一致性 | 所有交互态（加载/空/错误/校验）由 Element Plus 统一呈现，无自研弹窗/表格 |
| FE-13 | 图表自适应 | 缩放窗口后 ECharts 自动 resize，不出现裁切 |

自动化：`npm run type-check`（严格 TS）+ `npm run build`（生产构建）+ `scripts/check_frontend_contract.py`（前端调用 ↔ OpenAPI）已接入 CI；E2E 建议在联调稳定后接 Playwright。

## 8. Beta 测试准备（一键造数）

```bash
scripts/start.sh          # 全栈启动
scripts/beta-seed.sh      # 创建 Beta 管理员 + 3 条演示链，打印账号与短码
```

脚本会：注册 `beta-admin-<时间戳>@example.com` → 写入 `ROLE_ADMIN` → 创建「生效 / 禁用」两条演示链 → 输出可直接发给测试同学的账号信息。

CI 的手动 `e2e` workflow 也执行同一脚本（`BETA_SEED_OUT` 写入临时文件，口令经 `::add-mask::` 屏蔽），并额外断言：生效链返回 **302**、禁用链返回 **410**，随后再跑 `smoke-test.sh` 的 8 步链路。

**Beta 观察点（按优先级）**

| # | 观察项 | 通过标准 |
| --- | --- | --- |
| 1 | 注册 → 登录 → 掉线重进 | Token 持久化，401 自动回登录页且不丢当前页参数 |
| 2 | 建链 → 复制 → 新窗口访问 | 302 到目标地址；浏览器地址栏无敏感参数 |
| 3 | 禁用后访问 | 410 + `X-Error-Code: LINK_DISABLED`，页面文案不泄露内部原因 |
| 4 | 同一条链接访问 3 次 | 总览 PV +3、UV +1（同设备同 UA） |
| 5 | 管理员审计 | 能看到三域记录；停掉任一域后显示「部分服务不可用」 |
| 6 | AI 对话 | 有 Key：流式/同步回答；无 Key：503 提示，不阻塞其他功能 |
| 7 | 并发编辑 | 两窗口同时保存，后者收到版本冲突提示 |

**已知限制（Beta 可接受，需提前告知测试同学）**

- 本机 Docker 引擎异常时无法启动全栈，需先修复 Docker Desktop；或用 `e2e` workflow 在 Actions 上验证。
- 未配置 `AI_API_KEY` 时 AI 功能返回 503（属预期降级）。
- 未接入邮件服务：注册后不发验证邮件，邮箱仅作登录名。
- 移动端为响应式降级（侧栏收起），未做独立小程序/H5 适配。

## 8.1 运行期回归清单（本轮实测修复，务必保留）

以下 5 个问题**静态检查发现不了**，只有把栈真正跑起来才会暴露，已修复并实测通过：

| # | 问题 | 现象 | 修复 | 回归方式 |
| --- | --- | --- | --- | --- |
| 1 | 网关 `StripPrefix=1` 只去掉 `/api` | 全站 401，注册/登录也进不去 | 改为 `StripPrefix=2` | 注册 → 200 |
| 2 | `common-feign` 缺 `spring-cloud-starter-loadbalancer` | redirect / ai 启动即失败 | common-feign 统一引入 | 两服务能起并监听 |
| 3 | MQ 拓扑只在 YAML 里写配置键，从未声明 | analytics 收到 `404 NOT_FOUND` 直接退出，统计恒 0 | `RabbitTopologyConfig` 幂等声明交换机/队列/DLQ/绑定 | `/api/queues` 三个队列存在 |
| 4 | 网关本地控制器不经 `GlobalFilter`，拿不到 `X-User-Roles`；扇出缺 `X-User-Id` | 审计接口 500 / 恒 `partial=true` | `JwtRolesResolver` 兜底解析 + 扇出带操作人 + `GatewayExceptionHandler` 映射 403/400 | 审计 `partial=false` |
| 5 | 审计行用 `Map.of`，字段为 null 抛 NPE | 内部审计接口 500 | 改 `LinkedHashMap` 并补空串 | 审计返回 200 |

**实测基线（本地 6 服务 + 4 中间件）**

```
注册 200 → 登录 200 → 建链 201
访问 3 次：302 ×3 → overview pv=3 uv=1，趋势 2026-12-06: 3
幂等重放：同一 linkId
禁用后访问：410 + X-Error-Code: LINK_DISABLED
审计聚合：total=40 partial=false
MQ：link.visit.queue / link.visit.dlq / link.cache.queue
```

## 9. 性能与安全（发布前）

- 跳转：200 QPS 下 P95 ≤ 100ms、P99 ≤ 200ms（SRS 11、TD 21.7）。
- 统计查询：`page×size ≤ 1000` 时 P95 达标。
- 安全：越权（改 `linkId`/`userId`）、Token 过期、内部接口无令牌、限流触发 429。
