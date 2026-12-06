# 项目环境搭建与数据初始化手册

| 项 | 内容 |
| --- | --- |
| 文档版本 | v1.0.0（2026-12-06） |
| 适用代码 | `main` 分支，20+ 提交之后的完整实现（含前端 Vue3） |
| 适用读者 | 本地开发、测试、Beta 组织者、运维 |
| 关联文档 | `SRS` 第 31 章、`SAD` 第 15 章、`TD` 第 29 章、`docs/deployment/config-dictionary.md`、`docs/testing/testing.md` |

> **安全声明（务必先读）**
> 1. 本文档中的 `JWT_SECRET`、`SERVICE_TOKEN`、`VISITOR_HMAC_SECRET`、`IP_HMAC_SECRET` 示例值**仅用于本地开发与联调**，可直接复制运行；**生产环境必须重新生成**（第 5.2 节）。
> 2. 数据库、RabbitMQ 的**口令不提供任何真实值**，一律写作 `<自行设置>` 占位符；第 3.3 节给出一条命令，自动生成强随机口令并写入 `.env`。
> 3. `.env` 已被 `.gitignore` 忽略，禁止提交；仓库中不存在任何可用凭据。

---

## 1. 环境依赖与版本要求

### 1.1 硬件建议

| 使用方式 | CPU | 内存 | 磁盘 | 说明 |
| --- | --- | --- | --- | --- |
| 全栈 Docker（推荐） | 4 核 | ≥ 8 GB | ≥ 15 GB | 7 个容器（6 服务 + Nginx）+ 4 个中间件 |
| 仅基础设施 + IDE 跑服务 | 4 核 | ≥ 8 GB | ≥ 10 GB | 中间件容器 + 本地 JVM 进程 |
| 只做前端 | 2 核 | ≥ 4 GB | ≥ 5 GB | 需要后端已在运行 |

### 1.2 软件清单

| 软件 | 最低版本 | 推荐版本 | 用途 | 自检命令 |
| --- | --- | --- | --- | --- |
| JDK | 21 | Temurin 21 | 编译与运行后端 | `java -version` |
| Maven | 3.6.3 | 3.9.x | 构建 13 个模块 | `mvn -v` |
| Node.js | 20 | 22 LTS | 前端构建 | `node -v` |
| npm | 10 | 11.x | 前端依赖 | `npm -v` |
| Docker Engine | 24 | 27+ | 容器运行时 | `docker version` |
| Docker Compose | v2.20 | v2.30+ | 编排 | `docker compose version` |
| Git | 2.30 | 2.40+ | 拉取代码（需 LF） | `git --version` |
| Python | 3.9 | 3.11+ | 四个自检脚本（依赖 PyYAML） | `python scripts/check_contracts.py` |
| curl | 7.68 | 8.x | 健康检查、冒烟 | `curl --version` |
| openssl | 1.1.1 | 3.x | 生成密钥与口令 | `openssl version` |
| mysql 客户端（可选） | 8.0 | 8.0 | 手工查库 | `mysql --version` |

**Windows 用户**：`scripts/*.sh` 需要 **Git Bash** 或 **WSL2** 执行；PowerShell 无法直接运行这些脚本。Docker Desktop 需开启 WSL2 后端。

### 1.3 端口占用

| 端口 | 组件 | 是否对宿主机开放 | 覆盖变量 |
| --- | --- | --- | --- |
| 80 | Nginx（前端 + `/api` 反代 + 跳转域名） | 是 | `NGINX_HOST_PORT` |
| 3306 | MySQL | 是 | `MYSQL_HOST_PORT` |
| 6379 | Redis | 是 | `REDIS_HOST_PORT` |
| 5672 / 15672 | RabbitMQ / 控制台 | 是 | `RABBITMQ_HOST_PORT` / `RABBITMQ_CONSOLE_PORT` |
| 8848 / 9848 | Nacos HTTP / gRPC | 是 | `NACOS_HOST_PORT` / `NACOS_GRPC_PORT` |
| 9090 | Prometheus | 是 | `PROMETHEUS_HOST_PORT` |
| 3000 | Grafana | 是 | `GRAFANA_HOST_PORT` |
| 8080–8085 | 6 个业务服务 | **否**（SAD 15.4：业务服务不直接暴露宿主机端口，统一经 Nginx） | — |

> 端口被占用时：先改 `.env` 中的 `*_HOST_PORT`，再 `scripts/stop.sh && scripts/start.sh`。**8080–8085 不可改**，它们只存在于容器网络内。

### 1.4 技术版本矩阵（与父 POM 一致）

