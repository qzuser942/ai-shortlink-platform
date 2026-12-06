# P0 / P1 / P2 交付核对清单（整改后终检）

> 交付日期：2026-12-05
> 依据：SRS / SAD / DDD / DB / API / TD 六份 V1.0.0-FROZEN
> 判定口径：**逐项对照文档要求 → 指出落地位置 → 给出可复现的验证方式 → 结论（PASS / 部分 / 未完成）**
> 本轮范围：把上一版校验列出的 8 项阻塞（BL-01~08）与 20 余项不一致全部整改，并追加可运行的 CI。

---

## 1. 总体判定

| 阶段 | 内容 | 判定 |
| --- | --- | --- |
| P0-1 | 依赖版本锁定 + Maven 多模块骨架 | **PASS**（`mvn package` 实测 BUILD SUCCESS，13 模块产出 6 个可执行 jar） |
| P0-2 | 四库 Flyway 迁移（23 张表 + RBAC 初始数据） | **PASS**（7+6+5+5=23，另加 `V2__init_rbac_data.sql`） |
| P0-3 | OpenAPI 3.1 契约 + 事件 JSON Schema | **PASS**（6 份 / 73 operation / 统一响应体含 `data` / operationId 全局唯一） |
| P1 | 配置项字典 + 六份 application.yml | **PASS**（`app.*` 78 项全登记；数据源账号与建库脚本一致） |
| P2 | 部署编排 + 运维脚本 + CI/CD | **PASS**（全栈 compose、Dockerfile、启停/健康/备份脚本、三个 CI job） |
| 运行时 | 网关启动冒烟 | **PASS**（`Started GatewayApplication in 6.836 seconds`） |
| **结论** | **可进入编码阶段** | **是，0 项阻塞** |

---

## 2. 阻塞项整改对照（BL-01 ~ BL-08）

| 编号 | 原问题 | 整改动作 | 证据 |
| --- | --- | --- | --- |
| BL-01 | 包根冲突：DDD 13.x 写 `com/example/*`，骨架为 `com.aislp.*` | **保留 `com.aislp`**，回写 DDD 13.1–13.5 五处包树，新增冻结说明与 DDD-C24 修订条目 | `DDD.md` 13 章；`*Application.java` 的 `@MapperScan` |
| BL-02 | 6 份契约的 base `Envelope` 缺 `data` | 6 份 yaml 的 `Envelope`/`Problem` 补 `data` 并列入 `required`；检查脚本增加回归校验 | `check_contracts.py` 的 `check_envelope` |
| BL-03 | `/analytics/overview` 用 `range` 替换了文档的 `startDate/endDate` | 改为 `StartDate + EndDate` 必填，删除 `DateRange` 参数 | `analytics-service.yaml` |
| BL-04 | `Idempotency-Key` / `X-Trace-Id` 未进契约；`version` 与 `If-Match` 语义冲突 | `createLink`、`confirmSuggestion`、`internalCreateLink` 增加幂等键与 TraceId 参数；`If-Match` 改为"同时提供必须一致" | 3 份 yaml + API 6.3 |
| BL-05 | 内部接口靠 `ownerUserId` 传参，与 10.5「不得信任传入 userId」冲突 | 冻结为 `X-Service-Token + X-User-Id` 双头；3 个 analytics 内部接口与 `internalCreateLink` 全部改造；API 10.2/10.3/10.5 写入强制规则 | 4 处 yaml + API 10.x |
| BL-06 | 本地一键启动三处故障：init SQL 无 `USE`、默认账号不存在、baseline 只有一个服务配 | SQL 首行补 `USE`（Flyway 与 deploy 保持逐字节一致）；账号统一为 `aislp_user/link/analytics/ai` 并回写字典；四服务统一 `baseline-on-migrate=true` | `00-create-databases.sql`、4 份 yml、`check_workspace.py` 第 6 项 |
| BL-07 | 构建/制品从未验证 | 用 Maven 3.9.16 实测 `mvn -B -DskipTests package`：**BUILD SUCCESS**，13 模块全绿，6 个 jar（69.9–90.4 MB） | `backend/*/target/*.jar` |
| BL-08 | 缺 RBAC 初始化数据（DB 4.9 / 15.3） | 新增 `V2__init_rbac_data.sql`：2 角色 + 15 权限 + 角色权限关联，`INSERT IGNORE` 可重复执行 | `backend/user-service/.../V2__init_rbac_data.sql` |

