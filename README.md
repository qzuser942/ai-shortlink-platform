# AI ShortLink Platform

基于 SRS / SAD / DDD / DB / API / TD 六份 **V1.0.0-FROZEN** 设计文档落地的 Maven 多模块工程。
当前状态：**P0（版本锁定 + 工程骨架 + Flyway 迁移 + OpenAPI/事件契约）+ P1（配置字典 + 部署编排 + CI）已完成，可进入编码阶段。**

## 1. 目录结构

```
ai-shortlink-platform/
├── pom.xml                      # 父 POM：版本矩阵、依赖管理、编译插件
├── .env.example                 # 环境变量模板（cp 为 .env 后使用）
├── .github/workflows/ci.yml     # CI：构建/测试 → 契约校验 → 镜像构建
├── frontend/                    # Vue3 + TS + Vite 控制台（见 frontend/README.md）
│   ├── src/views/               # 登录/注册/总览/短链/AI/报告/管理后台
│   ├── src/api/                 # 统一解包与按域接口
│   └── vite.config.ts           # /api 代理到 Gateway
├── backend/                     # 6 个部署单元 + 7 个 common 模块
│   ├── gateway/                 # 8080 统一入口、路由、限流、审计聚合
│   ├── user-service/            # 8081 身份/认证/Token/RBAC（7 张表 + RBAC 初始化数据）
│   ├── link-service/            # 8082 短链接/标签/风险/Outbox（6 张表）
│   ├── redirect-service/        # 8083 短码解析与 302（无 MySQL）
│   ├── analytics-service/       # 8084 事件消费与统计（5 张表）
│   ├── ai-service/              # 8085 AI 会话/建议/报告（5 张表）
│   └── common/
│       ├── common-core/         # 统一响应、错误码、分页、TraceId
│       ├── common-web/          # 响应包装、全局异常、参数校验、服务身份过滤器
│       ├── common-security/     # JWT、BCrypt（user / gateway）
│       ├── common-redis/        # Key 注册表、幂等、限流
│       ├── common-mq/           # 交换机/队列常量、事件信封
│       ├── common-feign/        # 内部调用拦截、超时、熔断
│       └── common-observability/# Actuator、Prometheus、Tracing
├── deploy/                      # 本地/测试环境编排
│   ├── Dockerfile               # 多阶段构建（--build-arg SERVICE=xxx）
│   ├── docker-compose.yml       # 全栈：nginx + 6 部署单元 + mysql/redis/rabbitmq/nacos/prometheus
│   ├── nginx/nginx.conf
│   ├── prometheus/prometheus.yml
│   └── grafana/                 # 数据源与仪表盘 provisioning（自动装载）
│   └── mysql/*.sql              # 建库 + 四库 DDL（与 Flyway V1 逐字节同源）
├── docs/                        # 六份冻结文档 + 机器可读契约
│   ├── requirements/SRS.md
│   ├── architecture/SAD.md
│   ├── domain/DDD.md
│   ├── database/DB-Design.md
│   ├── api/API-Design.md
│   ├── api/openapi/*.yaml       # 6 份 OpenAPI 3.1（含 gateway.yaml）
│   ├── api/events/*.schema.json # 2 份事件 JSON Schema
│   ├── technical-design/TD.md   # 含第 29 章「工程化与 CI/CD 基线」
│   ├── testing/testing.md       # 测试分层与用例映射
│   ├── deployment/config-dictionary.md
│   └── DELIVERY-CHECKLIST.md
└── scripts/
    ├── check_contracts.py       # OpenAPI / 事件 / 配置 / 迁移
    ├── check_workspace.py       # POM / SQL 同源 / 覆盖度 / 账号 / 编排
    ├── check_secrets.py         # 密钥 / 明文口令 / PII 扫描
    ├── check_frontend_contract.py # 前端调用 ↔ OpenAPI 比对
    ├── check_docs_state.py      # 文档状态与实现一致性（过时表述门禁）
    ├── smoke-test.sh            # 联调冒烟（8 步）
    ├── beta-seed.sh             # Beta 造数：管理员 + 演示短链
    ├── start.sh / stop.sh / health-check.sh / backup.sh
```

> `frontend/` 已完成落地（Vue3 + TypeScript + Vite），随 Nginx 一起部署；SAD 16 的页面设计已全部实现。

## 2. 版本矩阵（P0 锁定）