| 组件 | 版本 | 组件 | 版本 |
| --- | --- | --- | --- |
| Spring Boot | 3.5.10 | Spring Cloud | 2025.0.0 |
| Spring Cloud Alibaba | 2025.0.0.0 | Spring AI | 1.1.0 |
| MyBatis-Plus | 3.5.7 | MySQL | 8.0 |
| Redis | 7 | RabbitMQ | 3.13 |
| Nacos | 2.4 | Vue / Vite | 3.5 / 6.0 |
| Element Plus / ECharts | 2.14 / 6.0 | TypeScript | 5.7 |

---

## 2. 运行单元与目录

### 2.1 六个部署单元

| 模块 | 容器内端口 | 数据库 | 职责 | 健康检查 |
| --- | --- | --- | --- | --- |
| `gateway` | 8080 | 无 | 路由、JWT 鉴权、限流、审计聚合 | `/actuator/health` |
| `user-service` | 8081 | `shortlink_user` | 注册登录、RBAC、审计 | 同上 |
| `link-service` | 8082 | `shortlink_link` | 短链 CRUD、标签、风险、Outbox | 同上 |
| `redirect-service` | 8083 | 无 | 短码解析与 302、缓存、访问事件 | 同上 |
| `analytics-service` | 8084 | `shortlink_analytics` | 访问事件消费、统计查询 | 同上 |
| `ai-service` | 8085 | `shortlink_ai` | 对话、建链建议、报告 | 同上 |

另有 7 个 `common-*` 模块（core / web / security / redis / mq / feign / observability），不打成独立进程。

### 2.2 关键目录

```text
ai-shortlink-platform/
├── backend/                 # 6 个部署单元 + backend/common/*
├── frontend/                # Vue3 控制台（Vite）
├── deploy/
│   ├── docker-compose.yml   # 全栈编排（项目名 aislp）
│   ├── Dockerfile           # 后端多阶段构建（源码 → 镜像）
│   ├── Dockerfile.runtime   # 复用已构建 jar 的轻量镜像（CI 用）
│   ├── Dockerfile.frontend  # Node 构建 → Nginx
│   ├── nginx/ prometheus/   # 边缘与监控配置
│   └── mysql/               # 初始化 SQL 与账号脚本
├── scripts/                 # 启停、健康检查、冒烟、造数、自检
├── docs/                    # SRS/SAD/DDD/DB/API/TD + 本手册
└── .env.example             # 环境变量模板（复制为 .env）
```

### 2.3 数据归属

四库独立、禁止跨库访问：

| 库 | 表数 | 归属服务 |
| --- | --- | --- |
| `shortlink_user` | 7 | user-service |
| `shortlink_link` | 6 | link-service |
| `shortlink_analytics` | 5 | analytics-service |
| `shortlink_ai` | 5 | ai-service |

合计 **23 张表**；`redirect-service` 不持有数据库。

---

## 3. 配置项与 `.env` 生成

### 3.1 配置的三层来源与优先级

| 层级 | 载体 | 优先级 | 说明 |
| --- | --- | --- | --- |
| 环境变量 | `.env` → Compose → 容器 | **最高** | 密钥、口令只允许走这一层 |
| 配置中心 | Nacos（`optional:nacos:` 可选导入） | 中 | 业务开关/限流/超时；Nacos 不可用不阻断启动 |
| 本地默认值 | 各服务 `application.yml` | 最低 | 非敏感项（端口、超时、线程数等） |

> 环境变量改名后必须重建容器：`scripts/stop.sh && scripts/start.sh`（`docker compose up -d` 会检测到环境变化并 recreate）。

### 3.2 关键配置项总表

标注 **★** 的为敏感项：示例值仅限本地/联调，生产必须重新生成。