### 2.1 冒烟阶段额外发现的 2 个真实阻断（静态检查无法发现）

| 编号 | 现象 | 根因 | 修复 |
| --- | --- | --- | --- |
| RT-01 | 网关启动即 `APPLICATION FAILED TO START` | Spring Cloud Gateway 4.3（Cloud 2025.0.0）路由前缀迁移到 `spring.cloud.gateway.server.webflux.routes` | 迁移配置前缀并同步检查脚本、配置字典 |
| RT-02 | 同上，`Unable to parse PredicateDefinition text '/api/v1/users/**'` | `predicates: [ Path=/a,/b ]` 的 flow 语法被 YAML 按逗号切成多个元素 | 改为块语法 + 引号包裹整条 predicate |

> 为防复发，CI 新增 `smoke` job：真实启动网关并探活 `/actuator/health`。

---

## 3. 一致性整改（非阻塞项）

| 类别 | 整改内容 |
| --- | --- |
| 事件契约 | 两个 schema 的 `traceId` 进入 `required`；`referer` 2048→1024、`browser/os` 32→64 与 DB 对齐；`LinkChanged.version` 最小值 0→1 |
| 重定向错误码 | 404/410/503 增加 `X-Error-Code` 响应头（`LINK_NOT_FOUND` / `LINK_EXPIRED|DISABLED|BLOCKED` / `DEPENDENCY_UNAVAILABLE`），HTML 页面保持统一，业务码可编程判定 |
| API 文档 | 3.3 补 410 状态码；9.8 冻结为同步 201；4.4 `resourceId` 示例改字符串；第 18 章目录补 `gateway.yaml` |
| DB 文档 | ER 图 `AI_TOKEN_USAGE` 唯一键改 `call_id`；`AI_REPORT` 关系改为 `SYS_USER owned_by`；2.2 与 21.3 去掉"推荐归属"残留；修正误设的一级标题 |
| 配置字典 | 新增 `hikari.minimum-idle`、`baseline-on-migrate`、RabbitMQ 三项行为、`spring.ai.openai.chat.options.*`、Nacos 配置中心、MyBatis-Plus 三项；新增第 14 节「数值来源分级」，明确 4 个原"伪引用"值为工程默认值 |
| 目录结构 | SAD 22.1 目录树按真实工程重写（补 Dockerfile、DDD/TD、openapi、events、config-dictionary、四个 py 脚本；frontend 已纳入 V1.0，含产品首页与控制台）；22.2 配置示例补 `spring.config.import` |
| 修订记录 | SAD-C23 定位改 `3.1 / 24.4`；DDD-C23 改 `21.8`；TD 27.2-18 同步章节；TD 第 28 章计数更新为 SRS C49 / SAD C23 / DDD C24 |
| 配置中心 | 6 个服务引入 `spring-cloud-starter-alibaba-nacos-config`，配置 `optional:nacos:` 可选导入（Nacos 不可用不阻断启动） |
| 依赖与文档对齐 | 移除 analytics 未使用的 `common-redis`；"服务身份校验"归入 `common-web` 过滤器职责（各服务已依赖），README 同步 |
| 测试与 CI | 新增 `docs/testing/testing.md`（分层 + SRS 用例映射）；`scripts/check_workspace.py` 重写为 7 项（含账号一致性、编排挂载）；新增 `.github/workflows/ci.yml`（build / smoke / contract / frontend / image） |
| 部署 | `deploy/docker-compose.yml` 改为全栈（nginx + 6 业务服务 + mysql/redis/rabbitmq/nacos/prometheus/grafana，共 13 服务、4 网络隔离）；新增 `deploy/Dockerfile`、根 `.dockerignore`、`.env.example`、`scripts/{start,stop,health-check,backup}.sh`；nginx upstream 改服务名、prometheus 抓取改服务名 |

