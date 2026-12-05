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
| 目录结构 | SAD 22.1 目录树按真实工程重写（补 Dockerfile、DDD/TD、openapi、events、config-dictionary、两个 py 脚本；标注 frontend 为 D-02 延后）；22.2 配置示例补 `spring.config.import` |
| 修订记录 | SAD-C23 定位改 `3.1 / 24.4`；DDD-C23 改 `21.8`；TD 27.2-18 同步章节；TD 第 28 章计数更新为 SRS C49 / SAD C23 / DDD C24 |
| 配置中心 | 6 个服务引入 `spring-cloud-starter-alibaba-nacos-config`，配置 `optional:nacos:` 可选导入（Nacos 不可用不阻断启动） |
| 依赖与文档对齐 | 移除 analytics 未使用的 `common-redis`；"服务身份校验"归入 `common-web` 过滤器职责（各服务已依赖），README 同步 |
| 测试与 CI | 新增 `docs/testing/testing.md`（分层 + SRS 用例映射）；`scripts/check_workspace.py` 重写为 7 项（含账号一致性、编排挂载）；新增 `.github/workflows/ci.yml`（build / smoke / contract / image） |
| 部署 | `deploy/docker-compose.yml` 改为全栈（nginx + 6 部署单元 + 4 网络隔离）；新增 `deploy/Dockerfile`、`.dockerignore`、`.env.example`、`scripts/{start,stop,health-check,backup}.sh`；nginx upstream 改服务名、prometheus 抓取改服务名 |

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

## 5. 仍未完成项（属编码阶段，不阻塞开工）

| 编号 | 项 | 现状 | 归属 |
| --- | --- | --- | --- |
| N-01 | 业务代码 | 仅 6 个启动类；Controller/Application/Domain/Repository 未写 | 编码阶段（DDD 13 章包结构已冻结） |
| N-02 | 测试代码 | `src/test` 未建；CI 的 `mvn verify` 当前无用例可跑 | 编码首周（映射见 `docs/testing/testing.md`） |
| N-03 | CD 部署阶段 | CI 到"镜像可构建"为止；test/prod 部署未接 | 编码后半段 |
| N-04 | 前端 | 按 D-02 延后到 V1.1 | V1.1 |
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
| R-07 | OpenAPI 与 Controller 分离 | 编码后易漂移 | 编码首周引入 springdoc 生成 + 契约测试比对 |
| R-08 | 本机端口占用（3306/6379/5672/8848/80） | compose 启动失败 | 改 `ports` 映射或先释放端口 |
| R-09 | 审计聚合扇出 3 域 | 深分页慢 | 压测并按需限制 `service` 必填 |
| R-10 | Gateway 配置前缀随版本变化 | 升级 Cloud 后启动失败 | CI `smoke` job 守住；升级时优先跑冒烟 |
| R-11 | `optional:nacos:` 弱依赖 | Nacos 挂了读到旧配置 | 关键阈值保留本地默认值，不把强约束只写在 Nacos |

---

## 7. 进入编码的第一周动作

1. 按 DDD 13 章在 6 个服务建四层包骨架（`interfaces/application/domain/infrastructure`）。
2. `common-web` 落地统一响应 + 全局异常 + 服务身份过滤器；`common-security` 落地 JWT。
3. user-service 先做注册/登录/刷新（TC-001~003），跑通 Flyway V1+V2 与 RBAC 数据。
4. link-service 做创建/详情/更新（含乐观锁与幂等键），验证 Outbox 同事务写入。
5. 每个服务完成后同步补契约测试，保持 `check_contracts.py` 与 springdoc 输出一致。