| 变量 | 用途 | 生效范围 | 必填 | 示例值 / 占位符 |
| --- | --- | --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | 运行环境标识 | 6 个服务 | 是 | `local`（可选 `test` / `prod`） |
| `TRACE_SAMPLING` | 链路采样率 0–1 | 6 个服务 | 否 | `0.1` |
| `MYSQL_HOST_PORT` | MySQL 宿主机端口 | mysql 容器 | 否 | `3306` |
| `MYSQL_HOST` | 数据库地址 | 4 个有库服务 | 是 | 容器内 `mysql`；IDE 运行填 `127.0.0.1` |
| `MYSQL_PORT` | 数据库端口 | 同上 | 是 | `3306` |
| `MYSQL_ROOT_PASSWORD` ★ | MySQL root 口令（仅初始化/运维用） | mysql 容器 | 是 | `<自行设置>` |
| `MYSQL_APP_PASSWORD` ★ | 四个应用账号的统一口令 | mysql + 4 个服务 | 是 | `<自行设置>` |
| `MYSQL_USER` | 应用账号名 | 4 个服务 | 由 Compose 固定 | `aislp_user` / `aislp_link` / `aislp_analytics` / `aislp_ai`，**无需写入 .env** |
| `REDIS_HOST` / `REDIS_PORT` | 缓存地址 | gateway / user / link / redirect / ai | 是 | `127.0.0.1` / `6379`（容器内为 `redis`） |
| `REDIS_HOST_PORT` | Redis 宿主机端口 | redis 容器 | 否 | `6379` |
| `REDIS_PASSWORD` | Redis 口令 | 5 个用 Redis 的服务 | 否 | 留空表示无口令 |
| `RABBITMQ_HOST` / `RABBITMQ_PORT` | MQ 地址 | link / redirect / analytics | 是 | `127.0.0.1` / `5672`（容器内 `rabbitmq`） |
| `RABBITMQ_USER` | MQ 账号 | 同上 + rabbitmq 容器 | 否 | `guest` |
| `RABBITMQ_PASSWORD` ★ | MQ 口令 | 同上 | 是 | `<自行设置>` |
| `RABBITMQ_HOST_PORT` / `RABBITMQ_CONSOLE_PORT` | MQ 宿主端口 / 控制台 | rabbitmq 容器 | 否 | `5672` / `15672` |
| `NACOS_ADDR` | 注册与配置中心地址 | 6 个服务 | 否 | `127.0.0.1:8848`（容器内 `nacos:8848`） |
| `NACOS_HOST_PORT` / `NACOS_GRPC_PORT` | Nacos 宿主端口 | nacos 容器 | 否 | `8848` / `9848` |
| `NGINX_HOST_PORT` | 入口端口 | nginx | 否 | `80` |
| `PROMETHEUS_HOST_PORT` | 监控端口 | prometheus | 否 | `9090` |
| `GRAFANA_HOST_PORT` | 可视化端口 | grafana | 否 | `3000` |
| `GRAFANA_ADMIN_USER` | Grafana 管理员用户名 | grafana | 否 | `admin` |
| `GRAFANA_ADMIN_PASSWORD` | Grafana 管理员口令，**自行设置** | grafana | **是** | `<自行设置>` |
| `JWT_SECRET` ★ | JWT 签名密钥，**≥32 字节**，gateway 与 user 必须一致 | gateway / user | 是 | `dev-jwt-secret-2026-4f8b2c9d1e6a7b3f5c0d9e2a` |
| `SERVICE_TOKEN` ★ | 内部接口 `X-Service-Token`，**六个服务必须一致** | 全部 | 是 | `dev-service-token-2026-8a2f4c6e1b3d5a7c` |
| `SHORTLINK_BASE_URL` | 生成短链时的域名前缀 | link / redirect | 是 | 本地 `http://localhost`；线上 `https://s.example.com` |
| `STAT_ZONE` | 统计归集时区 | analytics | 是 | `Asia/Shanghai` |
| `VISITOR_HMAC_SECRET` ★ | UV 访客标识密钥，与下一个**必须不同** | analytics | 是 | `dev-visitor-hmac-2026-9c1d4e7a` |
| `IP_HMAC_SECRET` ★ | IP 匿名化密钥 | analytics | 是 | `dev-ip-hmac-2026-5e7a2b9f` |
| `AI_BASE_URL` | 模型供应商地址 | ai | 是 | `https://api.openai.com` |
| `AI_API_KEY` ★ | 模型密钥；未配置时 AI 接口返回 503 | ai | 是 | 联调用 `sk-dummy`；真实值 `<自行申请>` |
| `AI_MODEL` | 模型名 | ai | 否 | `gpt-4o-mini` |
| `AI_TIMEOUT_MS` | 单次调用超时（毫秒） | ai | 否 | `15000` |
| `AI_DAILY_QUOTA` | 每用户每日调用上限 | ai | 否 | `200` |
| `RETENTION_AUTH_AUDIT_DAYS` | 认证审计保留天数 | user | 否 | `180` |
| `RETENTION_VISIT_EVENT_DAYS` | 访问明细保留天数 | analytics | 否 | `365` |
| `RETENTION_DAILY_STATS_DAYS` | 日聚合保留天数 | analytics | 否 | `1095` |
| `RETENTION_AI_CONVERSATION_DAYS` | AI 会话保留天数 | ai | 否 | `90` |
| `RETENTION_AI_REQUEST_LOG_DAYS` | AI 调用日志保留天数 | ai | 否 | `180` |
| `RETENTION_OUTBOX_PUBLISHED_DAYS` | 已发布 Outbox 保留天数 | link | 否 | `7` |
| `VITE_API_BASE` | 前端 API 前缀（构建期） | 前端 | 否 | `/api/v1` |
| `VITE_GATEWAY_URL` | 前端开发代理目标（仅 dev） | 前端 | 否 | `http://127.0.0.1`（IDE 跑 Gateway 时 `http://127.0.0.1:8080`） |

> `RETENTION_*` 六个变量目前**仅在配置中登记**：V1.0 未实现定时清理任务，写入后不会自动删数据（见第 8.3 节）。

### 3.3 一键生成 `.env`（可复制执行）

在仓库根目录执行（Git Bash / WSL / macOS / Linux）：