---

## 4. 复验证据（2026-12-05）

### 4.1 静态校验

```bash
python scripts/check_contracts.py
python scripts/check_workspace.py
```

```
OpenAPI: PASS（6 份，73 operation，badRef=[]，operationId 全局唯一）
事件 Schema: PASS（2 份，信封必填 7 项）
服务配置: PASS（6 份，0 缺失键）
迁移脚本: PASS（7 + 6 + 5 + 5 = 23）
ALL_OK

POM 结构 / SQL 同源 / OpenAPI 覆盖度（56 个文档端点）/ 配置字典（78 项）
数据源账号 / 编排挂载：全部通过
[NOTE] OpenAPI 多出 1 个文档未列端点：admin/audit-logs（4.4 已论证，属补充）
结论：ALL_OK
```

### 4.2 构建验证

```
mvn -B -DskipTests package
[INFO] BUILD SUCCESS
aislp-gateway 69.9MB · user 87.2MB · link 85.2MB · redirect 77.9MB · analytics 74.7MB · ai 90.4MB
```

### 4.3 运行验证

```
java -jar aislp-gateway-1.0.0.jar --server.port=18081 --spring.cloud.nacos.discovery.enabled=false
Started GatewayApplication in 6.836 seconds (process running for 7.981)
```

> 未接 Nacos 时网关仍可启动；Nacos 未启动只产生重连告警，不阻断（`optional:nacos:` 生效）。

---

## 5. 未完成项与已关闭项（已关闭项保留供追溯）

| 编号 | 项 | 现状 | 归属 |
| --- | --- | --- | --- |
| N-01 | 业务代码 | **已关闭**：6 服务 + 7 common 模块四层代码全量实现 | 已交付 |
| N-02 | 测试代码 | **已关闭**：4 个测试类、22 例，`mvn verify` 已覆盖 | 已交付（映射见 `docs/testing/testing.md`） |
| N-03 | CD 部署阶段 | CI 到"镜像可构建"为止；test/prod 部署未接 | 上线前 |
| N-04 | 前端 | **已完成**（Vue3 + TS + Vite，8 个页面，随 Nginx 部署；产品首页通过 taste-skill `GATE: PASS`） | 已交付 |
| N-05 | 分区/归档作业 | V1.0 明确不分库分表 | 上线前 |
| N-06 | AI 真实 Key | 无 Key 时 ai-service 模型调用失败 | 联调前 |

---

## 6. 风险清单

| 编号 | 风险 | 影响 | 处置 |
| --- | --- | --- | --- |
| R-01 | 版本上调未回写文档 | — | **已关闭**（SRS C49 / SAD C23 / DDD C23 / TD 27.2-18，定位已订正） |
| R-02 | 构建未验证 | — | **已关闭**（Maven 3.9.16 实测 BUILD SUCCESS） |
| R-03 | Spring AI 需真实 `AI_API_KEY` | AI 接口 503 | 联调前申请；或提供 Mock profile |
| R-04 | Nacos 单机模式 | 生产不可用 | 上线前改集群 + 持久化 |
| R-05 | 四库同实例 | 单点故障 | 生产按库或按服务拆实例 |
| R-06 | Redirect 无库 | 依赖 Link 侧缓存失效事件 | `sl:link:` 前缀两侧一致（已加字典校验） |
| R-07 | OpenAPI 与 Controller 分离 | 编码后易漂移 | **未实现 springdoc 生成式契约测试**（保留为限制）；当前由 `check_contracts.py` / `check_frontend_contract.py` 等 4 个静态脚本保障并接入 CI |
| R-08 | 本机端口占用（3306/6379/5672/8848/80） | compose 启动失败 | 改 `ports` 映射或先释放端口 |
| R-09 | 审计聚合扇出 3 域 | 深分页慢 | 压测并按需限制 `service` 必填 |
| R-10 | Gateway 配置前缀随版本变化 | 升级 Cloud 后启动失败 | CI `smoke` job 守住；升级时优先跑冒烟 |
| R-11 | `optional:nacos:` 弱依赖 | Nacos 挂了读到旧配置 | 关键阈值保留本地默认值，不把强约束只写在 Nacos |