| 组件 | 版本 | 依据 |
| --- | --- | --- |
| JDK | 21 | SRS 9.1、SAD 3.1 |
| Spring Boot | **3.5.10** | SAD 3.1「Spring Boot 3.x，以官方兼容矩阵为准」 |
| Spring Cloud | 2025.0.0 | 与 Boot 3.5 对应 |
| Spring Cloud Alibaba | 2025.0.0.0 | 与 Cloud 2025.0.0 对应 |
| Spring AI | 1.1.0 | Boot 3.5 基线，提供 `ChatClient` |
| MyBatis-Plus | 3.5.7 | SRS 9.1、SAD 3.1、DB 1.3 |
| Flyway | Boot 托管（`flyway-core` + `flyway-mysql`） | DB 15.1 |
| MySQL Driver | `com.mysql:mysql-connector-j`（Boot 托管） | DB 1.3 |
| springdoc-openapi | 2.8.9 | OpenAPI 3.1 输出 |
| maven-compiler-plugin | 3.11.0（固定） | 兼容 Maven 3.6.1+ |
| Vue | 3.5 | SAD 16 前端 |
| Vite | 6.0 | 前端构建与开发代理 |
| TypeScript | 5.7 | 前端类型约束 |
| Element Plus | 2.14 | 前端组件库（表格/表单/弹窗/分页） |
| ECharts | 6.0 | 趋势图（按需引入 LineChart） |

### 决策记录

| 编号 | 决策 | 说明 |
| --- | --- | --- |
| D-01 | Boot 3.2.x → 3.5.10 | Spring AI GA 基线为 Boot 3.4+，3.2.x 无可用版本；已回写 SRS 9.1（C49）、SAD 3.1/24.4（C23）、DDD 21.8（C23）、TD 1.1（27.2-18） |
| D-02 | 前端纳入 V1.0 | Vue3 + TS + Vite 已落地，随 Nginx 同容器部署；原「延后到 V1.1」作废 |
| D-03 | 迁移脚本 `V1__init.sql` + `V2__init_rbac_data.sql` | DB 15.3 建议的多版本命名与 DDL 逐字抽取冲突，实际按"单基线 + 增量"执行；历史脚本禁止修改 |
| D-04 | 内部身份用 `X-Service-Token` + `X-User-Id` | 服务令牌证明调用方可信，`X-User-Id` 只表达"代谁执行"；查询参数不再接受 `ownerUserId`（API 10.5） |

## 3. 快速开始（一键全栈）

```bash
cp .env.example .env          # 必须填写 5 个必填项（见下）
scripts/start.sh              # docker compose up -d --build，然后等待健康检查
scripts/health-check.sh       # 6 个部署单元 /actuator/health
scripts/smoke-test.sh         # 注册→登录→建链→幂等→跳转→404→统计→审计权限
scripts/beta-seed.sh          # Beta 造数：管理员账号 + 演示短链（打印可直接分发）
```

完整的环境依赖、配置逐项说明、数据初始化与排错见
**[`docs/deployment/setup-guide.md`](docs/deployment/setup-guide.md)**（《项目环境搭建与数据初始化手册》）。

**必填环境变量**（代码与镜像中均无默认值，缺失即启动失败）：

| 变量 | 说明 |
| --- | --- |
| `JWT_SECRET` | ≥32 字节随机串，`openssl rand -base64 48` |
| `SERVICE_TOKEN` | 内部接口令牌，六个服务必须一致 |
| `MYSQL_ROOT_PASSWORD` / `MYSQL_APP_PASSWORD` | MySQL root 与四库应用账号口令 |
| `RABBITMQ_PASSWORD` | MQ 口令 |
| `VISITOR_HMAC_SECRET` / `IP_HMAC_SECRET` | 统计匿名化密钥，两者必须不同 |
| `AI_API_KEY` | 非 AI 联调可填占位值 `sk-dummy`（调用返回 503） |

> 本机 3306/6379/5672 已被占用时，改 `.env` 里的 `MYSQL_HOST_PORT` / `REDIS_HOST_PORT` / `RABBITMQ_HOST_PORT` 等宿主端口即可，容器内端口不变。

- 产品首页：`http://localhost/`（介绍页，含控制台 UI 预览）
- 控制台：`http://localhost/app/dashboard`（注册 / 登录在 `/register`、`/login`）
- API 入口：`http://localhost/api/v1/...`（Host 头 `api.aislp.local`）
- 跳转：`curl -i http://localhost/{shortCode}`（Host 头 `s.aislp.local`）
- 停止：`scripts/stop.sh`；连数据卷删除：`scripts/stop.sh --volumes`
- 备份：`scripts/backup.sh`（四个逻辑库 mysqldump）

## 4. 本地 IDE 开发

```bash
docker compose -f deploy/docker-compose.yml up -d mysql redis rabbitmq nacos   # 只起基础设施
mvn -B -DskipTests package                                                     # 要求 Maven ≥ 3.6.3，推荐 3.9.x
java -jar backend/user-service/target/user-service-1.0.0.jar
java -jar backend/link-service/target/link-service-1.0.0.jar
java -jar backend/redirect-service/target/redirect-service-1.0.0.jar
java -jar backend/analytics-service/target/analytics-service-1.0.0.jar
java -jar backend/ai-service/target/ai-service-1.0.0.jar
java -jar backend/gateway/target/aislp-gateway-1.0.0.jar
```