```bash
cd ai-shortlink-platform

gen() { openssl rand -base64 32 | tr -d '\n' | tr '/+' '_-'; }

read -rsp "MySQL root 口令（直接回车则自动生成）: " MYSQL_ROOT_PASSWORD; echo
[ -z "${MYSQL_ROOT_PASSWORD}" ] && MYSQL_ROOT_PASSWORD="$(gen)"
read -rsp "MySQL 应用账号口令（直接回车则自动生成）: " MYSQL_APP_PASSWORD; echo
[ -z "${MYSQL_APP_PASSWORD}" ] && MYSQL_APP_PASSWORD="$(gen)"
read -rsp "RabbitMQ 口令（直接回车则自动生成）: " RABBITMQ_PASSWORD; echo
[ -z "${RABBITMQ_PASSWORD}" ] && RABBITMQ_PASSWORD="$(gen)"

cat > .env <<EOF
SPRING_PROFILES_ACTIVE=local
TRACE_SAMPLING=0.1
MYSQL_HOST_PORT=3306
MYSQL_HOST=127.0.0.1
MYSQL_PORT=3306
MYSQL_ROOT_PASSWORD=${MYSQL_ROOT_PASSWORD}
MYSQL_APP_PASSWORD=${MYSQL_APP_PASSWORD}
REDIS_HOST_PORT=6379
REDIS_HOST=127.0.0.1
REDIS_PORT=6379
REDIS_PASSWORD=
RABBITMQ_HOST_PORT=5672
RABBITMQ_CONSOLE_PORT=15672
RABBITMQ_HOST=127.0.0.1
RABBITMQ_PORT=5672
RABBITMQ_USER=guest
RABBITMQ_PASSWORD=${RABBITMQ_PASSWORD}
NACOS_HOST_PORT=8848
NACOS_GRPC_PORT=9848
NACOS_ADDR=127.0.0.1:8848
NGINX_HOST_PORT=80
PROMETHEUS_HOST_PORT=9090
GRAFANA_HOST_PORT=3000
GRAFANA_ADMIN_USER=admin
GRAFANA_ADMIN_PASSWORD=<自行设置强口令>
JWT_SECRET=$(gen)
SERVICE_TOKEN=$(gen)
SHORTLINK_BASE_URL=http://localhost
STAT_ZONE=Asia/Shanghai
VISITOR_HMAC_SECRET=$(gen)
IP_HMAC_SECRET=$(gen)
AI_BASE_URL=https://api.openai.com
AI_API_KEY=sk-dummy
AI_MODEL=gpt-4o-mini
AI_TIMEOUT_MS=15000
AI_DAILY_QUOTA=200
RETENTION_AUTH_AUDIT_DAYS=180
RETENTION_VISIT_EVENT_DAYS=365
RETENTION_DAILY_STATS_DAYS=1095
RETENTION_AI_CONVERSATION_DAYS=90
RETENTION_AI_REQUEST_LOG_DAYS=180
RETENTION_OUTBOX_PUBLISHED_DAYS=7
EOF

chmod 600 .env
echo "[OK] 已生成 .env（权限 600）。要接入真实模型，请把 AI_API_KEY 改成实际 Key。"
```

执行后自检（应全部打印非空）：

```bash
grep -E '^(JWT_SECRET|SERVICE_TOKEN|IP_HMAC_SECRET)=' .env
awk -F= '/^JWT_SECRET=/{print "JWT_SECRET 长度:", length($2)}' .env   # 需 ≥ 32
```

> 若 `.env` 已存在，上面的 `cat > .env` 会覆盖；需要保留时先 `mv .env .env.bak`。

### 3.4 单服务本地运行（IDE）时的变量

IDE 直接跑 `*Application` 时，需要与 Compose 等价的环境变量。最少集合：

```
SPRING_PROFILES_ACTIVE=local
MYSQL_HOST=127.0.0.1   MYSQL_PORT=3306   MYSQL_PASSWORD=<MYSQL_APP_PASSWORD>
REDIS_HOST=127.0.0.1   REDIS_PORT=6379
RABBITMQ_HOST=127.0.0.1 RABBITMQ_USER=guest RABBITMQ_PASSWORD=<RABBITMQ_PASSWORD>   # link/redirect/analytics
NACOS_ADDR=127.0.0.1:8848
JWT_SECRET=<与 .env 相同>   SERVICE_TOKEN=<与 .env 相同>                            # gateway/user
VISITOR_HMAC_SECRET=<与 .env 相同> IP_HMAC_SECRET=<与 .env 相同>                     # analytics
AI_API_KEY=sk-dummy                                                                 # ai
```

IDEA：`Run → Edit Configurations → Environment variables` 粘贴上述键值（或使用 EnvFile 插件指向 `.env`）。

---

## 4. 数据初始化

### 4.1 Compose 首次启动自动完成的事