---

## 7. 代码实现状态（本轮落地）

### 7.1 已实现并通过编译

| 模块 | 已实现能力 | 关键类 |
| --- | --- | --- |
| common-core | 统一响应、错误码、分页、TraceId、可信用户上下文 | `Result`、`ErrorCode`、`BizException`、`TraceContext`、`UserContext` |
| common-web | 全局异常、TraceId 过滤器、`X-Service-Token` 校验、用户上下文注入 | `GlobalExceptionHandler`、`ServiceIdentityFilter`、`UserContextFilter` |
| common-security | JWT 签发/校验、认证过滤器、无状态 SecurityFilterChain、BCrypt | `JwtTokenService`、`JwtAuthenticationFilter`、`SecurityConfig` |
| gateway | JWT 鉴权、删除伪造头、注入 `X-User-Id/X-User-Roles/X-Trace-Id`、路由 `StripPrefix=2`、审计聚合与限流、本地控制器角色兜底与统一异常映射 | `JwtAuthGlobalFilter`、`AuditAggregationController`、`GatewayExceptionHandler`、`JwtRolesResolver`（运行期修复见 `testing.md` 8.1） |
| user-service | 注册/登录/刷新/注销/me、资料修改、改密、内部状态与权限、RBAC V2 初始数据 | `AuthService`、`UserAccountService`、3 个 Controller |
| link-service | 创建/列表/详情/更新/删除/启停、标签、风险复核、管理员封禁、内部解析与创建、Outbox 发布 | `LinkAppService`、`OutboxPublisher`、4 个 Controller |
| redirect-service | 短码解析、302、缓存（300s+抖动）、负缓存、有界队列投递访问事件、缓存失效消费 | `RedirectController`、`RedirectCacheService`、`VisitEventPublisher` |
| analytics-service | 事件幂等消费、PV/UV/来源/设备聚合、7 个统计端点、3 个内部端点 | `VisitEventConsumer`、`AnalyticsQueryService` |
| ai-service | 会话 CRUD、对话（同步 + SSE 流式）、创建建议、确认创建、统计问答、运营报告 | `AiService`、`AiRepository`、2 个 Controller |
| frontend | 登录/注册、数据总览（PV/UV/趋势/来源/设备）、短链 CRUD 与启停、AI 对话、运营报告、管理后台（用户/角色权限/审计聚合） | `frontend/src/views/*`、`api/`、`stores/auth.ts` |

### 7.2 契约缺口补齐（本轮已闭环）

| 缺口 | 实现 | 关键类 / 位置 |
| --- | --- | --- |
| 网关审计聚合 | `GET /api/v1/admin/audit-logs` 并发扇出 User/Link/AI 三域，归并排序 + 内存分页，单域失败返回 `partial=true` 与 `failedServices` | `AuditAggregationController`、`WebClientConfig` |
| 网关限流 | Redis 秒级计数，超限返回 429 `RATE_LIMITED`；Redis 不可用时 fail-open | `RateLimitGlobalFilter` |
| RBAC 管理端 | `/admin/users`（分页/详情/启停/分配角色）、`/roles`（增删改）、`/permissions`、`/roles/{id}/permissions` | `RbacAdminService`、`AdminUserController`、`RbacAdminController` |
| 审计落库 | `sys_audit_log` 记录注册/登录/注销/状态变更；`sl_link_audit_log` 记录建链/更新/删除/启停；两域内部审计查询均返回真实分页 | `AuditLogService`、`LinkAuditService` |
| Token 用量与费用 | `ai_token_usage` 记录 prompt/completion/total 与 `estimated_cost`（单价可配），失败不阻断对话 | `AiService#recordUsage`、`AiRepository#insertTokenUsage` |