健康检查：`scripts/health-check.sh`（在容器内探测 8080–8085 的 `/actuator/health`）。
业务服务默认不发布宿主机端口（SAD 15.4），本机只暴露 `80 / 3306 / 6379 / 5672 / 8848 / 9090 / 3000`。
可观测性：Prometheus `http://localhost:9090`、Grafana `http://localhost:3000`（口令由 `GRAFANA_ADMIN_PASSWORD` 注入，预置数据源与「AI ShortLink · 运行总览」仪表盘）。
数据库账号：`aislp_user` / `aislp_link` / `aislp_analytics` / `aislp_ai`（口令由 `MYSQL_APP_PASSWORD` 注入）。

前端单独开发（后端已在跑）：

```bash
cd frontend && npm install && npm run dev    # http://localhost:5173，/api 代理到 8080
```

## 5. 自检

```bash
python scripts/check_contracts.py         # OpenAPI 语法/引用/统一响应体/事件 Schema/配置必需键/迁移表数
python scripts/check_workspace.py         # POM 结构/SQL 同源/端点覆盖/配置字典登记/数据源账号/编排挂载
python scripts/check_secrets.py           # 密钥 / 明文口令 / PII 扫描
python scripts/check_frontend_contract.py # 前端 37 条调用 ↔ 71 个契约端点
```

当前结果：

```
OpenAPI: PASS（6 份，73 个 operation，$ref 全解析，operationId 全局唯一）
事件 Schema: PASS（2 份，信封必填 7 项）
服务配置: PASS（6 份，0 缺失键）
迁移脚本: PASS（7 + 6 + 5 + 5 = 23）
ALL_OK

POM / SQL 同源 / 端点覆盖 / 配置字典 / 数据源账号 / 编排挂载：ALL_OK
密钥与 PII：ALL_OK（169 个文本文件）
前端 ↔ 契约：ALL_OK（37 条调用全部命中）
```

## 6. CI/CD

| 阶段 | 实现 | 位置 |
| --- | --- | --- |
| 构建与测试 | `mvn -B -ntp verify`（JDK 21，Maven 缓存） | `.github/workflows/ci.yml` |
| 前端构建 | `npm ci && npm run type-check && npm run build`（Node 22） | 同上 `frontend` job |
| 契约与一致性 | 四个 Python 自检脚本（含密钥/PII、前端调用比对） | 同上 `contract` job |
| 网关冒烟 | 复用构建产物启动 Gateway，等待 `Started GatewayApplication` | 同上 `smoke` job |
| 镜像构建 | `deploy/Dockerfile` / `Dockerfile.runtime` / `Dockerfile.frontend` | 同上 `image` job |
| 全栈 E2E | `docker compose up` → `beta-seed.sh`（校验 302/410）→ `smoke-test.sh`（手动触发） | `.github/workflows/e2e.yml` |
| 部署 | `docker compose up -d`（全栈）+ 健康检查脚本 | `deploy/`、`scripts/` |

门禁：三个 job 全绿才合入 `main`。测试代码随编码同步补齐（用例映射见 `docs/testing/testing.md`）。

## 7. 与设计文档的对应关系

| 文档要求 | 落地位置 |
| --- | --- |
| 6 个部署单元、13 个 Maven 模块（SAD 22.1） | `pom.xml` modules、`backend/*` |
| 23 张表 DDL（DB 21.1） | `backend/*/src/main/resources/db/migration/V1__init.sql` |
| RBAC 初始数据（DB 4.9、15.3） | `backend/user-service/.../V2__init_rbac_data.sql` |
| 外部 + 内部接口（API 5–11 章） | `docs/api/openapi/*.yaml`（73 个 operation） |
| 事件契约（API 11 章） | `docs/api/events/*.schema.json` |
| 配置项（SAD 22.2） | 各 `application.yml` + `docs/deployment/config-dictionary.md` |
| 部署与运维（SAD 15、SRS 31） | `deploy/`、`scripts/` |
| 工程化与 CI/CD（TD 29） | `.github/workflows/ci.yml` |

## 8. 已知边界

- **代码**：主链路已实现（认证、短链 CRUD、跳转、统计消费与查询、AI 对话/建议/报告）。尚未实现：网关审计聚合、网关限流、RBAC 管理端、审计落库、Token 用量。清单见 `docs/DELIVERY-CHECKLIST.md` 7.2。
- **测试**：`src/test` 尚未建立；CI 已就位，首个用例落地即生效。
- **AI**：无有效 `AI_API_KEY` 时 ai-service 的模型调用会降级为 503，前端会提示「模型暂不可用」。
- **前端**：已实现登录、总览、短链、AI 对话、报告、管理后台；未做移动端专属布局（侧栏在窄屏自动收窄）。
- **运行**：完整联调需 Docker Desktop 运行中（`scripts/start.sh`）。