MySQL 容器**仅在数据卷为空时**按文件名顺序执行 `deploy/mysql/`：

| 顺序 | 文件 | 作用 |
| --- | --- | --- |
| 00 | `00-create-databases.sql` | 创建 4 个库（utf8mb4_0900_ai_ci） |
| 05 | `05-create-app-users.sh` | 按 `MYSQL_APP_PASSWORD` 创建 4 个账号并授予本库权限 |
| 10 | `user.sql` | `shortlink_user` 7 张表 |
| 20 | `link.sql` | `shortlink_link` 6 张表 |
| 30 | `analytics.sql` | `shortlink_analytics` 5 张表 |
| 40 | `ai.sql` | `shortlink_ai` 5 张表 |

同时，各服务启动时执行 Flyway：

| 服务 | 迁移 | 内容 |
| --- | --- | --- |
| user-service | `V1__init.sql` | 建 7 张表 |
| user-service | `V2__init_rbac_data.sql` | 2 个角色（ROLE_USER / ROLE_ADMIN）+ 15 条权限 + 关联 |
| link-service | `V1__init.sql` | 建 6 张表 |
| analytics-service | `V1__init.sql` | 建 5 张表 |
| ai-service | `V1__init.sql` | 建 5 张表 |

四个服务均配置 `baseline-on-migrate=true`：库中已有同名表时打基线，`V2+` 继续增量执行，因此「Compose 初始化脚本」与「Flyway」不会互相报错。

### 4.2 账号与授权

| 账号 | 可访问库 | 权限 |
| --- | --- | --- |
| `aislp_user` | `shortlink_user` | SELECT/INSERT/UPDATE/DELETE/CREATE/ALTER/INDEX/DROP/REFERENCES |
| `aislp_link` | `shortlink_link` | 同上 |
| `aislp_analytics` | `shortlink_analytics` | 同上 |
| `aislp_ai` | `shortlink_ai` | 同上 |

> 四个账号共用一个口令（`MYSQL_APP_PASSWORD`），仅为本地/测试便利；生产应拆分为四个不同口令（见 5.2）。

### 4.3 初始化结果验证

```bash
# 1) 四个库是否创建
docker compose --env-file .env -f deploy/docker-compose.yml exec -T mysql \
  mysql -uroot -p"$(grep '^MYSQL_ROOT_PASSWORD=' .env | cut -d= -f2)" -e "SHOW DATABASES LIKE 'shortlink%';"

# 2) 每库表数量（期望 7 / 6 / 5 / 5）
for db in user link analytics ai; do
  n=$(docker compose --env-file .env -f deploy/docker-compose.yml exec -T mysql \
    mysql -uroot -p"$(grep '^MYSQL_ROOT_PASSWORD=' .env | cut -d= -f2)" -N -e \
    "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='shortlink_${db}';")
  echo "shortlink_${db}: ${n}"
done

# 3) RBAC 初始数据（期望 2 个角色、15 条权限）
docker compose --env-file .env -f deploy/docker-compose.yml exec -T mysql \
  mysql -uroot -p"$(grep '^MYSQL_ROOT_PASSWORD=' .env | cut -d= -f2)" -e \
  "USE shortlink_user; SELECT COUNT(*) AS roles FROM sys_role; SELECT COUNT(*) AS perms FROM sys_permission;"
```

预期：`roles=2`、`perms=15`；四库表数 `7/6/5/5`。

### 4.4 不使用 Docker 的手工初始化

1. 建库（顺序无关）：

```sql
CREATE DATABASE IF NOT EXISTS shortlink_user      DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS shortlink_link      DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS shortlink_analytics DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS shortlink_ai        DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
```

2. 建账号（口令自行替换，与 `.env` 的 `MYSQL_APP_PASSWORD` 一致）：

```sql
CREATE USER IF NOT EXISTS 'aislp_user'@'%'      IDENTIFIED BY '<MYSQL_APP_PASSWORD>';
CREATE USER IF NOT EXISTS 'aislp_link'@'%'      IDENTIFIED BY '<MYSQL_APP_PASSWORD>';
CREATE USER IF NOT EXISTS 'aislp_analytics'@'%' IDENTIFIED BY '<MYSQL_APP_PASSWORD>';
CREATE USER IF NOT EXISTS 'aislp_ai'@'%'        IDENTIFIED BY '<MYSQL_APP_PASSWORD>';
GRANT ALL ON shortlink_user.*      TO 'aislp_user'@'%';
GRANT ALL ON shortlink_link.*      TO 'aislp_link'@'%';
GRANT ALL ON shortlink_analytics.* TO 'aislp_analytics'@'%';
GRANT ALL ON shortlink_ai.*        TO 'aislp_ai'@'%';
FLUSH PRIVILEGES;
```

3. **不需要手工建表**：启动服务时 Flyway 会自动执行 `V1`（user 还会执行 `V2`）。

### 4.5 重置、备份与恢复