> 剩余"按需"项：启停/改密等接口的幂等键覆盖，以及审计聚合的深分页压测。

### 7.3 自动化测试（第一批，22 例全绿）

| 用例组 | 覆盖 | 测试类 |
| --- | --- | --- |
| TC-001~003 | 注册（BCrypt、默认角色、重名）、登录（成功/密码错/禁用）、刷新轮换与撤销 | `AuthServiceTest`（7） |
| TC-008~012 | 建链（7 位短码 + Outbox + 审计）、自定义短码占用、保留字、乐观锁必填/冲突、删除、封禁状态机 | `LinkAppServiceTest`（7） |
| TC-013~015 | 302 跳转、404/410/503 + `X-Error-Code`、短码格式非法 | `RedirectControllerTest`（5） |
| TC-019~021 | 事件幂等、UV 去重、UTC+08:00 跨日归集 | `VisitEventConsumerTest`（3） |

运行：`mvn -B test` → `Tests run: 22, Failures: 0, Errors: 0`。

### 7.4 前端（Vue3）

| 项 | 结果 |
| --- | --- |
| 技术栈 | Vue 3.5 + TS 5.7 + Vite 6 + **Element Plus 2.14** + **ECharts 6** + Pinia + vue-router + axios |
| 设计系统 | 石墨 + 青绿单强调色、tabular-nums、12px 圆角、三档动效曲线、`⌘K` 命令面板、`prefers-reduced-motion` 降级 |
| 页面 | 登录、注册、数据总览、短链管理、AI 助手、运营报告、管理后台（用户/角色权限/审计） |
| 契约对齐 | 统一解包 `success/code/message/data`；创建带 `Idempotency-Key`；编辑带 `version`；审计展示 `partial`；**`check_frontend_contract.py` 保证 37 条前端调用全部命中契约** |
| 构建 | `npm ci && npm run type-check && npm run build` → **0 error**；vendor 分包：entry 28 KB(gzip)、element 309 KB、echarts 176 KB、vue 45 KB |
| 部署 | `deploy/Dockerfile.frontend` 多阶段构建，Nginx 托管 + `/api` 反代 + SPA 回退 |
| CI | `frontend` job：安装 → 类型检查 → 构建 → 归档 `frontend-dist` |

> 设计文档与契约均未修改，缺口属"实现未完成"，不是"文档不一致"。

## 8. CI/CD 如何真正跑起来

当前状态：流水线**定义已完成**（`.github/workflows/ci.yml`），但不会自动执行——GitHub Actions 只在**远程仓库收到 push / PR** 时触发。

启用步骤（一次性，约 5 分钟）：

```bash
# 1. 在 GitHub 创建空仓库（不要勾选 README）
git remote add origin git@github.com:<your-org>/ai-shortlink-platform.git
git branch -M main
git push -u origin main

# 2. 打开仓库 Settings → Actions → General，确认允许 Actions
# 3. 可选：Settings → Secrets and variables → Actions 添加 AI_API_KEY
#    （不加也能过 CI：构建与冒烟都不依赖真实 Key）
# 4. 建议开启分支保护：main 要求 build / smoke / contract / frontend 四个 job 通过
```