| 操作 | 命令 | 说明 |
| --- | --- | --- |
| 停止（保留数据） | `scripts/stop.sh` | 数据卷保留 |
| 彻底重置 | `scripts/stop.sh --volumes` | 输入 `YES` 确认，删除全部数据卷；下次启动重新初始化 |
| 备份四库 | `scripts/backup.sh` | 输出到 `backups/<时间戳>/`，每库一个 `.sql.gz` |
| 恢复单库 | `gunzip -c backups/<ts>/shortlink_link.sql.gz \| docker compose --env-file .env -f deploy/docker-compose.yml exec -T mysql mysql -uroot -p"$MYSQL_ROOT_PASSWORD" shortlink_link` | 先 `stop.sh` 应用服务，避免写入冲突 |

---

## 5. 各环境配置说明

### 5.1 三套环境对照

| 维度 | local（开发） | test（测试/Beta） | prod（生产） |
| --- | --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | `local` | `test` | `prod` |
| 编排 | `deploy/docker-compose.yml` 全栈 | 同左，独立主机 | 建议 Kubernetes 或独立 VM 编排 |
| MySQL | 单实例 4 库 | 单实例 4 库 | 每库独立实例或独立集群 + 只读副本 |
| Redis | 无口令 | 口令 + 独立实例 | 哨兵/集群 + 口令 + TLS |
| RabbitMQ | `guest` | 独立用户 | 独立 vhost + 独立用户 + TLS |
| Nacos | 单机 | 单机 | 3 节点集群 + 持久化 |
| 密钥来源 | `.env`（本手册第 3.3 节） | CI/CD Secret 或 Vault | KMS / Secrets Manager，按服务拆分 |
| `JWT_SECRET` | 示例值可用 | 必须重新生成 | 必须重新生成，定期轮换（轮换需 gateway+user 同步） |
| `AI_API_KEY` | `sk-dummy` 即可 | 真实 Key（限额） | 真实 Key（独立配额与告警） |
| `TRACE_SAMPLING` | `0.1` | `0.3` | `0.05–0.1`（按流量） |
| 日志级别 | `INFO` | `INFO` | `INFO`（错误进集中日志，不含 PII） |
| 对外端口 | 80 | 80（或 8080） | **仅 80/443**；跳转域名独立证书 |
| TLS | 不需要 | 建议 | 必须（Nginx 443 + HSTS） |
| 备份 | 不需要 | 每日 | 每日全量 + binlog 增量，异地保存 |
| 数据保留 | 默认值 | 按需缩短 | 按合规要求（`RETENTION_*`，当前需外部定时任务实现） |

### 5.2 生产加固清单（8 项，逐条落实）

1. **重新生成全部密钥**：`openssl rand -base64 48`；四个账号口令拆分为四个不同值。
2. **`JWT_SECRET` 与 `SERVICE_TOKEN` 全局唯一**，写入密钥管理服务，不进镜像、不进 Git、不进日志。
3. **数据库最小权限**：应用账号只授予本库 DML + Flyway 所需 DDL；root 仅用于初始化。
4. **不暴露 8080–8085**：只保留 Nginx 80/443；跳转域名与 API 域名分离证书。
5. **Nacos 鉴权**：开启 `NACOS_AUTH_ENABLE` 并配置 token；业务配置与密钥分离（密钥仍走环境变量）。
6. **限流与配额**：确认 `app.rate-limit.enabled=true`，按容量设定 `default-qps`；AI 侧设置 `AI_DAILY_QUOTA`。
7. **备份与恢复演练**：`scripts/backup.sh` 改造成定时任务，至少演练一次恢复。
8. **可观测性**：Prometheus 抓取 6 个 `/actuator/prometheus`；对 5xx、跳转 P99、AI 失败率设告警。

---

## 6. 服务启动与验证

### 6.1 全栈启动（5 步）

```bash
# 1) 生成 .env（或按第 3.3 节）
ls -l .env

# 2) 启动（首次会构建 7 个镜像，约 5–10 分钟）
scripts/start.sh

# 3) 健康检查（脚本会在容器内探测 8080–8085）
scripts/health-check.sh --wait

# 4) 造 Beta 账号与演示链
scripts/beta-seed.sh

# 5) 端到端冒烟
scripts/smoke-test.sh
```

`scripts/start.sh` 的行为：校验 `docker`/`compose` → 缺 `.env` 时从模板复制 → **校验 7 个必填项是否为占位值**（是则直接失败并列出缺项）→ `docker compose --env-file .env -f deploy/docker-compose.yml up -d --build` → 调用健康检查。

可选模式：`scripts/start.sh infra` 只启动 MySQL/Redis/RabbitMQ/Nacos（用于 IDE 内跑服务）。

### 6.2 健康检查与端口

| 检查目标 | 命令 | 期望 |
| --- | --- | --- |
| 6 个服务 | `scripts/health-check.sh` | 6 行 `[UP  ]`，最后 `---- ALL SERVICES UP ----` |
| 等待就绪 | `scripts/health-check.sh --wait --timeout 300` | 每 5s 重试，超时退出 1 |
| 入口 | `curl -I http://localhost` | `HTTP/1.1 200` |
| 跳转入口 | `curl -i -H 'Host: s.aislp.local' http://localhost/<短码>` | `302` + `Location` |
| 监控 | `curl -s http://localhost:9090/-/healthy` | `Prometheus Server is Healthy.` |
| 可视化 | `curl -s http://localhost:3000/api/health` | `{"database":"ok"}`；Grafana 11.3.0 通过 `deploy/grafana/provisioning` 自动装载数据源 `Prometheus`（`http://prometheus:9090`）与仪表盘「AI ShortLink · 运行总览」（`deploy/grafana/dashboards/aislp-overview.json`） |

### 6.3 验证清单

| # | 步骤 | 命令 / 操作 | 期望 |
| --- | --- | --- | --- |
| 1 | 注册 | 页面 `/register` 或 `smoke-test.sh` 第 1 步 | 201，`data.userId` 有值 |
| 2 | 登录 | 页面 `/login` | 跳转总览，右上角显示用户名 |
| 3 | 建链 | 页面「短链接 → 新建」 | 201，返回 7 位短码 |
| 4 | 跳转 | 新窗口访问 `http://localhost/<短码>` | 302 到目标地址 |
| 5 | 幂等 | 同 `Idempotency-Key` 重放（`smoke-test.sh` 第 4 步） | 返回同一短码 |
| 6 | 404 | 访问不存在的短码 | 404 + `X-Error-Code: LINK_NOT_FOUND` |
| 7 | 410 | 访问已禁用短码 | 410 + `X-Error-Code: LINK_DISABLED` |
| 8 | 统计 | 总览页选 7 天 | PV/UV 增长，趋势图有数据点 |
| 9 | 审计 | 管理员 → 管理后台 → 审计日志 | 三域记录可见；单域故障显示 `partial` |
| 10 | AI | 管理后台同一账号 → AI 助手提问 | 有 Key 返回答案；无 Key 提示 503 |

### 6.4 停止、日志与备份

```bash
scripts/stop.sh                     # 停止，保留数据
scripts/stop.sh --volumes           # 停止并删除数据卷（危险）
docker compose --env-file .env -f deploy/docker-compose.yml ps
docker compose --env-file .env -f deploy/docker-compose.yml logs -f --tail=200 gateway
docker compose --env-file .env -f deploy/docker-compose.yml logs -f link-service
scripts/backup.sh                   # 备份四库
```

---

## 7. 常见问题排查

| 现象 | 根因 | 处置 |
| --- | --- | --- |
| `required variable X is missing` | `.env` 缺项，或未带 `--env-file` | 用第 3.3 节重新生成；脚本内已统一带 `--env-file .env` |
| `start.sh` 报「必填项仍为占位值」 | 直接复制模板未替换 | 按提示逐项替换，或改用 3.3 节一键生成 |
| `bind: address already in use` | 端口被占用（80/3306/6379/5672/8848） | 改 `.env` 的 `*_HOST_PORT`；或释放占用进程 |
| 健康检查全 `[DOWN]` | 应用未起、DB 连不上、密码错 | `docker compose logs <svc>` 看首个异常；多为 `Access denied` |
| `Access denied for user 'aislp_user'` | `MYSQL_APP_PASSWORD` 与建账号时不一致（改了 `.env` 未重置数据卷） | `scripts/stop.sh --volumes` 后重启 |
| Flyway `checksum mismatch` | 修改了已执行过的 `V1__init.sql` | 禁止改历史脚本；新建 `V3__xxx.sql`。已错可 `flyway repair` 或重置卷 |
| Gateway 启动失败 `Property 'spring.cloud.gateway.routes'` | 使用了旧版路由前缀 | 本项目已迁移到 `spring.cloud.gateway.server.webflux.routes`，不要改回 |
| 所有接口 401 | `JWT_SECRET` 在 gateway 与 user-service 不一致 | 统一 `.env` 后重建两个容器 |
| 登录后立即被踢回登录页 | 前端 Token 过期或时钟偏差 | 检查主机时间；清 localStorage 重登 |
| 跳转 404 但链接确实存在 | 短码大小写不符（`utf8mb4_0900_bin` 大小写敏感） | 精确复制短码 |
| 跳转 410 且 `X-Error-Code=LINK_EXPIRED` | 已过 `expire_at` | 修改过期时间或重建 |
| 统计无数据 | 未产生访问 / MQ 消费失败 | 先访问一次短链；再看 analytics 容器日志 |
| 统计日期与本地差一天 | 归集时区为 `STAT_ZONE=Asia/Shanghai`，容器 `TZ=UTC` | 属预期；以 `stat_date` 为准 |
| 接口 429 `RATE_LIMITED` | 网关限流（默认 50 QPS/秒级计数） | 降低请求频率，或调 `app.rate-limit.default-qps`（Nacos/环境） |
| AI 返回 503 `AI_MODEL_UNAVAILABLE` | `AI_API_KEY` 为 `sk-dummy` 或网络不可达 | 配置真实 Key；仅联调非 AI 功能可忽略 |
| 审计只显示部分服务 | 某域不可用，聚合降级 | 正常行为；看响应 `failedServices`，恢复对应服务 |
| 前端白屏、`index.html` 200 但资源 404 | `frontend/dist` 未构建或 Nginx root 未挂载 | `docker compose build nginx` 重建前端镜像 |
| 前端开发代理 502 | 后端未启动或代理目标错 | 默认走 Nginx 80；IDE 跑 Gateway 时设 `VITE_GATEWAY_URL=http://127.0.0.1:8080` |
| `scripts/*.sh: command not found` / 语法错误 | Windows PowerShell 直接执行 | 用 Git Bash 或 WSL 运行；文件需保持 LF（已由 `.gitattributes` 保证） |
| 首次构建卡住或 OOM | Docker 内存不足 | Docker Desktop 分配 ≥ 8 GB；或先 `start.sh infra` 再在 IDE 跑服务 |