推送后自动执行五个 job：
| job | 内容 | 失败影响 |
| --- | --- | --- |
| `build` | JDK 21 + `mvn -B -ntp verify` + 归档 jar | 阻断合入 |
| `smoke` | 复用构建产物启动 gateway，等待 `Started GatewayApplication` | 阻断合入（可捕获配置类启动失败） |
| `contract` | 四个 Python 自检脚本（契约 / 工程一致性 / 密钥 PII / 前端调用） | 阻断合入 |
| `frontend` | `npm ci` + `type-check` + `build` + 归档 dist | 阻断合入 |
| `image` | 6 个部署单元运行时镜像构建（仅 push 触发，不推送仓库） | 不阻断，发现问题 |

非 GitHub 平台：`ci.yml` 的五个 job 可直接映射到 Jenkins/GitLab CI，命令本身与平台无关。

## 8.1 脱敏与环境变量注入（本轮加固）

| 项 | 处理 |
| --- | --- |
| 代码/配置中的口令默认值 | 全部移除。`JWT_SECRET`、`SERVICE_TOKEN`、`MYSQL_PASSWORD`、`RABBITMQ_PASSWORD`、`VISITOR_HMAC_SECRET`、`IP_HMAC_SECRET`、`AI_API_KEY` 只接受环境变量，缺失即启动失败（fail-fast） |
| 数据库账号口令 | 从 `00-create-databases.sql` 移出，改由 `05-create-app-users.sh` 按 `MYSQL_APP_PASSWORD` 在容器首次启动时创建；仓库零口令 |
| 编排文件 | `docker-compose.yml` 使用 `${VAR:?message}`，缺失变量直接报错；不再提供 `root/guest/aislp` 等弱默认值 |
| 个人信息 | 文档/测试仅使用 `example.com` 占位邮箱；日志与审计只落 `ipHash`/`visitorHash`，不落明文 IP、UA（`sys_audit_log` 例外字段已在 DB 规范中限定） |
| 自动化扫描 | 新增 `scripts/check_secrets.py`：私钥、云 AK、GitHub/OpenAI Token、明文口令、手机号/身份证/真实邮箱域名；已接入 CI `contract` job |
| 换行 | 新增 `.gitattributes` 统一 LF，避免脚本在 Linux 容器中因 CRLF 失败 |

> 历史提交中曾包含 `root/guest/aislp` 这类**本地占位值**（非真实凭据）。如需彻底清除历史，需 `git filter-repo` 重写并强制推送，属破坏性操作，需单独确认。

## 9. 进入 Beta 测试的入口

```bash
# 0. 前置：Docker Desktop 正常运行（本机守护进程曾异常，需先确认 docker ps 可用）
cp .env.example .env          # 填 7 个必填项（JWT/SERVICE_TOKEN/MYSQL/RABBITMQ/HMAC/AI_API_KEY）
scripts/start.sh              # 构建 7 个镜像并起全栈
scripts/health-check.sh --wait

# 1. 一键造数：Beta 管理员 + 生效/禁用演示链，打印可直接分发的账号
scripts/beta-seed.sh

# 2. 端到端冒烟（8 步：注册→登录→建链→幂等→跳转→404→统计→审计权限）
scripts/smoke-test.sh
```

**Beta 通过标准**（详见 `docs/testing/testing.md` 第 8 节）

| # | 场景 | 期望 |
| --- | --- | --- |
| 1 | 注册 → 登录 → 刷新页面 | 登录态保持，401 自动回登录页 |
| 2 | 建链 → 新窗口访问 | 302 到目标地址 |
| 3 | 禁用后访问 | 410 + `X-Error-Code: LINK_DISABLED` |
| 4 | 同一链接访问 3 次 | PV +3、UV +1 |
| 5 | 管理员审计 | 三域记录可见；单域故障显示 `partial` |
| 6 | AI 对话 | 有 Key 正常回答；无 Key 返回 503 且不影响其他功能 |
| 7 | 并发编辑 | 后保存方收到版本冲突提示 |

**已交付的自动化门禁**：`mvn test`（22 例）、`npm run type-check`、`npm run build`、四个 Python 自检脚本，全部接入 CI（`build` / `frontend` / `contract` / `smoke` / `image`）。