**三个高频问题详述**

1. **改了 `.env` 却不生效**：Compose 的环境变量在容器创建时固化。改完必须 `scripts/stop.sh && scripts/start.sh`；仅 `restart` 不会重新读取。
2. **改了口令后连不上库**：MySQL 的账号口令在建卷时写入，`.env` 改动不会回写数据库。开发环境直接用 `stop.sh --volumes` 重置；测试环境请用 `ALTER USER ... IDENTIFIED BY ...` 手工改。
3. **Nacos 没启动会怎样**：不会阻断。`spring.config.import: optional:nacos:...` 决定 Nacos 不可用时仍用本地默认值；服务发现会持续重连并打印告警，属预期。

---

## 8. 附录

### 8.1 命令速查

| 目的 | 命令 |
| --- | --- |
| 启动全栈 | `scripts/start.sh` |
| 只起中间件 | `scripts/start.sh infra` |
| 健康检查 | `scripts/health-check.sh --wait` |
| 造 Beta 数据 | `scripts/beta-seed.sh` |
| 冒烟 8 步 | `scripts/smoke-test.sh` |
| 备份四库 | `scripts/backup.sh` |
| 停止 / 重置 | `scripts/stop.sh` / `scripts/stop.sh --volumes` |
| 后端构建 | `mvn -B -ntp clean package` |
| 后端单测 | `mvn -B -o test`（22 例） |
| 前端开发 | `cd frontend && npm install && npm run dev` |
| 前端构建 | `cd frontend && npm run type-check && npm run build` |
| 前端调用 ↔ 契约 | `python scripts/check_frontend_contract.py` |

### 8.2 四个自检脚本

| 脚本 | 覆盖 | 期望输出 |
| --- | --- | --- |
| `check_contracts.py` | OpenAPI 语法/引用/统一响应体、事件 Schema、配置必需键、迁移表数 | `ALL_OK` |
| `check_workspace.py` | POM 结构、SQL 同源、端点覆盖、配置字典登记、数据源账号、编排挂载 | `ALL_OK` |
| `check_secrets.py` | 私钥、云 AK、GitHub/OpenAI Token、明文口令、手机号/身份证/真实邮箱 | `ALL_OK` |
| `check_frontend_contract.py` | 前端 37 条请求 ↔ 71 个契约端点 | `ALL_OK` |

### 8.3 已知限制（Beta 前须知）

| 项 | 现状 |
| --- | --- |
| `RETENTION_*` | 配置已登记，**清理任务未实现**，不会自动删除历史数据 |
| AI | 未配置真实 `AI_API_KEY` 时，对话/报告返回 503；其余功能不受影响 |
| 邮件 | 未接入邮件服务，注册不发送验证邮件 |
| 移动端 | 响应式降级（侧栏收起），无独立 H5/小程序 |
| 业务端口 | 按 SAD 15.4 不发布宿主机端口，本地调试请经 Nginx（80）或容器内探测 |
| 全栈实测 | 已完成运行期验证：注册→登录→建链(幂等)→302→PV=3/UV=1→410→审计 `total=40 partial=false`；`beta-seed.sh` 与 `smoke-test.sh` 可直接复用（运行期修复记录见 `docs/testing/testing.md` 8.1） |

### 8.4 变更记录

| 日期 | 版本 | 变更 |
| --- | --- | --- |
| 2026-12-06 | v1.0.0 | 首版：依赖矩阵、配置总表、一键 `.env`、初始化与三环境对照、启动验证、19 条排错 |
