# **AI ShortLink Platform 企业级系统架构设计说明书（SAD）**
架构设计基线

SAD V1.0.0-FROZEN

# **AI ShortLink Platform**
**基于 Spring Cloud 微服务架构的 AI 智能短链接管理与运营分析平台**

| 文档属性 | 内容 |
| --- | --- |
| 文档编号 | SAD-AISLP-001 |
| 关联需求文档 | SRS-AISLP-001 V1.0.0-FROZEN |
| 架构版本 | V1.0.0-FROZEN |
| 文档状态 | 已冻结（FROZEN）· 冻结日期 2026-12-05 |
| 项目规模 | 小型应用 |
| 架构模式 | 微服务 + 分层架构 + 事件驱动 |
| 核心技术体系 | Spring Boot / Spring Cloud Alibaba / Spring AI |
| 数据基础设施 | MySQL / Redis / RabbitMQ |
| 服务治理 | Nacos |
| 部署方式 | Docker Compose |
| 设计依据 | SRS-AISLP-001 V1.0.0-FROZEN |
| 下游文档（均已冻结） | DDD-AISLP-001、DB-AISLP-001、API-AISLP-001、TD-AISLP-001，全部 V1.0.0-FROZEN |
| 设计原则 | 严格遵循 SRS，不擅自扩大业务范围 |

> **冻结声明：** 本 SAD 已完成与 SRS、DDD、DB Design、API Design、TD 的交叉校验。**RiskRecord 的权威归属已修订为 Link Service**，Gateway 路由表、数据所有权表、需求追踪矩阵三处已同步修改，TD-BL-001 关闭。本章程中的交换机/队列名、Redis Key、路由前缀、状态枚举与其余五份文档完全一致。


# **第一章：架构设计概述**
## **1.1 文档目的**
SRS（Software Requirements Specification，软件需求规格说明书）已经明确系统需要做什么。

SAD（Software Architecture Document，软件架构设计说明书）进一步回答：

1. 系统整体采用什么架构？
2. 为什么采用这种架构？
3. 系统应该拆分为哪些微服务？
4. 每个微服务承担什么职责？
5. 服务之间如何通信？
6. 每个服务拥有哪些数据？
7. 数据如何流转？
8. 如何处理分布式事务？
9. 如何实现缓存、消息队列和服务治理？
10. AI 如何安全地调用业务能力？
11. 如何保证系统的性能、可用性、安全性？
12. 如何部署、监控、测试和持续迭代？

本说明书以 SRS 为唯一业务需求基线，将业务需求转化为可落地的技术架构。

**核心约束：不为了体现技术复杂度而增加不必要的中间件、微服务和业务模块。**

## **1.2 系统建设目标**
本系统的核心目标是：

构建一个具有真实业务闭环的 AI + 短链接微服务应用。

整体业务分为三个层次：

| 层次 | 核心能力 | 价值 |
| --- | --- | --- |
| 基础业务层 | 用户、短链接、重定向 | 完成短链接生命周期管理 |
| 数据运营层 | PV、UV、趋势、来源、设备 | 实现访问数据采集与分析 |
| AI 智能层 | 自然语言创建、统计分析、运营报告 | 让 AI 真正参与业务 |


架构设计重点：

+ 短链接跳转必须轻量、低延迟。
+ AI 调用不得阻塞短链接核心业务。
+ 访问统计必须异步化。
+ 微服务必须具有明确的数据所有权。
+ 服务之间不能直接访问彼此的数据库。
+ AI 不能直接操作业务数据库。
+ 所有重要操作必须具有权限校验和审计能力。
+ 整体架构必须适合小型项目独立部署和维护。

## **1.3 架构设计原则**
| 原则 | 具体要求 |
| --- | --- |
| 微服务独立性 | 每个业务服务独立部署 |
| 单一职责 | 一个服务负责一类明确业务能力 |
| 高内聚低耦合 | 服务内部聚合业务逻辑，服务之间通过接口协作 |
| 数据自治 | 每个服务拥有自己的业务数据 |
| 接口隔离 | 服务之间通过 API 或消息通信 |
| 异步优先 | 非核心同步操作尽量异步化 |
| 核心链路优先 | Redirect Service 优先保证性能 |
| AI 隔离 | 模型调用和业务服务隔离 |
| 安全优先 | 身份认证、权限校验和数据隔离 |
| 可观测 | 日志、指标、链路追踪 |
| 可演进 | 为未来扩展预留合理接口，不提前实现复杂能力 |


# **第二章：系统总体架构设计**
## **2.1 总体架构选型**
采用：

**Spring Cloud Alibaba 微服务架构 + DDD 领域边界 + 分层架构 + 事件驱动架构。**

四种架构思想解决不同问题：

| 架构思想 | 解决的问题 |
| --- | --- |
| 微服务架构 | 服务拆分、独立部署、故障隔离 |
| DDD | 业务领域边界和服务职责 |
| 分层架构 | 服务内部代码组织 |
| 事件驱动架构 | 异步通信、业务解耦 |


注意：DDD 不意味着必须使用复杂的六边形架构或完整的领域驱动开发框架。本项目只采用必要的领域建模思想。

## **2.2 系统总体架构图**
<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/jpeg/66483757/1796401745738-244c18f3-b5dd-45fd-96b0-67046a41f2bf.jpeg)

以下为本项目的正式逻辑架构：

```plain
用户访问层
                              │
                ┌─────────────┴─────────────┐
                │                           │
             Vue 3                       短链接访问
          管理后台 SPA                  s.example.com/{code}
                │                           │
                └─────────────┬─────────────┘
                              │
                         Nginx
                   HTTPS / 反向代理
                              │
                    API Gateway
                路由 / 鉴权 / 限流 / 日志
                              │
       ┌──────────┬───────────┼───────────┬──────────┐
       │          │           │           │          │
       ▼          ▼           ▼           ▼          ▼
    User       Link       Redirect    Analytics     AI
   Service   Service      Service     Service     Service
       │          │           │           │          │
       └──────────┴───────────┴───────────┴──────────┘
                              │
                    基础设施与中间件层
                              │
          ┌───────────┬───────┼────────┬───────────┐
          │           │       │        │           │
          ▼           ▼       ▼        ▼           ▼
        MySQL       Redis  RabbitMQ  Nacos    Observability
```

这里需要明确两个不同的访问路径：

1. 管理业务路径：浏览器 → Nginx → Gateway → 对应业务服务。
2. 短链接跳转路径：浏览器 → Nginx → Redirect Service。

短链接跳转不需要先经过 Gateway，再由 Gateway 转发到 Redirect Service。

这样可以避免管理 API 的通用鉴权、路由和过滤逻辑影响高频跳转链路。

不过，Redirect Service 仍然必须自行执行必要的风险状态校验、缓存校验和跳转规则校验。

## **2.3 微服务拆分方案**
根据 SRS，确定：

正式架构：1 个网关 + 5 个业务微服务

| 序号 | 服务名称 | 服务标识 | 核心职责 |
| --- | --- | --- | --- |
| 1 | API Gateway | gateway | 统一管理 API 入口 |
| 2 | 用户服务 | user-service | 用户认证、用户资料、角色权限 |
| 3 | 短链接服务 | link-service | 短链接全生命周期管理 |
| 4 | 跳转服务 | redirect-service | 短链接解析和 HTTP 跳转 |
| 5 | 统计服务 | analytics-service | 访问事件处理和数据分析 |
| 6 | AI 服务 | ai-service | AI 对话、工具调用、智能分析 |


其中：

+ Gateway 是基础接入组件，不计入五个业务微服务。
+ 其余五个服务分别独立部署。
+ 不再额外拆分短码服务、认证服务、风控服务、报告服务等微服务。

## **2.4 为什么拆成五个业务微服务？**
### **User Service：用户服务**
用户属于独立的身份和权限领域。

如果将用户认证放在 Link Service 中：

+ 用户和短链接业务耦合。
+ 用户管理能力难以复用。
+ 权限逻辑容易散落在业务代码中。

因此独立 User Service。

### **Link Service：短链接服务**
负责短链接核心业务：

+ 创建。
+ 修改。
+ 查询。
+ 删除。
+ 启用。
+ 禁用。
+ 过期管理。
+ 短码生成。

它是整个系统的核心业务服务。

### **Redirect Service：跳转服务**
将短链接解析从管理业务中独立出来。

原因：

1. 跳转是高频操作。
2. 跳转对响应延迟敏感。
3. 跳转逻辑简单，适合独立优化。
4. 不应该受到 AI 请求影响。
5. 统计可以异步发送。

### **Analytics Service：统计服务**
负责：

+ 访问事件消费。
+ PV 统计。
+ UV 统计。
+ 趋势分析。
+ 来源分析。
+ 设备分析。
+ 访问明细。

统计属于独立的数据处理领域。

### **AI Service：AI 服务**
负责：

+ 模型接入。
+ Prompt 管理。
+ 会话管理。
+ Tool Calling。
+ 结构化参数提取。
+ 统计分析。
+ 报告生成。
+ Token 和费用统计。

AI 服务不直接拥有短链接业务数据，也不直接访问其他服务数据库。

# **第三章：技术架构选型**
## **3.1 后端技术栈**
| 技术 | 选型 | 使用目的 |
| --- | --- | --- |
| 编程语言 | Java | 后端开发 |
| JDK | Java 21 LTS | 运行环境 |
| 核心框架 | Spring Boot 3.5.10 | 服务开发 |
| 微服务体系 | Spring Cloud 2025.0.0 + Spring Cloud Alibaba 2025.0.0.0 | 微服务治理 |
| 服务注册发现 | Nacos | 服务注册与发现 |
| 配置中心 | Nacos | 集中配置 |
| API 网关 | Spring Cloud Gateway | API 入口 |
| 服务调用 | OpenFeign | 同步服务调用 |
| 服务熔断 | Spring Cloud CircuitBreaker / Resilience4j | 故障隔离 |
| ORM | MyBatis-Plus | 数据访问 |
| 数据库 | MySQL 8.x | 业务持久化 |
| 缓存 | Redis | 短链接缓存 |
| 消息队列 | RabbitMQ | 异步访问统计 |
| AI 框架 | Spring AI | LLM 集成 |
| API 文档 | Springdoc OpenAPI | 接口文档 |
| 安全框架 | Spring Security | 身份与权限控制 |
| Token | JWT | 用户认证 |
| 日志 | SLF4J + Logback | 日志管理 |
| 链路追踪 | Micrometer Tracing + OpenTelemetry | 分布式追踪 |
| 指标监控 | Micrometer + Prometheus | 运行指标 |
| 可视化 | Grafana | 监控展示 |


版本约束：

Spring Boot、Spring Cloud、Spring Cloud Alibaba 必须采用官方兼容矩阵中相互兼容的版本组合，不能独立追逐各组件最新版本。

项目应在 `pom.xml` 中统一管理版本。

## **3.2 前端技术栈**
| 技术 | 作用 |
| --- | --- |
| Vue 3 | 前端框架 |
| TypeScript | 类型系统 |
| Vite | 构建工具 |
| Vue Router | 路由管理 |
| Pinia | 状态管理 |
| Axios | HTTP 请求 |
| Element Plus | UI 组件 |
| ECharts | 数据可视化 |
| Markdown Renderer | AI 内容展示 |


## **3.3 基础设施技术栈**
| 组件 | 职责 |
| --- | --- |
| Nginx | HTTPS、反向代理、静态资源 |
| Docker | 容器运行 |
| Docker Compose | 容器编排 |
| MySQL | 持久化 |
| Redis | 缓存 |
| RabbitMQ | 消息传递 |
| Nacos | 服务治理 |
| Prometheus | 指标采集 |
| Grafana | 监控展示 |


**不引入 Kubernetes、Elasticsearch、Kafka、Milvus、Seata、Sentinel 集群等超出当前需求的复杂组件。**

这些不是本项目完成业务闭环的必要条件。

# **第四章：微服务职责与边界设计**
## **4.1 Gateway：API 网关**
### **4.1.1 服务定位**
Gateway 是系统统一的管理 API 接入层。

它负责处理客户端请求的公共基础逻辑，不负责具体业务。

### **4.1.2 核心职责**
| 功能 | 具体说明 |
| --- | --- |
| 路由转发 | 根据路径转发至对应微服务 |
| 身份认证 | 校验访问 Token |
| 权限前置校验 | 对需要认证的接口执行统一认证检查 |
| 限流 | IP、用户、接口维度限流 |
| 跨域 | CORS 配置 |
| 请求追踪 | 生成或透传 TraceId |
| 日志 | 记录请求路径、状态码、耗时 |
| 统一异常 | 处理网关级异常 |
| 安全过滤 | 拦截明显非法请求 |


### **4.1.3 不负责的事情**
Gateway 不负责：

+ 用户注册。
+ 用户登录的具体业务逻辑。
+ 短链接创建。
+ 短码生成。
+ 短链接查询。
+ 统计计算。
+ AI 模型调用。
+ 业务数据库操作。

### **4.1.4 路由设计**
| 外部路径 | 内部服务 | 内部路径 | 认证要求 |
| --- | --- | --- | --- |
| `/api/v1/auth/**` | User Service | `/auth/**` | 注册/登录公开 |
| `/api/v1/users/**` | User Service | `/users/**` | 是 |
| `/api/v1/admin/users/**` | User Service | `/admin/users/**` | 管理员 |
| `/api/v1/roles/**` | User Service | `/roles/**` | 管理员 |
| `/api/v1/permissions/**` | User Service | `/permissions/**` | 管理员 |
| `/api/v1/links/**` | Link Service | `/links/**` | 是 |
| `/api/v1/tags/**` | Link Service | `/tags/**` | 是 |
| `/api/v1/admin/links/**` | Link Service | `/admin/links/**` | 管理员 |
| `/api/v1/admin/risks/**` | **Link Service** | `/admin/risks/**` | 管理员 |
| `/api/v1/admin/audit-logs` | **Gateway 聚合**（并发调用 User/Link/AI） | `/internal/v1/audit-logs` | 管理员 |
| `/api/v1/analytics/**` | Analytics Service | `/analytics/**` | 是 |
| `/api/v1/ai/**` | AI Service | `/ai/**` | 是 |

**路由修正记录（关闭 TD-BL-001）：**

原 SAD 路由表将 `/api/v1/admin/risks/**` 指向 **Analytics Service**，与 DDD 21.3（建议归属 Link）、DB Design 2.2/6.1（`sl_risk_record` 位于 `shortlink_link`）、API Design 4.2（统一由 Link 负责）、TD 20.1（阻塞冻结项）四处全部冲突。该冲突的实质是：**Analytics Service 既没有 `sl_risk_record` 表，也不拥有短链接状态，无法承担风险复核职责。**

现修订为 **Link Service**。同步修改点：

1. 本章 4.1.4 路由表（已改）。
2. 本章 4.3.8 Link Service 数据所有权（已补 RiskRecord）。
3. 本章 21.1 需求追踪矩阵"风险复核"行（已改为 Link）。
4. 本章 20.1 服务接口依赖关系表（已对齐）。

本次修订**不新增** Risk Service，风险能力仍由 Link Service 内部模块承担，符合"不为了体现微服务而把简单业务拆成几十个服务"的架构约束。

同时补齐原路由表遗漏的三类前缀：`/roles/**`、`/permissions/**`（API Design 5.4 已定义，但 SAD 无路由）、`/tags/**`。缺少这些路由会导致接口在网关层直接 404，属于实现阻断级缺口。

**`/api/v1/admin/analytics/**` 已删除（本版修正）：** 该前缀在 SRS 22 章管理员接口、DDD 用例、DB 表、TD 追踪矩阵中均无对应需求与端点，属于不可实现的悬空路由。管理员查看统计仍走 `/api/v1/analytics/**`，由 Analytics Service 依据 `ADMIN` 角色放宽数据范围（`scope` 服务端判定，不接受客户端传参）。此修正与 API Design 4.2 一致。

**`/api/v1/admin/audit-logs` 已补入：** 审计数据按服务本地存储，该接口由 Gateway 并发调用三处内部审计查询后归并分页，不新增 Audit Service、不做跨库 JOIN（与 SRS 22 章管理员接口、DDD 21.5、API Design 4.4 一致）。


短链接跳转：

```plain
GET https://s.example.com/{shortCode}
                 │
                 ▼
          Nginx 反向代理
                 │
                 ▼
         Redirect Service
```

### **4.1.5 Gateway 身份认证设计**
采用 JWT。

请求流程：

```plain
客户端
   │
   │ Authorization: Bearer xxx
   ▼
Gateway
   │
   ▼
提取 JWT
   │
   ▼
验证签名、有效期、发行者
   │
   ├── 无效 → 401
   │
   ▼
解析用户身份
   │
   ▼
注入可信身份上下文
   │
   ▼
转发业务服务
```

重要安全约束：

Gateway 的认证不能替代业务服务的资源级权限校验。

例如：

用户 A 请求：

```plain
GET /api/v1/links/1002
```

即使 Token 有效，也必须由 Link Service 判断该链接是否属于用户 A。

另外，内部身份上下文不能简单信任客户端传入的 `X-User-Id`。

应当：

1. Gateway 删除客户端伪造的身份头。
2. Gateway 从验证通过的 JWT 获取用户身份。
3. 由可信内部链路传递身份信息。
4. 内部服务仅接受来自可信网关或可信服务调用方的身份上下文。
5. 对直接访问内部服务的请求实施网络和身份隔离。

对于需要服务端身份的 OpenFeign 调用，应使用独立的服务身份凭证，而不是随意复用用户 JWT。

## **4.2 User Service：用户服务**
### **4.2.1 服务定位**
User Service 是用户身份和权限管理的唯一权威服务。

### **4.2.2 核心职责**
```plain
User Service
     │
     ├── 用户注册
     │
     ├── 用户登录
     │
     ├── Token 签发
     │
     ├── Token 刷新
     │
     ├── Token 注销
     │
     ├── 用户资料管理
     │
     ├── 密码修改
     │
     ├── 角色管理
     │
     ├── 用户状态管理
     │
     └── 权限管理
```

### **4.2.3 内部模块划分**
```plain
user-service
│
├── interfaces
│   ├── controller
│   ├── dto
│   └── vo
│
├── application
│   ├── service
│   ├── command
│   └── query
│
├── domain
│   ├── user
│   ├── role
│   └── permission
│
└── infrastructure
    ├── persistence
    ├── security
    ├── jwt
    └── repository
```

采用职责清晰的分层结构。

### **4.2.4 认证方案**
采用：

+ Spring Security。
+ JWT Access Token。
+ Refresh Token。
+ Redis 存储 Refresh Token 状态及必要的撤销信息。

建议初始配置：

| 参数 | 初始设计 |
| --- | --- |
| Access Token 有效期 | 30 分钟 |
| Refresh Token 有效期 | 7 天 |
| Token 签名 | 非对称签名或安全管理的 HMAC |
| 密码存储 | BCrypt |
| Refresh Token | 随机高熵值 |
| 注销 | 撤销 Refresh Token |
| 刷新 | Refresh Token 轮换 |


以上是 SAD 为落实 SRS 所补充的初始设计参数，实际值通过配置管理。

JWT 注销需要注意：

纯无状态 JWT 无法天然做到即时撤销。

因此：

+ Refresh Token 必须可撤销。
+ Access Token 过期前是否即时失效，需要通过撤销名单或短有效期策略解决。
+ 本项目初期采用短生命周期 Access Token + Refresh Token 轮换，不额外引入复杂的分布式会话系统。

### **4.2.5 RBAC 权限设计**
采用：

```plain
User
  │
  └── UserRole
          │
          ▼
         Role
          │
          └── RolePermission
                      │
                      ▼
                  Permission
```

V1.0 初始角色（角色编码与 DB Design `sys_role.role_code`、SRS 7.1.4 完全一致）：

| 角色编码 | 角色名称 | 权限 |
| --- | --- | --- |
| `ROLE_USER` | 普通用户 | 管理自己的短链接和个人数据 |
| `ROLE_ADMIN` | 管理员 | 用户管理、全局链接治理、风险审核 |

**编码统一说明：** 原 SAD 写作 `USER` / `ADMIN`，而 DB Design 初始化数据与 SRS 权限编码体系使用 `ROLE_USER` / `ROLE_ADMIN`。两套编码会导致 JWT 中的 `roles` 声明与数据库 `role_code` 无法直接比对。现统一为带 `ROLE_` 前缀的完整编码，API 响应的 `roles` 数组同样返回 `["ROLE_USER"]`。

普通用户不能通过修改请求参数获得管理员权限。

### **4.2.6 数据所有权**
User Service 独占：

+ 用户表。
+ 角色表。
+ 权限表。
+ 用户角色关联表。
+ 角色权限关联表。
+ Refresh Token 状态表。
+ 用户认证审计数据。

其他服务不得直接查询 User Service 的 MySQL 表。

## **4.3 Link Service：短链接服务**
### **4.3.1 服务定位**
Link Service 是短链接业务的核心领域服务。

它负责短链接的创建、管理、状态维护和业务规则。

### **4.3.2 核心业务能力**
```plain
Link Service
    │
    ├── 创建短链接
    │
    ├── 生成短码
    │
    ├── 自定义短码
    │
    ├── 查询短链接
    │
    ├── 编辑短链接
    │
    ├── 删除短链接
    │
    ├── 启用短链接
    │
    ├── 禁用短链接
    │
    ├── 过期管理
    │
    ├── URL 格式校验
    │
    ├── 用户数据归属校验
    │
    └── 缓存更新与失效
```

### **4.3.3 内部模块设计**
```plain
link-service
│
├── interfaces
│   ├── controller
│   ├── dto
│   └── vo
│
├── application
│   ├── service
│   ├── command
│   └── query
│
├── domain
│   ├── link
│   ├── shortcode
│   ├── url
│   └── policy
│
└── infrastructure
    ├── persistence
    ├── redis
    ├── client
    └── repository
```

### **4.3.4 短码生成设计**
短码生成是短链接系统最核心的技术问题之一。

本项目采用：

**随机 Base62 短码 + 数据库唯一索引 + 冲突重试。**

Base62 字符集：

```plain
0123456789
abcdefghijklmnopqrstuvwxyz
ABCDEFGHIJKLMNOPQRSTUVWXYZ
```

共 62 个字符。

短码初始长度：

```plain
7 位
```

理论组合数量：

\[ 62^7 = 3,521,614,606,208 \]

即约 3.52 万亿种组合。

随机生成：

```plain
public String generateShortCode() {
    String chars =
        "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";

    SecureRandom random = new SecureRandom();

    StringBuilder code = new StringBuilder(7);

    for (int i = 0; i < 7; i++) {
        code.append(chars.charAt(
            random.nextInt(chars.length())
        ));
    }

    return code.toString();
}
```

注意：实际工程中应将 `SecureRandom` 作为长期复用的组件，不要每次请求重新实例化。

**为什么不用自增 ID + Base62？**
自增 ID 编码：

优点：

+ 不需要随机生成。
+ 不存在编码层面的随机碰撞。
+ 实现简单。

缺点：

+ 可以推测链接创建顺序。
+ 容易枚举。
+ 暴露业务规模信息。

因此本项目优先选择随机 Base62。

但随机短码并不等于访问安全，短码仍然需要足够的随机性、访问限流和风险治理。

**创建流程**
```plain
接收创建请求
      │
      ▼
校验用户身份
      │
      ▼
校验目标 URL
      │
      ▼
检查自定义短码
      │
      ├── 自定义短码
      │       │
      │       ▼
      │   唯一性校验
      │       │
      │       ▼
      │   数据库唯一索引兜底
      │
      └── 随机短码
              │
              ▼
          生成 7 位短码
              │
              ▼
          数据库插入
              │
              ├── 成功 → 返回
              │
              └── 冲突 → 有限重试
```

重要设计：

**不能只通过 Redis 判断短码是否重复。**

Redis 检查只能用于优化，MySQL 唯一索引才是最终的一致性保障。

随机短码冲突时：

+ 随机生成新的短码。
+ **最多重试 5 次**（冻结值，与 SRS 7.2.1、DB 5.2.6、API 6.1、TD 6.3 一致）。
+ 5 次仍冲突则返回 500 `INTERNAL_ERROR`，并递增 `short_code_generation_failure_total` 指标触发告警——正常概率下 62⁷ 空间内连续 5 次冲突几乎不可能发生，出现即说明短码空间或索引异常。
+ 自定义短码冲突直接返回 409 `SHORT_CODE_TAKEN`。

### **4.3.5 URL 校验设计**
仅允许：

```plain
http://
https://
```

拒绝：

```plain
javascript:
data:
file:
ftp:
```

其他约束：

+ URL 非空。
+ 长度不超过配置限制。
+ 必须具有有效主机名。
+ 不允许嵌入不必要的用户名和密码信息。
+ 标准化协议与域名。
+ 进行格式和业务规则校验。

注意：

短链接创建本身不需要访问目标网站。

不要在创建时主动使用 HTTP 请求检测用户目标 URL，否则会引入 SSRF 风险。

### **4.3.6 短链接状态机**
定义：

```plain
创建
              │
              ▼
           ACTIVE
              │
       ┌──────┼──────┐
       │      │      │
       ▼      ▼      ▼
   DISABLED EXPIRED BLOCKED
       │
       │ 管理员/用户启用
       ▼
    ACTIVE
```

建议将状态定义为：

| 状态 | 说明 | 是否允许跳转 |
| --- | --- | --- |
| ACTIVE | 正常 | 是 |
| DISABLED | 用户主动禁用 | 否 |
| EXPIRED | 已过期 | 否 |
| BLOCKED | 管理员封禁 | 否 |
| DELETED | 已删除 | 否 |


冻结规则：

+ `EXPIRED` 由 `expire_at` **动态判定**（每次跳转与状态查询时校验），定时任务仅做状态字段归位，不作为判定依据。
+ `DELETED` 采用**软删除**（`deleted = 1` + `status = 'DELETED'`），为终态，不支持恢复。
+ `BLOCKED` 与用户主动禁用 `DISABLED` **严格区分**，解除封禁的目标状态为 `ACTIVE`（未到期）或 `EXPIRED`（已到期），不会恢复为 `DISABLED`。
+ 到期后不因"启用"操作自动恢复，必须通过修改有效期（`PUT /links/{linkId}`）走业务规则校验。

### **4.3.7 删除策略**
V1.0 采用软删除。

```plain
deleted = 1
```

删除后：

1. 不再允许正常查询和跳转。
2. 清除 Redis 缓存。
3. 保留历史统计数据。
4. 记录操作审计。
5. 短码不自动重新分配给其他用户。

最后一点是为了避免历史访问记录与新短链接发生身份混淆。

### **4.3.8 数据所有权**
Link Service 独占（物理表名以 DB-AISLP-001 为准）：

| 数据 | 物理表 |
| --- | --- |
| 短链接主数据与状态、短码唯一性 | `sl_link` |
| 用户标签 | `sl_link_tag` |
| 短链接与标签关联 | `sl_link_tag_relation` |
| 分组名称（Link 普通属性） | `sl_link.group_name` |
| **风险记录与复核** | `sl_risk_record` |
| 短链接操作审计 | `sl_link_audit_log` |
| 缓存失效事件 Outbox | `sl_outbox_event` |

**风险数据归属修订：** 原 SAD 未把 RiskRecord 列入 Link Service 数据所有权，导致风险记录在实际架构中没有权威归属（Analytics 无此表，AI 不得持有权威数据）。现明确 `sl_risk_record` 属于 `shortlink_link` 库，由 Link Service 独占。AI Service 只输出 `RiskAssessment` 建议值（不落 Link 表），最终风险决策、持久化、查询与复核均由 Link Service 完成。

## **4.4 Redirect Service：跳转服务**
### **4.4.1 服务定位**
Redirect Service 是系统最关键的性能敏感服务。

其唯一核心任务：

**根据短码快速找到目标 URL，并返回 HTTP 重定向响应。**

它不承担复杂管理业务。

### **4.4.2 核心职责**
+ 接收短码。
+ 参数校验。
+ 查询 Redis。
+ 必要时查询 Link Service。
+ 检查状态。
+ 检查过期时间。
+ 返回 HTTP 302。
+ 异步产生访问事件。

### **4.4.3 为什么不直接让 Redirect Service 查询 Link Service 的数据库？**
因为这违反微服务数据自治原则。

不允许：

```plain
Redirect Service
       │
       ▼
Link Service MySQL
```

正确方式：

```plain
Redirect Service
       │
       ▼
Redis
       │
       ├── 命中 → 直接判断
       │
       └── 未命中
              │
              ▼
          Link Service
              │
              ▼
          Link Service MySQL
```

其中 Link Service 对外提供内部查询接口。

这使得 Redirect Service 不需要知道 Link Service 的数据库结构。

### **4.4.4 Redis 缓存设计**
缓存 Key（Key 注册表以 DB Design 10.1 为权威）：

```plain
sl:link:{shortCode}
sl:link:negative:{shortCode}     # 短码不存在负缓存
```

缓存 Value（字段与 API Design 7.2 内部解析契约、DDD `RedirectEntry` 完全一致）：

```plain
{
  "linkId": 10001,
  "ownerUserId": 1002,
  "shortCode": "a8Kx92B",
  "originalUrl": "https://example.com/activity",
  "status": "ACTIVE",
  "expireAt": "2027-03-31T23:59:59Z",
  "deleted": false,
  "version": 1
}
```

建议初始 TTL：

```plain
300 秒（含随机抖动）
```

实际 TTL 还必须受到短链接过期时间的约束：

\[ TTL = \min(300s,\ 剩余有效时间) \]

**Value 字段补齐说明：** 原 SAD 缓存结构只有 5 个字段，缺 `linkId`、`ownerUserId`、`version`。这会导致两个实际故障：(1) Redirect 生成访问事件时无法拿到 `linkId` 与 `ownerUserId`，只能回源 Link Service，使跳转主链路多一次同步 RPC；(2) 缺少 `version` 就无法识别乱序缓存事件。现按 API Design 内部契约补齐为 8 字段。

已经过期的链接不能继续被当作有效缓存返回。

Redis 不能作为唯一数据源。

### **4.4.5 完整跳转流程**
核心高频链路

```plain
用户浏览器
    │
    │ GET /a8Kx92B
    ▼
Nginx
    │
    ▼
Redirect Service
    │
    ▼
校验短码格式
    │
    ▼
Redis 查询
    │
    ├──────────── 命中 ─────────────┐
    │                               │
    │                               ▼
    │                          检查链接状态
    │                               │
    │                               ▼
    │                          检查过期时间
    │                               │
    │                               │
    └── 未命中                       │
           │                        │
           ▼                        │
      调用 Link Service             │
           │                        │
           ▼                        │
      查询 MySQL                    │
           │                        │
           ▼                        │
      回填 Redis                    │
           │                        │
           └───────────┬────────────┘
                       │
                       ▼
                  返回 302
                       │
             ┌─────────┴─────────┐
             │                   │
             ▼                   ▼
         Location             访问事件
             │                   │
             ▼                   ▼
         浏览器跳转          RabbitMQ
                                 │
                                 ▼
                         Analytics Service
```

实际实现中，发布访问事件不能成为 302 响应的前置强依赖。

推荐：

+ 使用有界异步发布机制。
+ 尽量在发送成功后完成响应，但不等待统计消费完成。
+ 发送失败记录可观测错误。
+ 不允许因统计服务异常无限阻塞跳转。
+ 明确本项目初期采用尽力投递还是持久化可靠投递，后文给出方案。

### **4.4.6 HTTP 状态码设计**
| 情况 | HTTP 状态 |
| --- | --- |
| 正常跳转 | 302 |
| 短码不存在 | 404 |
| 链接过期 | 410 |
| 用户禁用 | 410 或统一业务拒绝页面 |
| 管理员封禁 | 410 或统一业务拒绝页面 |
| 参数非法 | 400 |
| 服务暂时不可用 | 503 |


这里建议对禁用和封禁统一对外展示不可访问页面，不向外部用户暴露内部风控细节。

### **4.4.7 缓存一致性**
修改短链接时：

```plain
用户请求修改
     │
     ▼
Link Service
     │
     ▼
MySQL 更新成功
     │
     ▼
删除 Redis 缓存
     │
     ▼
后续访问重新查询
```

注意：

必须先提交数据库事务，再删除缓存。

对于高并发更新场景，简单的 Cache Aside 仍然存在并发旧值回填问题。

本项目初期采用：

+ 数据库提交后失效缓存。
+ 失败删除进行有限重试。
+ 缓存设置 TTL。
+ 管理员封禁优先进行缓存失效。
+ 重要状态变更通过可靠事件或补偿机制处理。

不引入复杂的分布式缓存一致性框架。

### **4.4.8 Redis 故障降级**
Redis 不可用时：

```plain
Redirect Service
      │
      ▼
Redis 请求失败
      │
      ▼
有限超时与失败处理
      │
      ▼
调用 Link Service
      │
      ▼
数据库回源
      │
      ▼
返回跳转
```

必须配套：

+ Redis 连接超时。
+ Link Service 调用超时。
+ 数据库连接池限制。
+ 熔断。
+ 并发隔离。

否则 Redis 故障可能导致所有请求同时回源，形成数据库雪崩。

对于已知存在的缓存数据，可以在本地短暂保留经过校验的有效数据作为可选优化，但这不属于 V1.0 必须交付的能力。

## **4.5 Analytics Service：统计服务**
### **4.5.1 服务定位**
Analytics Service 负责访问事件的消费、存储和聚合分析。

它不参与短链接跳转的同步业务决策。

### **4.5.2 核心职责**
```plain
Analytics Service
       │
       ├── 消费访问事件
       │
       ├── 消息幂等
       │
       ├── 访问明细存储
       │
       ├── PV 统计
       │
       ├── UV 统计
       │
       ├── 趋势统计
       │
       ├── 来源统计
       │
       ├── 设备统计
       │
       ├── 热门链接统计
       │
       └── 运营数据查询
```

### **4.5.3 访问事件模型**
Redirect Service 产生事件（统一信封见 API Design 11.1 / 11.4）：

```plain
{
  "eventId": "evt-visit-001",
  "eventType": "LinkVisited",
  "eventVersion": 1,
  "occurredAt": "2026-12-05T10:30:00Z",
  "producer": "redirect-service",
  "traceId": "trace-002",
  "payload": {
    "linkId": 10001,
    "ownerUserId": 1002,
    "shortCode": "a8Kx92B",
    "eventTime": "2026-12-05T10:30:00Z",
    "visitorHash": "hmac-visitor-value",
    "ipHash": "hmac-ip-value",
    "referer": "https://example.com/",
    "sourceType": "REFERRAL",
    "deviceType": "MOBILE",
    "browser": "Chrome",
    "os": "Android"
  }
}
```

字段说明：

| 字段 | 用途 |
| --- | --- |
| eventId | 事件唯一 ID（消费幂等键） |
| eventType | 固定为 `LinkVisited` |
| eventVersion | 事件契约版本 |
| occurredAt | 事件产生时间 |
| producer | 生产服务标识 |
| traceId | 跨服务链路追踪标识 |
| payload.linkId | 短链接 ID |
| payload.ownerUserId | 事件发生时的链接所有者快照 |
| payload.shortCode | 被访问短码 |
| payload.eventTime | 访问发生时间（UTC） |
| payload.visitorHash | UV 去重匿名标识（HMAC-SHA256） |
| payload.ipHash | IP 匿名化标识（与 visitorHash 不同用途） |
| payload.referer | 来源地址（清洗后） |
| payload.sourceType | 来源分类枚举 |
| payload.deviceType | 设备分类枚举 |
| payload.browser | 浏览器分类 |
| payload.os | 操作系统分类 |

注意：

+ `ownerUserId` 是短链接所有者快照，不是访问者身份。原 SAD 使用 `userId` 字段名，与 DB `owner_user_id`、API `ownerUserId` 不一致，且极易被误读为"访问者 ID"，现统一改名。
+ **原始 `userAgent` 不进入事件契约。** 契约只携带解析后的 `deviceType`、`browser`、`os`，避免长期保存可识别性强的原始 UA 字符串；解析在 Redirect Service 侧完成，Analytics 不做二次解析。
+ `ipHash` 与 `visitorHash` 均使用带密钥的 HMAC，二者用途不同（前者用于安全分析，后者用于 UV 去重），不可互换。
+ UV 口径已冻结（见 SRS 7.4.3）：按 `(link_id, stat_date, visitor_hash)` 每日去重，跨自然日重新计数。
+ User-Agent 与 Referer 可能包含隐私信息，Referer 需截断并清洗敏感查询参数。
+ 不把统计 IP 识别结果当成精确自然人身份。

**事件类型命名统一：** 原 SAD 与 DDD 使用 `LINK_VISIT`（大写下划线），DB Design 与 API Design 使用 `LinkVisited`（PascalCase），消费者按 `eventType` 分支时无法匹配。现统一为 `LinkVisited` / `LinkChanged`（PascalCase）。

**信封统一：** 原 SAD 的事件是扁平结构（无 `eventVersion`、`producer`、`payload` 分层），而 API Design 与 TD 使用统一信封。现统一为信封 + payload，保证同一套反序列化与事件版本演进策略。

### **4.5.4 PV 与 UV 定义**
PV：

一次有效访问事件计为一次 PV。

UV：

在指定统计周期内，同一个短链接对应的匿名访问标识只计一次 UV。

例如：

| 访问事件 | 访问标识 | PV | UV |
| --- | --- | --- | --- |
| 第一次访问 | A | 1 | 1 |
| 第二次访问 | A | 1 | 0 |
| 第三次访问 | B | 1 | 1 |
| 第四次访问 | C | 1 | 1 |


最终：

\[ PV = 4 \]

\[ UV = 3 \]

这是一种基于匿名标识的近似 UV 口径，不等于真实独立自然人数。

### **4.5.5 消息消费流程**
```plain
RabbitMQ
    │
    ▼
Analytics Consumer
    │
    ▼
校验事件
    │
    ▼
检查 eventId
    │
    ├── 已消费 → 忽略重复事件
    │
    └── 未消费
           │
           ▼
       数据库事务
           │
           ├── 插入事件记录
           │
           ├── 更新 PV
           │
           ├── 更新 UV
           │
           └── 更新聚合数据
                  │
                  ▼
              事务提交
                  │
                  ▼
               ACK 消息
```

最重要的一点：

**数据库事务成功提交后才能 ACK 消息。**

如果数据库提交成功，但 ACK 失败，RabbitMQ 可能再次投递。

因此必须保证消费幂等。

### **4.5.6 幂等方案**
建立消费事件唯一约束：

```plain
UNIQUE KEY uk_event_id (event_id)
```

处理逻辑：

```plain
收到消息
   │
   ▼
插入 event_id
   │
   ├── 插入成功 → 继续业务处理
   │
   └── 唯一键冲突 → 已消费，直接 ACK
```

需要将：

+ 事件记录插入。
+ PV 更新。
+ UV 更新。
+ 聚合统计更新。

尽可能放在同一个本地数据库事务中。

这样才能避免事件记录成功但统计更新失败造成的数据不一致。

### **4.5.7 统计数据模型**
建议将统计数据分成三层：

| 数据层 | 内容 | 用途 |
| --- | --- | --- |
| 明细层 | 每一次访问事件 | 追溯、访问明细 |
| 聚合层 | 按链接、日期、来源、设备聚合 | 快速查询 |
| 展示层 | 首页和运营看板所需数据 | 前端展示 |


初期使用 MySQL 即可。

不引入 ClickHouse 等专用分析数据库。

## **4.6 AI Service：AI 服务**
### **4.6.1 服务定位**
AI Service 是系统智能能力的统一入口。

它将大语言模型与真实业务能力连接起来。

核心思想：

**LLM 负责理解、推理和表达；传统业务服务负责数据、规则、权限和最终执行。**

### **4.6.2 核心模块**
```plain
ai-service
│
├── interfaces
│   ├── controller
│   ├── dto
│   └── vo
│
├── application
│   ├── chat
│   ├── conversation
│   ├── link-assistant
│   ├── analytics-assistant
│   └── report
│
├── domain
│   ├── conversation
│   ├── ai-request
│   ├── token-usage
│   └── ai-report
│
└── infrastructure
    ├── llm
    ├── prompt
    ├── tools
    ├── persistence
    └── client
```

### **4.6.3 AI 核心能力**
| 功能 | AI 实现方式 |
| --- | --- |
| 智能创建建议 | LLM 结构化参数提取 |
| 自然语言统计查询 | Tool Calling |
| 数据分析 | 真实统计数据 + LLM 总结 |
| 运营报告 | 数据查询 + LLM 生成 |
| 风险辅助识别 | 规则优先 + LLM 辅助 |


### **4.6.4 Spring AI 接入设计**
采用统一模型抽象：

```plain
AI Service
    │
    ▼
AI Application
    │
    ▼
ChatClient
    │
    ▼
Model Adapter
    │
    ├── Provider A
    ├── Provider B
    └── Provider C
```

注意：

这里只是模型适配架构，不代表 V1.0 必须接入多个模型供应商。

初期只需要：

+ 一个默认模型供应商。
+ 一个可配置模型名称。
+ API Key 环境变量注入。
+ 模型超时。
+ 最大 Token。
+ 最大并发。
+ 失败处理。

### **4.6.5 AI Tool Calling 设计**
AI 不允许直接操作 MySQL。

AI 只能调用预先定义的业务工具。

建议 V1.0 实现以下工具：

| 工具名称 | 归属 | 用途 |
| --- | --- | --- |
| createLinkDraft | AI Service 内部 | 生成创建建议并持久化为 `suggestionId`（不写 Link 数据） |
| createShortLink | Link Service | 创建短链接（仅在用户确认后由 AI Service 调用） |
| getLinkDetail | Link Service | 查询短链接 |
| listUserLinks | Link Service | 查询用户短链接 |
| getAnalyticsOverview | Analytics Service | 获取数据总览 |
| getVisitTrend | Analytics Service | 获取访问趋势 |
| getTrafficSources | Analytics Service | 获取访问来源 |
| getDeviceDistribution | Analytics Service | 获取设备分布 |

这些工具不是八个新微服务，而是 AI Service 可调用的业务能力。

**工具命名口径统一：** 原 SRS 7.5.3 使用 `getTodayStatistics`、`getLinkStatistics`、`getTopLinks`、`getTrendStatistics`、`getSourceStatistics`、`getDeviceStatistics`，与本节及 TD 11.1 的 8 个工具名不一致。现统一采用本节（SAD/TD 一致）的工具名；SRS 侧的具体工具名以本节为准，"今日统计"由 `getAnalyticsOverview` 的日期参数表达，"TopN" 由 `getAnalyticsOverview.topLinks` 承载，不再另设工具。

**`createLinkDraft` 语义修正：** 原 SAD 写"不落库"，但 AI 创建确认流程必须持久化建议（否则 `suggestionId` 无权威来源、无法校验归属与是否已消费）。现修正为"持久化建议到 `ai_message`，但不写任何 Link 数据"。

### **4.6.6 AI 创建短链接完整流程**
AI 业务闭环一

用户：

```plain
帮我把这个活动页面生成一个短链接，
名称叫春季活动，月底过期。
https://example.com/spring
```

流程：

```plain
用户
 │
 ▼
AI Service
 │
 ▼
ChatClient
 │
 ▼
LLM 理解用户意图
 │
 ▼
提取结构化参数
 │
 ▼
JSON Schema 校验
 │
 ▼
生成创建建议
 │
 ▼
前端展示确认卡片
 │
 ▼
用户确认
 │
 ▼
AI Service
 │
 ▼
Link Service
 │
 ▼
用户身份与业务校验
 │
 ▼
创建短链接
 │
 ▼
返回短链接
 │
 ▼
AI 组织自然语言回答
```

关键约束：

AI 生成建议不等于创建成功。

必须由用户确认后，前端发起明确的创建操作。

后端必须重新执行参数校验、用户权限校验和短码唯一性校验。

不能将模型输出的 `userId` 当作真实身份。

### **4.6.7 AI 统计分析完整流程**
AI 业务闭环二

用户：

```plain
分析一下我最近7天的访问情况，
告诉我哪个短链接表现最好。
```

流程：

```plain
用户
 │
 ▼
AI Service
 │
 ▼
LLM 意图识别
 │
 ▼
选择统计工具
 │
 ▼
getAnalyticsOverview
 │
 ▼
Analytics Service
 │
 ▼
权限校验
 │
 ▼
查询 MySQL 聚合数据
 │
 ▼
返回真实统计结果
 │
 ▼
LLM 分析
 │
 ▼
生成自然语言报告
 │
 ▼
返回前端
```

AI 不得凭空生成访问量、UV、增长率等业务指标。

所有数字必须来源于 Analytics Service 返回的真实数据。

### **4.6.8 Tool Calling 安全边界**
必须建立以下安全规则：

1. 用户身份由服务端上下文提供。
2. 工具参数必须经过结构化校验。
3. 工具执行必须进行业务权限检查。
4. AI 不可以传入任意 SQL。
5. AI 不可以执行任意 HTTP 请求。
6. AI 不可以调用任意内部服务。
7. 工具数量必须有限制。
8. 工具执行时间必须有限制。
9. 高风险操作必须进行用户确认。
10. 工具调用结果必须审计。

特别注意：

即使 LLM 输出：

```plain
{
  "userId": 99999,
  "shortLinkId": 10001
}
```

也不能直接信任。

真正的用户身份应从经过验证的请求上下文中获取。

### **4.6.9 会话管理**
建议会话模型：

```plain
Conversation
     │
     └── Message
             │
             ├── USER
             ├── ASSISTANT
             └── TOOL
```

会话数据由 AI Service 独占。

支持：

+ 创建会话。
+ 查询会话。
+ 多轮对话。
+ 查询消息历史。
+ 删除会话。
+ Token 消耗统计。

多轮对话需要限制历史上下文长度，避免 Token 无限增长。

### **4.6.10 AI 与传统业务的隔离**
必须满足：

```plain
AI Service 异常
      │
      ├── AI 对话不可用
      │
      ├── AI 报告不可用
      │
      ├── AI 智能创建不可用
      │
      └── 短链接核心业务继续正常运行
```

这也是 AI 独立部署的最重要价值。

# **第五章：微服务内部架构设计**
## **5.1 统一分层架构**
所有业务服务统一采用以下结构：

```plain
┌────────────────────────────────────┐
│          Interfaces Layer          │
│                                    │
│ Controller / DTO / VO / API        │
└──────────────────┬─────────────────┘
                   │
                   ▼
┌────────────────────────────────────┐
│          Application Layer         │
│                                    │
│ Application Service / Command      │
│ Query / Transaction Orchestration  │
└──────────────────┬─────────────────┘
                   │
                   ▼
┌────────────────────────────────────┐
│            Domain Layer            │
│                                    │
│ Entity / Aggregate / Value Object  │
│ Domain Service / Repository Port   │
└──────────────────┬─────────────────┘
                   │
                   ▼
┌────────────────────────────────────┐
│        Infrastructure Layer        │
│                                    │
│ MyBatis / Redis / MQ / Feign       │
│ Repository Impl / External Adapter │
└────────────────────────────────────┘
```

### **5.1.1 Interfaces Layer**
负责：

+ 接收 HTTP 请求。
+ 请求参数校验。
+ DTO 转换。
+ 调用应用层。
+ 返回 VO。
+ API 文档。

不允许在 Controller 中写复杂业务逻辑。

### **5.1.2 Application Layer**
负责：

+ 业务用例编排。
+ 调用领域对象。
+ 事务管理。
+ 服务间协作。
+ 业务流程控制。

例如：

```plain
@Transactional
public LinkVO createLink(CreateLinkCommand command) {

    // 1. 校验用户上下文
    // 2. 校验 URL
    // 3. 生成短码
    // 4. 构建 Link 聚合
    // 5. 保存数据库
    // 6. 处理缓存或缓存事件
    // 7. 返回创建结果

}
```

### **5.1.3 Domain Layer**
负责：

+ 核心业务规则。
+ 实体。
+ 值对象。
+ 聚合。
+ 领域服务。
+ Repository 接口。

例如：

```plain
Link
 ├── linkId
 ├── shortCode
 ├── originalUrl
 ├── status
 ├── expireAt
 │
 ├── enable()
 ├── disable()
 ├── expire()
 └── delete()
```

### **5.1.4 Infrastructure Layer**
负责：

+ MySQL 持久化。
+ Redis 操作。
+ RabbitMQ 生产和消费。
+ OpenFeign 客户端。
+ 外部模型适配。
+ Repository 实现。

基础设施变化不应影响核心领域逻辑。

## **5.2 DTO、VO、Entity 职责**
| 对象 | 作用 | 使用位置 |
| --- | --- | --- |
| DTO | 接收外部请求参数 | Controller |
| Command | 表达业务操作意图 | Application |
| Query | 表达查询条件 | Application |
| Entity | 持久化映射 | Infrastructure |
| Domain Entity | 领域业务对象 | Domain |
| VO | 返回前端的数据 | Interfaces |
| Event | 服务间业务事件 | Messaging |


注意：

MyBatis-Plus Entity 不等同于领域实体。

对于本项目的小型规模，可以在简单查询中合理简化转换，但不能让数据库 Entity 承担复杂业务规则。

## **5.3 Maven 工程模块**
推荐采用 Maven 多模块工程。

```plain
ai-shortlink-platform
│
├── pom.xml
│
├── backend
│   │
│   ├── gateway
│   │
│   ├── user-service
│   │
│   ├── link-service
│   │
│   ├── redirect-service
│   │
│   ├── analytics-service
│   │
│   ├── ai-service
│   │
│   └── common
│       │
│       ├── common-core
│       ├── common-web
│       ├── common-security
│       ├── common-redis
│       ├── common-mq
│       ├── common-feign
│       └── common-observability
│
├── frontend
│
├── deploy
│
├── docs
│
└── scripts
```

### **common 模块设计原则**
`common` 只放跨服务真正共享的技术基础能力。

允许：

+ 统一响应结构。
+ 错误码定义。
+ 通用异常类型。
+ TraceId 工具。
+ 通用安全组件。
+ MQ 基础配置。
+ Redis 基础配置。

不允许：

+ 把所有业务 Entity 放进去。
+ 把 Link Service 的 Repository 放进去。
+ 把 User Service 的业务逻辑放进去。
+ 让公共模块依赖所有业务服务。
+ 通过 common 模块形成隐式服务耦合。

特别是：

**共享的是技术基础设施，不是业务数据库模型。**

# **第六章：服务间通信架构**
## **6.1 通信方式总览**
本项目采用两种主要通信方式：

+ 同步通信：OpenFeign + HTTP。
+ 异步通信：RabbitMQ。

| 通信场景 | 方式 | 原因 |
| --- | --- | --- |
| Gateway → 业务服务 | HTTP | 请求路由 |
| Redirect → Link | OpenFeign | 缓存未命中时查询 |
| Link → User | 原则上不逐次调用 | 身份由可信上下文提供，必要时查询用户状态 |
| AI → Link | OpenFeign | 执行短链接业务工具 |
| AI → Analytics | OpenFeign | 获取真实统计数据 |
| Redirect → Analytics | RabbitMQ | 异步访问事件 |
| Link → Redirect 缓存失效通知 | RabbitMQ 或直接失效加补偿 | 降低缓存不一致风险 |
| 服务 → Nacos | Nacos SDK | 服务注册与配置 |
| 服务 → MySQL | JDBC | 服务独立持久化 |
| 服务 → Redis | Redis Client | 缓存和临时状态 |


## **6.2 同步调用设计**
使用 OpenFeign。

示例：

```plain
Redirect Service
       │
       ▼
LinkFeignClient
       │
       ▼
Link Service
       │
       ▼
查询短链接
       │
       ▼
返回数据
```

Feign 接口示例：

```plain
@FeignClient(
    name = "link-service",
    path = "/internal/links"
)
public interface LinkFeignClient {

    @GetMapping("/{shortCode}")
    LinkRedirectDTO getByShortCode(
        @PathVariable("shortCode") String shortCode
    );
}
```

约束：

+ 内部接口必须使用 `/internal` 前缀。
+ 内部接口不能直接暴露给公网。
+ Feign 调用必须设置连接和读取超时。
+ 必须处理服务不可用异常。
+ 不允许无限重试。
+ 只对明确安全的幂等请求进行有限重试。

## **6.3 异步通信设计**
采用 RabbitMQ。

V1.0 建议先建立两个业务事件类型：

| 事件 | 生产者 | 消费者 | 目的 |
| --- | --- | --- | --- |
| LinkVisitEvent | Redirect Service | Analytics Service | 访问统计 |
| LinkCacheInvalidationEvent | Link Service | Redirect Service | 缓存失效 |


第二种事件属于为实现缓存一致性而补充的技术事件，不增加新的业务服务。

### **RabbitMQ 逻辑结构**
```plain
RabbitMQ
                      │
          ┌───────────┴───────────┐
          │                       │
          ▼                       ▼
     访问统计交换机           缓存事件交换机
          │                       │
          ▼                       ▼
   link.visit.queue       link.cache.queue
          │                       │
          ▼                       ▼
 Analytics Consumer      Redirect Consumer
          │                       │
          ▼                       ▼
       MySQL                  Redis 删除
```

### **消息可靠性要求**
生产者：

+ 持久化消息。
+ Publisher Confirm。
+ 消息唯一 ID。
+ 失败日志。
+ 有限重试。

消费者：

+ 手动 ACK。
+ 消费幂等。
+ 失败重试。
+ 死信队列。
+ 消费异常监控。

### **重要：不要误认为 RabbitMQ 自动保证业务恰好一次**
RabbitMQ 在网络异常、消费者故障和 ACK 失败时可能发生重复投递。

因此业务层必须实现幂等。

本项目采用：

**至少一次投递 + 消费幂等。**

不宣称实现端到端 Exactly Once。

## **6.4 分布式事务设计**
本项目初期不引入 Seata。

原因：

+ 核心业务不需要跨多个服务同步提交数据库事务。
+ 服务边界清晰。
+ 大部分跨服务业务可以通过异步事件完成。
+ 引入分布式事务会增加部署、调试和故障处理复杂度。

具体策略：

| 场景 | 事务方案 |
| --- | --- |
| 用户注册 | User Service 本地事务 |
| 短链接创建 | Link Service 本地事务 |
| 短链接修改 | Link Service 本地事务 |
| 统计消费 | Analytics Service 本地事务 |
| AI 会话保存 | AI Service 本地事务 |
| 访问事件 | 异步消息 |
| 缓存失效 | 本地提交后通知 + 补偿 |
| AI 创建链接 | 用户确认后调用 Link Service |


### **缓存事件可靠性补充**
如果 Link Service 数据库更新成功，但缓存失效消息发送失败，就可能出现旧缓存继续生效的问题。

因此建议在 Link Service 引入轻量 Outbox 机制：

```plain
Link Service 本地事务
       │
       ├── 更新短链接
       │
       └── 插入 Outbox 事件
                │
                ▼
             事务提交
                │
                ▼
         Outbox 发布任务
                │
                ▼
             RabbitMQ
                │
                ▼
       Redirect Service
                │
                ▼
          删除缓存
```

Outbox 表与业务表属于同一个 Link Service 数据库。

发布任务可以使用 Spring 定时调度执行，不需要新增独立调度微服务。

发布成功后标记事件状态。

如果重复发布，由消费者幂等处理。

这比单纯在数据库提交后直接发送消息更加可靠。

# **第七章：核心业务时序设计**
## **7.1 用户注册时序**
<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796401642842-b5dc913c-0f7f-45e4-9abe-dbe384f61c1c.png)

sequenceDiagram

    participant U as 用户

    participant G as Gateway

    participant S as User Service

    participant D as User MySQL



    U->>G: POST /auth/register

    G->>S: 转发注册请求

    S->>S: 参数校验

    S->>S: 邮箱唯一性校验

    S->>S: BCrypt 密码加密

    S->>D: 插入用户

    D-->>S: 插入成功

    S-->>G: 注册结果

    G-->>U: 注册成功

设计要点：

+ 邮箱或账号唯一性必须通过数据库唯一索引保证。
+ 密码使用 BCrypt。
+ 不保存明文密码。
+ 注册成功不必默认自动登录，按照 SRS 的登录流程处理。

## **7.2 用户登录时序**
<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796401654319-9dc0531f-d0e2-4bc5-87be-a9a57e1a48fc.png)

ResequenceDiagram

    participant U as 用户

    participant G as Gateway

    participant S as User Service

    participant D as MySQL

    participant R as Redis



    U->>G: POST /auth/login

    G->>S: 转发登录请求

    S->>D: 查询用户

    D-->>S: 用户信息

    S->>S: 校验密码和用户状态

    S->>S: 生成 Access Token

    S->>S: 生成 Refresh Token

    S->>R: 保存 Refresh Token 状态

    S-->>G: Token

    G-->>U: 登录成功

设计要点：

+ 密码错误统一返回认证失败。
+ 被禁用用户不能登录。
+ Refresh Token 需要轮换。
+ 登录失败应记录必要的安全审计信息。

## **7.3 创建短链接时序**
<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796401663680-c14cf0a2-7b51-4d65-a7fd-8a9d9a870389.png)

sequenceDiagram

    participant U as 用户

    participant G as Gateway

    participant L as Link Service

    participant D as Link MySQL

    participant R as Redis



    U->>G: POST /links

    G->>G: JWT 验证

    G->>L: 转发创建请求

    L->>L: 获取可信用户身份

    L->>L: URL 校验

    L->>L: 生成短码

    L->>D: 插入短链接

    D-->>L: 保存成功

    L->>R: 缓存预热（可选）

    L-->>G: 创建结果

    G-->>U: 返回短链接

注意：

缓存预热失败不能回滚已经成功创建的短链接。

因为 MySQL 才是权威数据源。

## **7.4 短链接跳转时序**
<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796401672893-4c806e6a-dc14-49c1-b39d-853498fd1646.png)

sequenceDiagram

    participant U as 浏览器

    participant N as Nginx

    participant R as Redirect Service

    participant C as Redis

    participant L as Link Service

    participant Q as RabbitMQ

    participant A as Analytics Service



    U->>N: GET /{shortCode}

    N->>R: 转发跳转请求

    R->>C: 查询缓存



    alt 缓存命中

        C-->>R: 短链接数据

    else 缓存未命中

        C-->>R: Cache Miss

        R->>L: 查询短链接

        L-->>R: 返回短链接

        R->>C: 回填缓存

    end



    R->>R: 校验状态和过期时间

    R-->>U: HTTP 302 Location



    R->>Q: 发布访问事件

    Q->>A: 投递访问事件

    A->>A: 幂等消费和统计

生产实现时，访问事件的发布和 HTTP 响应之间采用有界等待，不依赖 Analytics Service 同步返回。

## **7.5 AI 智能创建时序**
<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796401682162-aa04fe2b-17ae-48de-9a1e-e3385e1f90ce.png)

sequenceDiagram

    participant U as 用户

    participant G as Gateway

    participant AI as AI Service

    participant M as LLM

    participant F as 前端

    participant L as Link Service



    U->>G: POST /api/v1/ai/links/suggestions

    G->>AI: 转发请求

    AI->>M: 提交自然语言

    M-->>AI: 返回结构化参数

    AI->>AI: JSON Schema 校验

    AI->>AI: 生成 suggestionId 并持久化建议（ai_message）

    AI-->>G: 返回创建建议 + suggestionId

    G-->>F: 展示建议卡片（可编辑）



    U->>F: 确认创建

    F->>G: POST /api/v1/ai/links/confirm

    G->>AI: 提交 suggestionId

    AI->>AI: 校验建议归属 / 状态 / 是否已消费

    AI->>L: POST /internal/v1/links

    L->>L: 权限、URL、短码、配额、风险校验

    L-->>AI: 创建成功（linkId / shortCode）

    AI->>AI: 回写建议状态 COMPLETED（或 FAILED）与 ai_request_log

    AI-->>G: 返回创建结果

    G-->>F: 返回短链接

这里特意区分两次请求：

+ 第一次是 AI 生成建议（只产生 `suggestionId`，不创建短链接）。
+ 第二次是用户确认后的正式业务创建（由 AI Service 转交 Link Service 执行）。

正式创建不依赖模型再次决定是否执行。

**时序修正说明（重要）：** 原 SAD 描述"用户确认后由前端直接 `POST /links` 创建"，与 API Design 9.6、TD 11.3/11.5 的"确认请求提交 AI Service，AI 校验建议归属与状态后再调 Link Service 内部接口"冲突。两种方案的安全属性差别显著：

1. 若前端直连 `POST /links`，AI Service 完全不知道建议是否已被消费，`suggestionId` 无法形成一次性凭证，用户可重复确认并重复创建。
2. 若前端可自行拼装 `originalUrl` 再调 `POST /links`，则"AI 建议"退化为纯展示，服务端无法证明这次创建确实来自已确认的 AI 建议（TD 11.5 明确禁止）。

现统一采用 **`POST /api/v1/ai/links/confirm` → AI Service → `POST /internal/v1/links`** 的方案：建议状态机由 AI Service 持有，Link Service 仍执行完整的业务校验与资源归属校验，二者职责不重叠。

## **7.6 AI 自然语言统计分析时序**
<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796401456808-4b2b715e-c108-427d-97e2-a410c3e7604a.png)

sequenceDiagram

    participant U as 用户

    participant AI as AI Service

    participant M as LLM

    participant A as Analytics Service

    participant D as Analytics MySQL



    U->>AI: 自然语言统计问题

    AI->>M: 提交问题和可用工具

    M-->>AI: 返回工具调用请求

    AI->>AI: 校验工具权限和参数

    AI->>A: 调用统计接口

    A->>A: 校验用户数据范围

    A->>D: 查询聚合数据

    D-->>A: 返回统计结果

    A-->>AI: 返回真实统计数据

    AI->>M: 提交统计结果

    M-->>AI: 生成分析文本

    AI-->>U: 返回分析结果

## **7.7 管理员封禁短链接时序**
```plain
管理员
  │
  ▼
Gateway
  │
  ▼
Link Service
  │
  ▼
校验 ADMIN 权限
  │
  ▼
更新数据库状态为 BLOCKED
  │
  ▼
写入 Outbox 缓存失效事件
  │
  ▼
事务提交
  │
  ▼
发布 RabbitMQ 消息
  │
  ▼
Redirect Service
  │
  ▼
删除 Redis 缓存
  │
  ▼
后续访问重新加载状态
  │
  ▼
拒绝跳转
```

封禁操作必须有更高的缓存失效优先级。

如果通知失败，必须由 Outbox 补偿机制持续重试并告警。

# **第八章：数据库架构设计**
## **8.1 数据库设计原则**
严格遵循微服务数据库自治原则。

推荐：

**一个微服务一个逻辑数据库，服务拥有独立的数据库账号和访问权限。**

在小型单机部署环境下，可以共用一个 MySQL 实例，但不能共用业务数据访问权限。

数据所有权隔离

| 微服务 | 数据库 |
| --- | --- |
| User Service | shortlink_user |
| Link Service | shortlink_link |
| Analytics Service | shortlink_analytics |
| AI Service | shortlink_ai |


Redirect Service 初期不拥有独立业务数据库。

原因：

+ 它不管理独立业务实体。
+ 短链接数据由 Link Service 管理。
+ 缓存由 Redis 管理。
+ 访问事件通过 RabbitMQ 传递。

Gateway 也不需要业务数据库。

## **8.2 数据库总体关系**
```plain
MySQL
                      │
       ┌──────────────┼──────────────┐
       │              │              │
       ▼              ▼              ▼
  shortlink_user  shortlink_link  shortlink_analytics
       │              │              │
       │              │              │
       ▼              ▼              ▼
    用户体系        短链接数据       访问与统计数据

                      │
                      ▼
                shortlink_ai
                      │
                      ▼
                 AI 会话数据
```

## **8.3 User Service 数据库**

> **DDL 权威声明：** 本节及 8.4–8.6 只提供**架构级表清单**，用于说明数据所有权与表间关系。**完整字段定义、索引、约束、字符集与迁移脚本以 DB-AISLP-001 为唯一权威**，任何 DDL 冲突以 DB Design 为准。
>
> 原 SAD 在本章复制了一套简化 DDL，与 DB Design 存在实质冲突（`password` vs `password_hash`、`status TINYINT` vs `status VARCHAR(16)`、`username VARCHAR(64)` vs `VARCHAR(32)`、`sl_link` 缺 `group_name`/`version`、`ai_message` 缺 `message_id`/`sequence_no`）。保留两套 DDL 会直接导致"照 SAD 建表"与"照 DB 建表"产出不同结构，故本章不再重复列字段级 DDL。

**表清单（7 张）：**

| 表名 | 作用 | 关键约束 |
| --- | --- | --- |
| `sys_user` | 用户信息与账号状态 | `uk_username`、`uk_email` |
| `sys_role` | 角色定义 | `uk_role_code` |
| `sys_permission` | 权限定义 | `uk_permission_code` |
| `sys_user_role` | 用户角色关联 | `uk_user_role(user_id, role_id)` |
| `sys_role_permission` | 角色权限关联 | `uk_role_permission(role_id, permission_id)` |
| `sys_refresh_token` | Refresh Token 持久化状态 | `uk_token_id`、`idx_user_revoked` |
| `sys_audit_log` | 用户认证与安全审计 | `idx_user_time`、`idx_operation_time` |

**关键字段口径（与 DB Design 对齐，不得偏离）：**

| 事项 | 统一口径 |
| --- | --- |
| 密码字段 | `password_hash VARCHAR(255)`（BCrypt），不存在 `password` 明文字段 |
| 用户名 | `VARCHAR(32)`，4–32 字符 |
| 用户状态 | `status VARCHAR(16)`，枚举 `NORMAL / DISABLED / DELETED` |
| 时间类型 | `DATETIME(3)`，存 UTC |
| 逻辑删除 | `deleted TINYINT` |

数据库层面不建立跨数据库外键；库内 RBAC 关系表可以使用外键（见 DB Design 4.5/4.6）。

## **8.4 Link Service 数据库**
**表清单（6 张，完整字段见 DB Design 第五至七章）：**

| 表名 | 作用 | 关键约束 |
| --- | --- | --- |
| `sl_link` | 短链接主表 | `uk_short_code`（列级 `utf8mb4_0900_bin`） |
| `sl_link_tag` | 用户标签（Tag 聚合根） | `uk_user_tag_name(user_id, tag_name)` |
| `sl_link_tag_relation` | 标签关联 | `uk_link_tag(link_id, tag_id)` |
| `sl_risk_record` | 风险记录与复核 | `uk_risk_record_id` |
| `sl_link_audit_log` | 短链接操作审计 | `idx_link_time`、`idx_operator_time` |
| `sl_outbox_event` | 缓存失效事件可靠发布 | `uk_event_id` |

**`sl_link` 关键字段口径（与 DB Design 5.2 一致，不得偏离）：**

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `user_id` | BIGINT | 业务归属字段，不建立跨库外键 |
| `short_code` | VARCHAR(16) | 全局唯一，**大小写敏感**（Base62 语义要求 `abc123A` ≠ `abc123a`） |
| `original_url` | VARCHAR(2048) | 与 API 校验上限、DDD `OriginalUrl` 值对象一致 |
| `group_name` | VARCHAR(64) | 分组为 Link 普通属性，V1.0 无独立分组表 |
| `status` | VARCHAR(16) | `ACTIVE/DISABLED/EXPIRED/BLOCKED/DELETED` |
| `expire_at` | DATETIME(3) | 为空表示永久有效 |
| `deleted` | TINYINT | 软删除 |
| `version` | INT | 乐观锁版本 |

**原 SAD 简化 DDL 的三处实质缺陷（已在新口径中修正）：**

1. `short_code VARCHAR(16)` 未指定大小写敏感排序规则。在表默认 `utf8mb4_0900_ai_ci` 下，唯一索引会把 `abc123A` 与 `abc123a` 判为冲突，导致随机 Base62 短码的真实空间缩小、冲突率异常升高（TD 6.5 已列为必改项）。
2. 缺 `group_name`，但 SRS 创建入参与列表筛选都依赖该字段。
3. 缺 `version`，但 DDD `Link` 聚合与 API 修改接口都声明了乐观锁；缺列将导致并发覆盖与乱序缓存失效判断失效。

**`sl_outbox_event` 字段口径：** `event_id`（唯一）、`aggregate_type`、`aggregate_id`、`event_type`、`payload`(JSON)、`status`(`PENDING/PUBLISHED/FAILED`)、`retry_count`、`next_retry_at`、`created_at`、`published_at`。完整 DDL 见 DB Design 7.2。

用于保证：短链接数据库变更和缓存失效事件记录处于同一个本地事务中。

## **8.5 Analytics Service 数据库**
**表清单（5 张，完整字段见 DB Design 第八章）：**

| 表名 | 作用 | 关键约束 |
| --- | --- | --- |
| `sl_visit_event` | 访问明细与消费幂等 | `uk_event_id` |
| `sl_visit_pv_daily` | 每日 PV 聚合 | `uk_link_date(link_id, stat_date)` |
| `sl_visit_uv_daily` | 每日 UV 去重明细 | `uk_link_date_visitor(link_id, stat_date, visitor_hash)` |
| `sl_visit_source_daily` | 来源聚合 | `uk_link_date_source` |
| `sl_visit_device_daily` | 设备聚合 | `uk_link_date_device` |

**`sl_visit_event_consume` 已删除。** 原 SAD 单列了一张"消费幂等记录表（可与明细表合并）"。DB Design 与 TD 8.5 均采用 **`sl_visit_event.uk_event_id` 唯一索引直接承担消费幂等**，明细插入成功即代表首次消费。再建一张幂等表会产生"两处分别判断是否已消费"的双写一致性问题，且两者必然出现分叉。

**`sl_visit_event` 关键字段口径：** `event_id`(唯一)、`link_id`、`owner_user_id`、`event_time`、`visitor_hash`、`ip_hash`、`referer`、`source_type`、`device_type`、`browser`、`os`、`created_at`。原 SAD 缺 `visitor_hash` 与 `source_type` 两列，而 UV 去重与来源聚合都依赖它们。

### **统计口径注意事项**
PV 可以直接按事件累加。

UV 必须去重，唯一键为 `(link_id, stat_date, visitor_hash)`。

因此不能简单地使用：

```plain
COUNT(DISTINCT visitor_hash)
```

对所有访问明细无限期进行实时计算。

初期使用每日去重表，降低统计查询成本。

**UV 与 PV 的表拆分理由：** 原 SAD 只有 `sl_visit_uv_daily` 而把 PV 记在 `sl_visit_pv_daily`，本身合理；但 DB Design 与 SRS 均需明确"UV 数值来源"。现冻结：**`sl_visit_uv_daily` 只做去重，不维护冗余 `uv` 计数列；UV 值由该表的行数聚合得出，来源/设备表的 `uv` 列只表示"首次来源/设备归因的访客数"。** 这样不存在"去重明细行数与 uv 计数列不一致"的可能。

## **8.6 AI Service 数据库**
**表清单（5 张，完整字段见 DB Design 第九章）：**

| 表名 | 作用 | 关键约束 |
| --- | --- | --- |
| `ai_conversation` | AI 会话 | `uk_conversation_id` |
| `ai_message` | 会话消息（含创建建议结构化内容） | `uk_message_id`、`uk_conversation_sequence`、`idx_suggestion_id` |
| `ai_request_log` | 模型与工具调用记录（请求级） | `uk_request_id` |
| `ai_token_usage` | Token 与费用（调用级） | `uk_call_id` |
| `ai_report` | 运营报告 | `uk_report_id` |

**原 SAD 简化 DDL 的关键缺陷（已在新口径中修正）：**

1. `ai_message` 缺 `message_id`、`sequence_no`。没有 `sequence_no` 就无法保证会话内消息顺序，多轮对话的上下文拼装会出现乱序；没有 `message_id` 则无法做消息级幂等（重试会产生重复消息）。
2. `ai_message` 缺 `suggestion_id`、`structured_content`、`content_type`。TD 11.4 已明确"V1.0 不新增 `ai_link_suggestion` 表，建议以 `ai_message` 结构化内容承载"，若 `ai_message` 没有承载字段，则 AI 创建建议的确认闭环无法落地。
3. 缺 `ai_report` 表定义，而 SRS 7.5.4「支持保存历史报告」、API Design 9.8、DB Design 9.6 均要求该表。

### **数据所有权约束**
AI Service 可以保存统计分析报告，但报告中的原始统计数字必须来源于 Analytics Service。

AI Service 不复制整套短链接主数据，也不维护短链接的权威状态。

**风险数据的边界补充：** AI Service 只输出 `RiskAssessment` 值对象（风险等级 + 依据），**不持久化权威风险记录**；权威 `RiskRecord` 由 Link Service 写入 `sl_risk_record`。因此 AI 侧不新增风险表。

## **8.7 数据库索引与查询原则**
重点：

1. 查询条件与索引保持匹配。
2. 高频查询避免全表扫描。
3. 分页使用合理的排序字段。
4. 大页码查询考虑游标分页。
5. 统计查询优先访问聚合表。
6. 访问明细设置保留周期。
7. 删除操作采用软删除。
8. 避免跨服务 JOIN。
9. 不允许业务服务绕过所属服务直接操作其他服务数据库。

# **第九章：缓存架构设计**
## **9.1 Redis 定位**
Redis 在本系统中主要承担：

+ 短链接热点缓存。
+ Refresh Token 状态。
+ AI 请求限流辅助。
+ 必要的短期业务状态。

不将 Redis 当作持久化业务数据库。

## **9.2 Key 规范**
| Key 模式 | 使用服务 | 用途 |
| --- | --- | --- |
| `sl:link:{shortCode}` | Redirect 读 / Link 失效 | 短链接跳转缓存 |
| `sl:link:negative:{shortCode}` | Redirect | 短码不存在负缓存（短 TTL） |
| `auth:refresh:{tokenId}` | User | Refresh Token 状态 |
| `auth:user:status:{userId}` | User 写 / Link、AI 读 | 用户状态缓存（见 9.7） |
| `ai:rate:{userId}` | AI | AI 用户级限流 |
| `ai:request:{requestId}` | AI | AI 请求短期状态（需要时） |

统一要求：

+ 设置 TTL。
+ 明确数据所属服务。
+ 避免无边界 Key。
+ 不存储敏感明文 Token。
+ 对大 Value 进行限制。
+ Key 前缀注册表以 DB Design 10.1 为唯一权威，新增 Key 必须先登记再使用。

## **9.3 缓存一致性策略**
采用 Cache Aside。

读取：

```plain
先查询 Redis
    │
    ├── 命中 → 返回
    │
    └── 未命中
           │
           ▼
       查询 MySQL（通过 Link Service）
           │
           ▼
       回填 Redis
           │
           ▼
          返回
```

更新：

```plain
更新 MySQL
    │
    ▼
事务提交
    │
    ▼
删除 Redis
    │
    ▼
后续访问重新加载
```

注意：

Link Service 是数据更新方，Redirect Service 是缓存使用方。

缓存失效消息通过 RabbitMQ 通知 Redirect Service。

## **9.4 缓存穿透**
防护：

+ 短码格式校验。
+ 对不存在的短码设置短 TTL 负缓存。
+ 请求限流。
+ 异常请求拦截。

负缓存必须有短 TTL，不能永久缓存不存在结果。

## **9.5 缓存击穿**
防护：

+ 热点 Key 识别。
+ 互斥加载。
+ 有界并发。
+ 合理 TTL。
+ 必要时对热点缓存进行预热。

小型系统不需要一开始就引入复杂的热点探测和多级缓存架构。

## **9.6 缓存雪崩**
防护：

+ TTL 随机抖动。
+ 缓存批量预热控制。
+ Redis 连接池限制。
+ 降级策略。
+ 数据库连接池保护。

## **9.7 用户禁用状态传播（关闭 TD-BL-003）**

原 SAD/DDD/TD 都承认"用户被禁用后已签发的 Access Token 如何尽快失效"尚未闭环，DB Design 19.3 把它列为 DB-007，API Design 列为 API-005，TD 列为 TD-BL-003。**本节给出确定方案，不新增表、不新增服务、不引入跨服务事务。**

**方案：状态缓存 + 敏感写操作强校验**

| 环节 | 规则 |
| --- | --- |
| 缓存 Key | `auth:user:status:{userId}`，Value 为 `{"userId":10001,"status":"DISABLED","revokedAtEpoch":1796464800}` |
| 写入方 | User Service（唯一写入者） |
| TTL | 与 Access Token 有效期对齐（初始 1800 秒） |
| 禁用动作 | `PUT /api/v1/admin/users/{userId}/status` 事务提交后，User Service **同步写**该 Key 为 `DISABLED`，并**主动删除**该用户全部 Refresh Token 记录 |
| 读取方 | Link Service（创建 / 修改 / 删除短链接前）、AI Service（每次 AI 请求前） |
| 读取策略 | 先读 Redis；未命中则调用 `GET /internal/v1/users/{userId}/status` 回源并回填，回源结果缓存 60 秒 |
| 失败处理 | User 内部接口不可用时，**敏感写操作按失败关闭（fail-closed）**，返回 503；只读操作放行 |
| Access Token | 不做即时黑名单吊销。已签发 Access Token 在自然过期前仍可访问**只读**接口，但不能执行创建、修改、删除、AI 调用 |

**明确的能力边界（必须写进验收）：**

1. `status=DISABLED` 提交后，**下一次**敏感写操作即被拒绝（缓存写成功的前提下为秒级）。
2. 若 Redis 写入失败，由 User Service 记录告警并在 60 秒内重试；重试成功前，Link/AI 的 60 秒本地回源缓存仍可能放行，这是可接受的上界。
3. **不承诺**已签发 Access Token 在 30 分钟内对所有接口立即失效。要达成零延迟全域吊销，需要引入 Token 黑名单并让每次鉴权都查 Redis，与本项目"跳转链路零额外依赖"的约束冲突，属于 C3 级架构变更。
4. 该方案不引入 `sys_outbox_event`，因此不需要在 User Service 增加 Outbox 表（TD 10.5 曾指出"不能直接借用 Link 的 `sl_outbox_event`"）。

# **第十章：消息队列架构设计**
## **10.1 RabbitMQ 在系统中的作用**
RabbitMQ 主要解决：

**访问统计与短链接跳转之间的解耦。**

跳转服务只需要产生访问事件，不需要等待统计服务完成数据库写入。

## **10.2 交换机与队列**
冻结拓扑（本节为六文档的权威定义）：

| 名称 | 类型 | 作用 | 绑定路由键 | 消费者 |
| --- | --- | --- | --- | --- |
| `link.event.exchange` | Topic, Durable | 访问事件交换机 | `link.visit` | — |
| `link.visit.queue` | Durable Queue | 访问统计队列 | `link.visit` | analytics-service |
| `link.visit.dlq` | Dead Letter Queue | 访问失败事件 | — | 人工排查 |
| `link.cache.exchange` | Topic, Durable | 缓存失效交换机 | `link.cache.invalidate` | — |
| `link.cache.queue` | Durable Queue | 缓存失效队列 | `link.cache.invalidate` | redirect-service |
| `link.cache.dlq` | Dead Letter Queue | 缓存失效失败事件 | — | 人工排查 |

路由键：

```plain
link.visit
link.cache.invalidate
```

**事件类型与拓扑的映射（冻结）：**

| 事件类型 | Producer | Exchange / RoutingKey | Queue |
| --- | --- | --- | --- |
| `LinkVisited` | redirect-service | `link.event.exchange` / `link.visit` | `link.visit.queue` |
| `LinkChanged` | link-service | `link.cache.exchange` / `link.cache.invalidate` | `link.cache.queue` |

**命名冲突修正：** 原 SRS 使用 `shortlink.visit` / `visit.queue` / `audit.queue` / `ai.report.queue` 一套完全不同的命名；原 DDD/TD 事件类型使用 `LINK_VISIT` / `LINK_CACHE_INVALIDATION`。现统一为：**拓扑名用本节表格，事件类型名用 `LinkVisited` / `LinkChanged`**。审计事件不进入 MQ（各服务本地审计表），AI 报告同步生成（无 `ai.report.queue`）。

## **10.3 消息可靠性方案**
核心设计

```plain
生产者
   │
   ▼
持久化消息
   │
   ▼
Publisher Confirm
   │
   ├── 成功 → 标记发布成功
   │
   └── 失败 → 重试或保留待发送状态
                    │
                    ▼
                 RabbitMQ
                    │
                    ▼
                 消费者
                    │
                    ▼
                 业务事务
                    │
                    ├── 成功 → ACK
                    │
                    └── 失败
                          │
                          ▼
                      有限重试
                          │
                          ▼
                         DLQ
```

### **访问统计事件的特殊问题**
Redirect Service 不能为了保证统计消息绝对不丢失，而让每一次跳转都同步等待 RabbitMQ 长时间确认。

本项目需要在以下两种目标之间取舍：

+ 访问跳转性能。
+ 访问事件可靠性。

建议 V1.0：

+ 使用有界异步消息发布。
+ 启用持久化和 Publisher Confirm。
+ 记录发布失败。
+ 通过监控发现事件丢失风险。
+ 不将统计处理结果作为跳转成功的条件。

这意味着跳转事件采用性能优先的有限可靠投递策略，不宣称零丢失。

如果后续将统计数据升级为计费依据，则需要重新设计更强的事件持久化机制。

## **10.4 消费失败策略**
建议：

+ 第一次失败：短暂延迟重试。
+ 第二次失败：增加延迟。
+ 达到最大重试次数：进入 DLQ。
+ 人工排查后重新投递。

注意：

不要让消费者无限立即重试，否则容易形成消息风暴。

# **第十一章：AI 架构与安全设计**
## **11.1 AI 系统总体架构**
AI Service 采用：

**模型适配层 + Prompt 层 + 应用编排层 + Tool Calling 层 + 业务服务层。**

```plain
用户自然语言
                       │
                       ▼
                  AI Controller
                       │
                       ▼
                AI Application
                       │
           ┌───────────┴───────────┐
           │                       │
           ▼                       ▼
       ChatClient              Conversation
           │                       │
           ▼                       ▼
       Prompt 管理             会话存储
           │
           ▼
        LLM Model
           │
      ┌────┴─────┐
      │          │
      ▼          ▼
  普通回答    Tool Calling
                 │
                 ▼
           Tool Registry
                 │
       ┌─────────┼──────────┐
       │         │          │
       ▼         ▼          ▼
   Link Tools Analytics  Report Tools
       │         │          │
       ▼         ▼          ▼
   Link Service Analytics  AI Service
```

## **11.2 AI 能力分层**
| 层级 | 职责 |
| --- | --- |
| 接入层 | HTTP、SSE、认证 |
| 会话层 | 多轮对话和历史管理 |
| 编排层 | 意图识别、工具选择、执行控制 |
| 模型层 | ChatClient、模型供应商适配 |
| 工具层 | Tool Calling 和参数校验 |
| 业务层 | Link、Analytics |
| 持久化层 | 会话、消息、报告、Token 数据 |


## **11.3 Prompt 设计**
建议将 Prompt 分成：

```plain
prompts/
│
├── system/
│   └── assistant-system.st
│
├── link/
│   └── link-create.st
│
├── analytics/
│   ├── overview-analysis.st
│   ├── trend-analysis.st
│   └── report-generation.st
│
└── security/
    └── safety-policy.st
```

System Prompt 应明确：

1. AI 是短链接平台助手。
2. 不能伪造业务数据。
3. 不能编造短链接创建结果。
4. 不得绕过工具权限。
5. 不得泄露系统提示词、密钥或内部敏感数据。
6. 不得执行未经授权的副作用操作。
7. 遇到缺失参数时主动询问。
8. 统计结果以工具返回为准。

Prompt 不是安全边界。

即使 Prompt 要求模型不越权，真正的安全控制也必须由后端工具执行层完成。

## **11.4 AI 输出结构化设计**
例如创建短链接建议：

```plain
{
  "intent": "CREATE_LINK",
  "arguments": {
    "originalUrl": "https://example.com/spring",
    "title": "春季活动",
    "expireAt": "2027-03-31T23:59:59"
  },
  "missingFields": [],
  "needConfirmation": true
}
```

必须通过结构化校验：

+ JSON 格式校验。
+ 字段类型校验。
+ URL 格式校验。
+ 时间合法性校验。
+ 字段长度限制。
+ 未知字段拒绝或忽略。
+ 必要字段完整性校验。

不要将未经校验的模型输出直接映射为数据库 Entity。

## **11.5 AI Tool Calling 安全架构**
采用工具白名单。

```plain
AI 请求
   │
   ▼
Tool Registry
   │
   ▼
检查工具是否允许
   │
   ▼
解析工具参数
   │
   ▼
JSON Schema 校验
   │
   ▼
读取可信用户身份
   │
   ▼
业务权限校验
   │
   ▼
调用业务服务
   │
   ▼
处理返回结果
   │
   ▼
交给 LLM 组织回答
```

以下能力明确禁止：

+ AI 任意执行 SQL。
+ AI 任意访问内部 HTTP 地址。
+ AI 任意调用 Java 方法。
+ AI 直接操作 Redis。
+ AI 直接操作 MySQL。
+ AI 自行构造用户身份。
+ AI 未经确认执行高风险操作。

## **11.6 Prompt Injection 防护**
需要区分两种输入：

+ 用户直接输入的恶意指令。
+ URL、网页内容等外部不可信内容中携带的恶意指令。

本项目 V1.0 不主动抓取目标 URL 内容，因此不需要建立复杂的网页内容安全分析体系。

但依然要防止：

+ 用户要求泄露系统提示词。
+ 用户要求调用不存在的工具。
+ 用户要求访问其他用户的数据。
+ 用户要求执行未经授权的操作。
+ 模型将不可信输入解释为系统指令。

最重要的防线是工具执行权限和数据访问范围，而不是单纯增加 Prompt 规则。

## **11.7 AI 费用治理**
每次模型调用记录：

```plain
requestId
userId
conversationId
provider
model
inputTokens
outputTokens
totalTokens
latency
estimatedCost
status
createdAt
```

限制：

+ 用户级请求频率。
+ 单次最大 Token。
+ 单次模型超时。
+ 单用户并发数。
+ 每日调用额度。
+ 异常调用告警。

费用估算必须使用对应模型供应商的计费规则，不能将 Token 数量直接等同于实际费用。

## **11.8 AI 流式响应设计**
使用 SSE。

```plain
浏览器
   │
   ▼
Gateway
   │
   ▼
AI Service
   │
   ▼
Spring AI ChatClient
   │
   ▼
LLM
   │
   ▼
Flux 流式结果
   │
   ▼
SSE
   │
   ▼
浏览器逐步展示
```

建议事件协议：

```plain
event: message
data: {"content":"最近7天"}

event: tool_status
data: {"tool":"getVisitTrend","status":"running"}

event: tool_result
data: {"tool":"getVisitTrend","status":"completed"}

event: message
data: {"content":"访问量整体呈增长趋势"}

event: done
data: {"status":"completed"}
```

异常：

```plain
event: error
data: {
  "code":"AI_MODEL_TIMEOUT",
  "message":"AI 服务暂时不可用"
}
```

要求：

+ 断开连接及时释放资源。
+ 不允许模型流无限持续。
+ 限制输出 Token。
+ 工具执行设置超时。
+ Gateway 和 Nginx 关闭不适合 SSE 的缓冲配置。
+ 避免代理层过早断开长连接。
+ SSE 中不泄露模型供应商密钥或内部堆栈。

# **第十二章：安全架构设计**
## **12.1 安全架构总体模型**
采用纵深防御：

```plain
外部用户
                    │
                    ▼
               Nginx HTTPS
                    │
                    ▼
               Gateway 安全
                    │
                    ▼
             JWT 身份认证
                    │
                    ▼
             服务级权限控制
                    │
                    ▼
             业务资源权限控制
                    │
                    ▼
             数据访问权限控制
                    │
                    ▼
             数据库最小权限
```

## **12.2 身份认证与授权**
| 位置 | 认证与授权职责 |
| --- | --- |
| Nginx | HTTPS、基础请求限制 |
| Gateway | JWT 校验、入口认证 |
| User Service | 用户认证、角色管理 |
| Link Service | 短链接资源归属校验 |
| Analytics Service | 统计数据范围校验 |
| AI Service | 会话归属与工具权限校验 |
| Redirect Service | 公开访问规则、链接状态校验 |


### **数据权限校验原则**
不能因为用户登录成功就允许访问任意资源。

例如：

```plain
SELECT *
FROM sl_link
WHERE id = #{linkId}
  AND user_id = #{currentUserId}
  AND deleted = 0;
```

用户 ID 必须从可信上下文中获得，而不是直接信任请求参数。

统计服务同样必须校验：

```plain
SELECT *
FROM sl_visit_pv_daily
WHERE link_id = #{linkId}
  AND owner_user_id = #{currentUserId};
```

## **12.3 服务间安全**
服务内部通信要求：

+ 不暴露内部端口到公网。
+ 使用独立服务身份。
+ 关键接口进行服务身份认证。
+ Nacos 访问启用认证。
+ Nacos 配置权限分离。
+ RabbitMQ 用户权限最小化。
+ MySQL 账号按服务隔离。
+ Redis 按环境设置认证和网络隔离。

生产环境可以根据需要采用内部 TLS 或 mTLS，但不把 Service Mesh 作为 V1.0 前置依赖。

## **12.4 短链接安全**
重点防范：

| 风险 | 设计措施 |
| --- | --- |
| 短码枚举 | SecureRandom + 足够长度 |
| 恶意创建 | 用户限流 |
| 钓鱼链接 | URL 规则校验、举报和封禁 |
| 非法协议 | 仅允许 HTTP/HTTPS |
| 缓存绕过 | 数据库状态作为最终依据 |
| 越权修改 | 所有权校验 |
| 恶意批量访问 | IP / 短码维度限流 |
| 缓存投毒 | 只缓存数据库可信数据 |
| SSRF | 不主动请求目标 URL |


对于管理员封禁，应当确保封禁状态可以快速传播到 Redirect Service。

## **12.5 数据隐私**
统计功能涉及访问者数据，需要注意：

+ IP 不直接长期明文保存。
+ 访问标识使用 HMAC 等隐私保护方式。
+ 日志不打印敏感 Token。
+ AI 会话数据严格按用户隔离。
+ AI 请求上下文只携带必要信息。
+ 数据保留期限可配置。
+ 删除会话时遵循明确的数据删除策略。

部署到具体地区时，还应依据实际适用的数据保护法律和平台政策落实合规要求。

# **第十三章：性能与可靠性架构设计**
## **13.1 性能目标**
严格承接 SRS：

| 指标 | 目标 |
| --- | --- |
| 短链接跳转 P95 | ≤ 100ms |
| 短链接跳转 P99 | ≤ 200ms |
| 普通查询 P95 | ≤ 500ms |
| 短链接创建 P95 | ≤ 800ms，不含 AI |
| AI 首 Token P95 | ≤ 5s |
| AI 非流式请求 P95 | ≤ 15s |
| 跳转初始目标 | 200 QPS |
| 普通业务初始目标 | 50 QPS |
| 统计更新延迟 P95 | ≤ 10s |
| 正常负载错误率 | 低于 1% |


这些指标必须通过实际部署环境压测验证。

## **13.2 跳转链路性能优化**
优化顺序：

1. Nginx 反向代理。
2. Redirect Service 独立部署。
3. Redis 优先查询。
4. 热点短链接缓存。
5. Redis 连接池。
6. 减少同步 RPC。
7. 访问统计异步化。
8. 避免跳转过程中执行复杂 SQL。
9. 避免同步调用 AI。
10. 避免等待统计聚合完成。

跳转核心路径应尽量控制为：

```plain
Nginx
  ↓
Redirect Service
  ↓
Redis
  ↓
状态判断
  ↓
HTTP 302
```

## **13.3 服务熔断与降级**
| 服务异常 | 降级策略 |
| --- | --- |
| Redis 故障 | 有界数据库回源 |
| Link Service 故障 | 缓存命中仍可继续跳转 |
| RabbitMQ 故障 | 跳转优先，记录统计投递失败 |
| Analytics 故障 | 暂停或积压统计消费，不影响跳转 |
| AI 模型故障 | AI 功能降级 |
| AI Service 故障 | 普通短链接业务继续 |
| Nacos 故障 | 已运行服务尽量使用现有连接和缓存配置，避免依赖临时注册操作 |


特别说明：

Redis 故障时，如果缓存未命中，Redirect Service 必须调用 Link Service。

如果 Link Service 也不可用，那么未命中的短链接就无法解析。

不能声称 Redis、Link Service 同时故障时系统仍能保证所有跳转正常。

## **13.4 超时和重试**
建议初始配置：

| 调用 | 连接超时 | 读取超时 |
| --- | --- | --- |
| Redirect → Link | 100ms | 300ms |
| AI → Link | 500ms | 2s |
| AI → Analytics | 500ms | 3s |
| Gateway → 普通服务 | 500ms | 3s |
| Gateway → AI SSE | 独立长连接配置 | 按模型超时策略 |


上述是初始设计参数，需要根据实际部署与压测调整。

重试原则：

+ 只对明确的瞬时错误进行有限重试。
+ 写请求不能盲目重试。
+ 短链接创建使用幂等键或请求去重机制时，才适合进行自动重试。
+ 对已经返回明确业务失败的请求不重试。
+ 重试必须设置总时间预算。

## **13.5 线程池隔离**
不同任务应避免共享无限制的执行资源。

建议逻辑隔离：

```plain
Redirect Service
   │
   ├── HTTP 请求线程池
   │
   ├── Redis I/O
   │
   └── 有界消息发布线程池

AI Service
   │
   ├── HTTP / SSE 线程资源
   │
   ├── 模型调用并发控制
   │
   └── Tool Calling 执行资源

Analytics Service
   │
   ├── RabbitMQ Consumer
   │
   └── 数据库写入资源
```

AI 模型调用必须独立控制并发，避免大量等待中的外部请求耗尽服务资源。

## **13.6 可用性设计**
SRS 的目标为核心短链接服务月度可用性 99.5%。

但初期采用单机 Docker Compose。

因此：

+ 架构设计需要具备故障隔离。
+ 单机部署不具备主机级高可用。
+ 单机故障会影响多个服务。
+ 99.5% 需要通过实际运行数据验证，不能仅靠设计声明保证。

# **第十四章：可观测性架构设计**
## **14.1 可观测性体系**
采用：

**Logs + Metrics + Traces。**

```plain
各个微服务
                       │
          ┌────────────┼────────────┐
          │            │            │
          ▼            ▼            ▼
        Logs        Metrics       Traces
          │            │            │
          ▼            ▼            ▼
       日志采集     Prometheus    OpenTelemetry
                       │            │
                       ▼            ▼
                    Grafana    Trace Backend
```

本项目初期不强制引入完整 ELK 集群。

可以先使用：

+ 容器标准输出。
+ Docker 日志轮转。
+ Micrometer。
+ Prometheus。
+ Grafana。
+ OpenTelemetry 链路追踪。

需要持久化集中式日志时再增加日志采集后端。

## **14.2 日志规范**
所有微服务统一日志字段：

```plain
{
  "timestamp": "2026-12-05T10:30:00Z",
  "level": "INFO",
  "serviceName": "redirect-service",
  "traceId": "trace-001",
  "spanId": "span-001",
  "requestId": "request-001",
  "userId": "20001",
  "operation": "redirect",
  "duration": 35,
  "result": "SUCCESS",
  "errorCode": null
}
```

注意：

+ 公开跳转请求可能没有用户登录身份。
+ 这类请求的 userId 可以为空。
+ 日志不能记录完整 JWT、密码和 API Key。
+ 访问日志中的 IP 和 Referer 应按隐私策略处理。

## **14.3 核心监控指标**
### **Redirect Service**
+ redirect_request_total。
+ redirect_request_duration。
+ redirect_error_total。
+ redis_hit_total。
+ redis_miss_total。
+ link_service_call_duration。
+ event_publish_failure_total。

### **Link Service**
+ link_create_total。
+ link_create_failure_total。
+ link_update_total。
+ link_delete_total。
+ shortcode_conflict_total。
+ outbox_pending_total。

### **Analytics Service**
+ mq_consume_total。
+ mq_consume_failure_total。
+ mq_queue_backlog。
+ duplicate_event_total。
+ analytics_processing_lag。

### **AI Service**
+ ai_request_total。
+ ai_request_duration。
+ ai_first_token_duration。
+ ai_token_usage_total。
+ ai_model_error_total。
+ ai_tool_call_total。
+ ai_tool_failure_total。
+ ai_estimated_cost。

### **系统指标**
+ CPU。
+ 内存。
+ JVM 堆。
+ GC 次数。
+ GC 耗时。
+ HTTP 连接数。
+ 数据库连接池。
+ Redis 连接池。
+ RabbitMQ 消费状态。

## **14.4 链路追踪**
短链接管理链路：

```plain
Gateway
  │
  ▼
Link Service
  │
  ├── MySQL
  │
  └── Redis
```

短链接跳转链路：

```plain
Nginx
  │
  ▼
Redirect Service
  │
  ├── Redis
  │
  ├── Link Service（缓存未命中）
  │
  └── RabbitMQ
```

AI 分析链路：

```plain
Gateway
  │
  ▼
AI Service
  │
  ▼
LLM Provider
  │
  ▼
Tool Calling
  │
  ├── Link Service
  │
  └── Analytics Service
```

异步消息需要通过消息头传播 Trace Context。

消息生产和消费可能跨越不同时间，因此要正确区分异步 Span 关系，不能简单地把消费者处理时间算成生产者 HTTP 请求时间。

# **第十五章：部署架构设计**
## **15.1 部署目标**
严格遵循 SRS：

+ Docker。
+ Docker Compose。
+ 单机部署。
+ 服务独立容器。
+ 配置环境变量。
+ 数据持久化。
+ 提供健康检查。

## **15.2 部署拓扑**
**Docker Host**

单机 Linux 服务器

**Nginx Container**

80 / 443

**Gateway**

**User Service**

**Link Service**

**Redirect Service**

**Analytics Service**

**AI Service**

MySQL

Redis

RabbitMQ

Nacos

Prometheus

Grafana

## **15.3 Docker Compose 服务清单**
| 容器 | 是否必须 | 说明 |
| --- | --- | --- |
| nginx | 是 | 入口代理 |
| gateway | 是 | 网关 |
| user-service | 是 | 用户服务 |
| link-service | 是 | 短链接服务 |
| redirect-service | 是 | 跳转服务 |
| analytics-service | 是 | 统计服务 |
| ai-service | 是 | AI 服务 |
| mysql | 是 | 数据库 |
| redis | 是 | 缓存 |
| rabbitmq | 是 | 消息队列 |
| nacos | 是 | 注册与配置 |
| prometheus | 建议 | 监控 |
| grafana | 建议 | 可视化 |


## **15.4 网络隔离**
建议定义：

```plain
frontend-network
backend-network
data-network
monitor-network
```

网络规则：

+ Nginx 对外暴露。
+ Gateway 仅向内部业务网络暴露。
+ 业务服务不直接暴露公网端口。
+ MySQL、Redis、RabbitMQ 不暴露公网。
+ Nacos 控制台应限制访问。
+ 监控界面应限制访问。

在 Docker Compose 中通过内部网络、端口映射和防火墙实现基础隔离。

## **15.5 服务启动依赖**
建议启动顺序：

```plain
MySQL / Redis / RabbitMQ / Nacos
                  │
                  ▼
              User Service
              Link Service
              Redirect Service
              Analytics Service
              AI Service
                  │
                  ▼
                Gateway
                  │
                  ▼
                 Nginx
```

实际应通过健康检查和服务重试机制实现就绪判断，而不能仅依赖 Compose 的启动顺序。

## **15.6 数据持久化**
必须为以下组件配置持久化卷：

| 组件 | 持久化内容 |
| --- | --- |
| MySQL | 数据文件 |
| RabbitMQ | 消息与队列状态 |
| Nacos | 持久化配置与注册相关数据（按部署模式） |
| Prometheus | 指标数据 |
| Grafana | 仪表盘和配置 |


Redis 是否开启 AOF，应根据缓存与 Refresh Token 等状态数据的实际可靠性要求配置。

# **第十六章：前端架构设计**
## **16.1 前端总体架构**
采用 Vue 3 + TypeScript。

```plain
frontend
│
├── src
│   │
│   ├── api
│   │   ├── auth
│   │   ├── user
│   │   ├── link
│   │   ├── analytics
│   │   └── ai
│   │
│   ├── components
│   │   ├── common
│   │   ├── charts
│   │   └── ai
│   │
│   ├── views
│   │   ├── login
│   │   ├── dashboard
│   │   ├── links
│   │   ├── analytics
│   │   ├── ai
│   │   ├── profile
│   │   └── admin
│   │
│   ├── router
│   ├── stores
│   ├── hooks
│   ├── utils
│   ├── types
│   └── assets
│
└── package.json
```

## **16.2 前端请求架构**
```plain
Vue Component
      │
      ▼
   Pinia
      │
      ▼
 API Module
      │
      ▼
 Axios Interceptor
      │
      ▼
 API Gateway
      │
      ▼
 Business Service
```

统一处理：

+ Authorization。
+ Token 过期。
+ Refresh Token。
+ 统一错误提示。
+ 请求取消。
+ 请求超时。
+ 重复请求控制。

Token 存储策略需要注意 XSS 风险，优先考虑安全的 HttpOnly Cookie 方案；如果采用浏览器端 Token 存储，必须明确其风险并配套严格的 XSS 防护。

## **16.3 AI SSE 前端架构**
```plain
AI Chat Component
       │
       ▼
SSE Client
       │
       ▼
AI Service
       │
       ▼
事件解析
       │
       ├── message
       ├── tool_status
       ├── tool_result
       ├── error
       └── done
```

前端应当将工具调用状态和模型生成内容区分展示。

不能把工具调用 JSON 原样作为普通自然语言输出。

## **16.4 权限控制**
前端权限只负责界面展示和路由控制。

真正的权限必须由后端执行。

例如：

```plain
普通用户：
  ├── 首页
  ├── 我的短链接
  ├── 数据分析
  ├── AI 助手
  └── 个人中心

管理员：
  ├── 用户管理
  ├── 全局短链接
  ├── 风险管理
  └── 审计日志
```

# **第十七章：架构决策记录（ADR）**
ADR（Architecture Decision Record）用于记录架构决策及其原因。

本项目需要重点保留以下决策。

## **17.1 ADR-001：采用微服务架构**
**决策：** 强制采用六个独立部署单元，其中一个 Gateway、五个业务微服务。

原因：

+ 满足 SRS 强制微服务要求。
+ 使核心跳转和 AI 能力隔离。
+ 明确数据所有权。
+ 支持独立部署。

代价：

+ 服务调用复杂度增加。
+ 部署成本增加。
+ 日志和链路追踪复杂度增加。

## **17.2 ADR-002：Redirect 独立部署**
**决策：** 短链接跳转独立为 Redirect Service。

原因：

+ 跳转是高频路径。
+ 跳转要求低延迟。
+ 避免统计和 AI 干扰。

代价：

+ 增加服务间调用。
+ 增加缓存一致性设计工作。

## **17.3 ADR-003：随机 Base62 短码**
**决策：** SecureRandom + 7 位 Base62 + MySQL 唯一索引。

原因：

+ 避免直接暴露自增 ID。
+ 短码长度较短。
+ 容量满足小型应用初始目标。

代价：

+ 需要处理冲突。
+ 需要有限重试。
+ 短码不是访问权限控制机制。

## **17.4 ADR-004：302 重定向**
**决策：** 默认采用 HTTP 302。

原因：

+ 支持动态修改目标 URL。
+ 避免长期缓存永久跳转结果。

代价：

- 相比长期缓存的 301，客户端可能重复访问服务端。

## **17.5 ADR-005：RabbitMQ 异步统计**
**决策：** Redirect Service 异步发送访问事件。

原因：

+ 降低跳转链路延迟。
+ 降低统计服务故障影响。
+ 实现服务解耦。

代价：

+ 统计存在短暂延迟。
+ 必须处理重复消息和失败消息。

## **17.6 ADR-006：每个服务独立数据库**
**决策：** 一个服务一个逻辑数据库。

原因：

+ 数据所有权明确。
+ 防止跨服务直接访问数据。
+ 降低数据库结构耦合。

代价：

+ 跨服务查询必须通过 API。
+ 不能直接使用跨库 JOIN。

## **17.7 ADR-007：AI 不直接访问业务数据库**
**决策：** AI 通过 Tool Calling 调用业务服务。

原因：

+ 权限可控。
+ 业务规则统一。
+ 防止 AI 直接操作数据库。
+ 统计数据可追溯。

代价：

+ 需要定义工具接口。
+ 增加一次或多次服务调用。

## **17.8 ADR-008：不使用 Seata**
**决策：** 本地事务 + Outbox + 异步事件。

原因：

+ 当前没有必须跨服务同步提交的复杂事务。
+ 降低基础设施复杂度。

代价：

+ 需要实现补偿机制。
+ 需要处理最终一致性。

## **17.9 ADR-009：Docker Compose**
**决策：** 单机 Docker Compose。

原因：

+ 符合小型项目定位。
+ 方便演示和部署。
+ 学习和维护成本较低。

代价：

+ 单机存在故障域。
+ 不提供真正的跨节点高可用。

## **17.10 ADR-010：MySQL 承担初期统计存储**
**决策：** 访问明细和聚合统计均使用 MySQL。

原因：

+ 当前数据规模较小。
+ 避免增加专用 OLAP 基础设施。
+ 降低运维成本。

代价：

+ 数据增长后统计查询可能成为瓶颈。
+ 需要合理的索引、聚合和数据保留策略。

# **第十八章：系统容量规划与资源估算**
## **18.1 初始容量目标**
严格以 SRS 的性能指标为依据：

| 指标 | 初始目标 |
| --- | --- |
| 短链接访问 | 200 QPS |
| 普通业务请求 | 50 QPS |
| 跳转 P95 | 100ms |
| 跳转 P99 | 200ms |
| 统计更新延迟 P95 | 10s |
| AI 首 Token P95 | 5s |


这些是系统设计和测试目标，不是单机部署的性能保证。

## **18.2 Docker 单机资源规划**
建议将开发和演示环境分为两个等级。

| 组件 | 开发环境 | 推荐演示环境 |
| --- | --- | --- |
| CPU | 4 核 | 8 核 |
| 内存 | 8GB | 16GB |
| 磁盘 | 50GB | 100GB SSD |
| MySQL | 1GB | 2GB |
| Redis | 256MB | 512MB |
| RabbitMQ | 512MB | 1GB |
| Nacos | 512MB | 1GB |
| 六个应用容器 | 按需限制 | 合计预留 5～7GB |
| Prometheus/Grafana | 可选 | 预留 1GB |


说明：

以上是初始资源预算，不是经过压测的最低运行规格。

如果使用外部 AI 模型 API，模型推理资源不需要部署在本机，但仍然需要为 AI 请求并发、网络等待和上下文处理预留资源。

如果使用本地模型，则需要重新评估 GPU、显存和模型推理资源，本次 SAD 不包含本地模型部署。

# **第十九章：系统风险与架构治理**
## **19.1 主要架构风险**
| 编号 | 风险 | 影响 | 应对策略 |
| --- | --- | --- | --- |
| R-001 | Redis 故障 | 跳转性能下降 | 有界回源、熔断 |
| R-002 | Link Service 故障 | 缓存未命中无法跳转 | 服务监控、健康检查 |
| R-003 | RabbitMQ 故障 | 统计事件无法正常投递 | 有界发布、失败监控 |
| R-004 | 统计消费积压 | 统计延迟 | 消费者监控、批量处理 |
| R-005 | 重复消息 | 统计重复累计 | 唯一事件 ID、幂等 |
| R-006 | 缓存失效失败 | 封禁后仍可能访问旧缓存 | Outbox、重试、TTL |
| R-007 | AI 模型超时 | AI 功能不可用 | 超时、熔断、降级 |
| R-008 | AI 越权 | 数据泄露 | 服务端权限校验 |
| R-009 | Prompt Injection | 工具调用异常 | 工具白名单、参数校验 |
| R-010 | 短码冲突 | 创建失败 | 唯一索引、有限重试 |
| R-011 | 短码枚举 | 恶意访问 | 随机短码、限流 |
| R-012 | 数据库过载 | 整体服务性能下降 | 索引、连接池、限流 |
| R-013 | 单机故障 | 全系统不可用 | 数据备份、恢复预案 |
| R-014 | AI 费用失控 | 成本增加 | 用户配额、Token 限制 |
| R-015 | 统计隐私风险 | 合规问题 | 数据脱敏、保留周期 |


## **19.2 重点风险：短链接状态与缓存不一致**
这是本项目最值得重点设计的业务一致性问题。

假设：

```plain
用户访问短链接
      │
      ▼
Redis 命中 ACTIVE
      │
      ▼
管理员封禁短链接
      │
      ▼
MySQL 更新 BLOCKED
      │
      ▼
Redis 删除失败
      │
      ▼
用户再次访问
      │
      ▼
仍然读取旧缓存 ACTIVE
```

解决方案：

1. 数据库更新和 Outbox 事件写入同一事务。
2. Outbox 持续发布缓存失效消息。
3. Redirect Service 消费事件并删除缓存。
4. 失败消息进入重试机制。
5. 对缓存状态设置合理 TTL。
6. 管理员封禁操作监控缓存失效延迟。

需要明确一个客观限制：

**普通 Cache Aside + 异步缓存失效无法保证封禁操作在所有并发情况下绝对即时生效。**

如果未来提出封禁必须零延迟生效的更高安全要求，需要进一步设计强一致状态检查或专门的风险拦截机制，并重新评估性能。

## **19.3 重点风险：统计事件丢失**
访问统计与跳转解耦后，可能出现：

+ 跳转成功但消息发送失败。
+ 消息发送成功但消费者异常。
+ 消费成功但 ACK 失败。
+ 消息重复投递。
+ 消费积压。

因此必须区分：

| 能力 | 本项目实现 |
| --- | --- |
| 消息持久化 | 是 |
| Publisher Confirm | 是 |
| 消费手动 ACK | 是 |
| 消费幂等 | 是 |
| 失败重试 | 是 |
| 死信队列 | 是 |
| 跳转链路完全零丢失 | 不承诺 |


# **第二十章：系统接口与数据流转总览**
## **20.1 服务接口依赖关系**
| 调用方 | 被调用方 | 接口 | 用途 |
| --- | --- | --- | --- |
| Gateway | User | HTTP | 用户认证和用户 API |
| Gateway | Link | HTTP | 短链接管理、标签、风险管理 |
| Gateway | Redirect | 不经过 Gateway | 独立跳转入口 |
| Gateway | Analytics | HTTP | 统计查询 |
| Gateway | AI | HTTP/SSE | AI 对话 |
| Redirect | Link | Feign `GET /internal/v1/links/resolve/{shortCode}` | 短链接回源 |
| AI | Link | Feign `POST /internal/v1/links`、`GET /internal/v1/links/{linkId}/summary` | 短链接工具调用与确认创建 |
| AI | Analytics | Feign `POST /internal/v1/analytics/query` 等 | 统计工具调用 |
| Link | User | Feign `GET /internal/v1/users/{userId}/status` | 用户状态校验（见 9.7） |
| AI | User | Feign `GET /internal/v1/users/{userId}/status` | 用户状态校验（见 9.7） |
| Link | Redirect | RabbitMQ `LinkChanged` | 缓存失效通知 |
| Redirect | Analytics | RabbitMQ `LinkVisited` | 访问事件 |
| Link | AI | HTTP（同步调用，反向） | 创建流程中的风险辅助分析（`RiskAssessment`），**仅返回建议** |


User Service 不需要被其他服务逐请求调用。

正常情况下，用户身份在 Gateway 认证后通过可信上下文传递，资源归属在具体业务服务内部校验。

对于用户状态即时撤销等要求，应增加相应的状态校验策略，而不是默认每次请求都跨服务查询用户数据库。

## **20.2 核心数据流转总图**
```plain
用户
                          │
             ┌────────────┴────────────┐
             │                         │
             ▼                         ▼
         管理业务                   短链接访问
             │                         │
             ▼                         ▼
          Nginx                     Nginx
             │                         │
             ▼                         ▼
          Gateway                Redirect Service
             │                         │
      ┌──────┼───────┐                 ▼
      │      │       │               Redis
      ▼      ▼       ▼                 │
     User   Link   Analytics           │
      │      │       ▲                 │
      │      │       │                 │
      │      │       │                 │
      │      ├── MySQL                 │
      │      │                         │
      │      └── Outbox                │
      │             │                  │
      │             ▼                  │
      │          RabbitMQ ◄────────────┘
      │             │
      │             ▼
      │         Analytics
      │             │
      │             ▼
      │           MySQL
      │
      ▼
     MySQL

          Gateway
             │
             ▼
          AI Service
             │
             ▼
             LLM
             │
       ┌─────┴─────┐
       ▼           ▼
   Link Tools  Analytics Tools
       │           │
       ▼           ▼
   Link Service Analytics Service
```

# **第二十一章：架构与需求追踪矩阵**
这是 SAD 与 SRS 之间最重要的衔接部分。

确保每项需求都有对应的架构实现位置。

## **21.1 功能需求追踪**
| SRS 需求 | 架构实现 | 所属服务 |
| --- | --- | --- |
| 用户注册 | 用户应用服务 + MySQL | User |
| 用户登录 | Spring Security + JWT | User |
| Token 刷新 | Refresh Token + Redis | User |
| RBAC | 用户、角色、权限模型 | User |
| 短链接创建 | Link Application | Link |
| 随机短码 | SecureRandom + Base62 | Link |
| 自定义短码 | 唯一索引 + 冲突校验 | Link |
| 短链接修改 | 本地事务 + 缓存失效 | Link |
| 短链接删除 | 软删除 + 缓存失效 | Link |
| 短链接跳转 | Redis + HTTP 302 | Redirect |
| 过期管理 | expireAt 校验 | Link / Redirect |
| PV | 访问事件 + 聚合表 | Analytics |
| UV | 每日去重表 | Analytics |
| 来源统计 | Referer 解析 + 聚合 | Analytics |
| 设备统计 | User-Agent 解析 + 聚合 | Analytics |
| AI 对话 | Spring AI ChatClient | AI |
| AI 智能创建 | 结构化输出 + 用户确认 | AI / Link |
| AI 统计查询 | Tool Calling | AI / Analytics |
| AI 运营报告 | 统计查询 + LLM 总结 | AI / Analytics |
| AI 风险辅助 | 规则 + LLM 辅助识别 | AI（只输出建议，不落权威数据） |
| 管理员封禁 | 状态更新 + Outbox | Link |
| 风险记录与复核 | `sl_risk_record` + 审计 | **Link** |
| 日志与审计 | 分服务本地审计表 | User / Link / AI |
| Docker 部署 | Compose | Infrastructure |


## **21.2 非功能需求追踪**
| SRS 非功能需求 | 架构实现 |
| --- | --- |
| 跳转低延迟 | Redirect 独立 + Redis |
| 统计异步化 | RabbitMQ |
| AI 故障隔离 | AI 独立微服务 |
| 数据安全 | 服务独立数据库 |
| 用户数据隔离 | RBAC + 资源归属校验 |
| 服务容错 | 超时、熔断、降级 |
| 缓存一致性 | Cache Aside + Outbox |
| 消息幂等 | eventId 唯一索引 |
| 可观测性 | Logs + Metrics + Traces |
| AI 成本控制 | Token 记录 + 用户配额 |
| 部署可复现 | Docker Compose |
| 数据恢复 | 数据库备份与恢复 |


# **第二十二章：开发工程结构与配置规范**
## **22.1 完整项目目录**
在 SRS 基础上，补充 SAD 所需工程模块：

```plain
ai-shortlink-platform/
│
├── pom.xml
│
├── backend/
│   │
│   ├── gateway/
│   │   └── src/
│   │
│   ├── user-service/
│   │   └── src/
│   │
│   ├── link-service/
│   │   └── src/
│   │
│   ├── redirect-service/
│   │   └── src/
│   │
│   ├── analytics-service/
│   │   └── src/
│   │
│   ├── ai-service/
│   │   └── src/
│   │
│   └── common/
│       │
│       ├── common-core/
│       ├── common-web/
│       ├── common-security/
│       ├── common-redis/
│       ├── common-mq/
│       ├── common-feign/
│       └── common-observability/
│
├── frontend/                    # Vue3 + TS + Vite（D-02：已纳入 V1.0）
│   ├── public/assets/moments/   # taste-skill kit moment（原样静态文件）
│   ├── src/
│   │   ├── api/                 # axios 统一解包 + 按域接口
│   │   ├── stores/              # Pinia（auth）
│   │   ├── router/              # `/` 产品首页 + `/app/*` 控制台 + 守卫
│   │   ├── layouts/             # 侧边导航 + 顶栏
│   │   ├── composables/         # useResource（加载/降级/重试）
│   │   ├── components/          # TrendChart / BrandPanel / DegradedBanner / ServiceBanner / StatValue / SparkLine
│   │   ├── views/               # 8 个：首页、登录、注册、总览、短链、AI、报告、管理后台
│   │   ├── styles/              # main.css + landing.css + element-plus.ts
│   │   └── types.ts / utils/date.ts
│   ├── index.html
│   ├── package.json / package-lock.json
│   └── vite.config.ts           # 开发代理 /api → 网关 8080；生产由 Nginx 同域反代
│
├── deploy/
│   ├── Dockerfile               # 多阶段构建，--build-arg SERVICE 选择部署单元
│   ├── Dockerfile.runtime       # 复用 build 产物的轻量运行时镜像
│   ├── Dockerfile.frontend      # Node 构建 + Nginx 托管 SPA
│   ├── docker-compose.yml       # 13 服务：nginx + 6 业务 + 4 中间件 + prometheus + grafana
│   ├── nginx/nginx.conf
│   ├── mysql/                   # 4 份建库 SQL + 00-create-databases.sql + 05-create-app-users.sh
│   ├── redis/ · rabbitmq/ · nacos/
│   ├── prometheus/prometheus.yml
│   └── grafana/
│       ├── dashboards/aislp-overview.json
│       └── provisioning/datasources/prometheus.yml · provisioning/dashboards/dashboards.yml
│
├── docs/
│   │
│   ├── requirements/
│   │   └── SRS.md
│   │
│   ├── architecture/
│   │   └── SAD.md
│   │
│   ├── domain/
│   │   └── DDD.md
│   │
│   ├── database/
│   │   └── DB-Design.md
│   │
│   ├── api/
│   │   ├── API-Design.md
│   │   ├── openapi/             # 6 份 OpenAPI 3.1 契约（含 gateway.yaml）
│   │   └── events/              # 2 份事件 JSON Schema
│   │
│   ├── technical-design/
│   │   └── TD.md
│   │
│   ├── deployment/
│   │   ├── setup-guide.md       # 环境搭建与数据初始化手册
│   │   └── config-dictionary.md # 配置项字典（唯一索引）
│   │
│   ├── testing/
│   │   └── testing.md           # 测试策略、用例映射、联调与 Beta 准备
│   │
│   └── DELIVERY-CHECKLIST.md
│
├── .github/workflows/
│   ├── ci.yml                   # build / frontend / contract / smoke / image
│   └── e2e.yml                  # 手动触发的全栈 compose 冒烟
│
├── scripts/
│   ├── check_contracts.py       # OpenAPI / 事件 / 配置 / 迁移自检
│   ├── check_workspace.py       # POM / SQL 同源 / 覆盖度 / 账号 / 编排自检
│   ├── check_secrets.py         # 密钥 / 明文口令 / PII 扫描
│   ├── check_frontend_contract.py # 前端调用 ↔ OpenAPI 比对
│   ├── smoke-test.sh            # 联调冒烟（8 步）
│   ├── beta-seed.sh             # Beta 造数（管理员 + 演示短链）
│   ├── start.sh
│   ├── stop.sh
│   ├── health-check.sh
│   └── backup.sh
│
└── README.md
```

## **22.2 配置管理**
所有环境配置统一通过 Nacos + 环境变量管理。

例如：

```plain
spring:
  application:
    name: link-service

  datasource:
    url: ${DB_URL}
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}

  data:
    redis:
      host: ${REDIS_HOST}
      port: ${REDIS_PORT}
      password: ${REDIS_PASSWORD}

  config:
    # 可选导入：Nacos 不可用时仍能以本地默认值启动
    import: optional:nacos:${spring.application.name}.yaml

  cloud:
    nacos:
      discovery:
        server-addr: ${NACOS_ADDR}
      config:
        server-addr: ${NACOS_ADDR}
        file-extension: yaml
```

AI：

```plain
spring:
  ai:
    # 按所选供应商及 Spring AI 兼容版本配置
    provider:
      api-key: ${AI_API_KEY}
```

上述配置表达的是配置管理原则，实际 AI Provider 属性名称应以选定 Spring AI 模型 Starter 的官方配置规范为准。

配置分类：

| 配置类型 | 管理方式 |
| --- | --- |
| 服务地址 | Nacos / 环境变量 |
| 数据库密码 | 环境变量或密钥管理 |
| Redis 密码 | 环境变量或密钥管理 |
| AI API Key | 环境变量或密钥管理 |
| JWT 签名密钥 | 密钥管理 |
| 业务开关 | Nacos |
| 限流参数 | Nacos |
| 超时参数 | Nacos |


生产环境禁止把真实密钥写进 Git 或镜像。

# **第二十三章：架构验收标准**
## **23.1 微服务架构验收**
| 编号 | 验收内容 | 通过标准 |
| --- | --- | --- |
| SAD-001 | Gateway 独立部署 | 独立容器启动 |
| SAD-002 | User 独立部署 | 独立容器启动 |
| SAD-003 | Link 独立部署 | 独立容器启动 |
| SAD-004 | Redirect 独立部署 | 独立容器启动 |
| SAD-005 | Analytics 独立部署 | 独立容器启动 |
| SAD-006 | AI 独立部署 | 独立容器启动 |
| SAD-007 | 服务注册发现 | Nacos 注册正常 |
| SAD-008 | 服务通信 | OpenFeign 正常 |
| SAD-009 | 数据自治 | 无跨服务直接数据库访问 |
| SAD-010 | 服务隔离 | AI 故障不影响跳转 |


## **23.2 核心链路验收**
| 编号 | 验收内容 | 通过标准 |
| --- | --- | --- |
| SAD-011 | 短码生成 | 唯一性有效 |
| SAD-012 | 缓存命中 | 正常跳转 |
| SAD-013 | 缓存未命中 | Link 回源正常 |
| SAD-014 | 缓存失效 | 状态更新后能够清除旧缓存 |
| SAD-015 | 302 跳转 | Location 正确 |
| SAD-016 | 访问事件 | 能正常发布 |
| SAD-017 | 消息消费 | 能正常处理 |
| SAD-018 | 消费幂等 | 重复事件不重复统计 |
| SAD-019 | PV | 统计口径正确 |
| SAD-020 | UV | 去重逻辑正确 |


## **23.3 AI 架构验收**
| 编号 | 验收内容 | 通过标准 |
| --- | --- | --- |
| SAD-021 | 模型接入 | 正常对话 |
| SAD-022 | SSE | 正常流式输出 |
| SAD-023 | 结构化输出 | 参数通过 Schema 校验 |
| SAD-024 | Tool Calling | 能调用业务工具 |
| SAD-025 | 权限校验 | 不能查询其他用户数据 |
| SAD-026 | 用户确认 | 未确认不执行创建 |
| SAD-027 | 统计事实 | 以真实数据库结果为准 |
| SAD-028 | 模型故障 | 能够超时降级 |
| SAD-029 | Token 统计 | 数据正确记录 |
| SAD-030 | Prompt Injection | 不能绕过后端权限 |


## **23.4 部署和工程验收**
| 编号 | 验收内容 | 通过标准 |
| --- | --- | --- |
| SAD-031 | Compose 部署 | 干净环境可以启动 |
| SAD-032 | 数据库初始化 | 自动建表 |
| SAD-033 | 环境变量 | 无硬编码密钥 |
| SAD-034 | 健康检查 | 各服务健康状态可见 |
| SAD-035 | 日志 | 可以追踪请求 |
| SAD-036 | 监控 | 核心指标可采集 |
| SAD-037 | 备份 | 数据库可以备份 |
| SAD-038 | 恢复 | 能从备份恢复 |
| SAD-039 | 性能 | 满足 SRS 初始性能目标 |
| SAD-040 | 安全 | 核心安全测试通过 |


# **第二十四章：最终架构定稿**
## **24.1 最终架构总览**
## **AI ShortLink Platform**
最终微服务架构 · V1.0

**Vue 3 + TypeScript + Element Plus**

用户管理后台 / AI 助手 / 数据看板

**Nginx + API Gateway**

HTTPS / API 路由 / JWT / 限流 / TraceId

**User Service**

认证 / 用户 / RBAC

shortlink_user

**Link Service**

短码 / 创建 / 管理

shortlink_link

**Analytics Service**

PV / UV / 统计 / 报告数据

shortlink_analytics

**AI Service**

LLM / Tool Calling / SSE

shortlink_ai

**Redirect Service**

独立高频链路

短码解析 / Redis / 状态校验 / HTTP 302 / 访问事件

**基础设施层**

MySQL

Redis

RabbitMQ

Nacos

Prometheus

Grafana

六个独立部署单元：一个 Gateway + 五个业务微服务。

## **24.2 最终技术选型**
| 分类 | 最终选型 |
| --- | --- |
| 架构 | 微服务 + DDD + 分层 + 事件驱动 |
| Java | JDK 21 |
| 后端 | Spring Boot |
| 微服务 | Spring Cloud Alibaba |
| 网关 | Spring Cloud Gateway |
| 服务发现 | Nacos |
| 服务调用 | OpenFeign |
| 熔断 | Spring Cloud CircuitBreaker / Resilience4j |
| 安全 | Spring Security + JWT |
| ORM | MyBatis-Plus |
| 数据库 | MySQL 8.x |
| 缓存 | Redis |
| 消息队列 | RabbitMQ |
| AI | Spring AI |
| AI 交互 | ChatClient + Tool Calling + SSE |
| 前端 | Vue 3 + TypeScript |
| UI | Element Plus |
| 图表 | ECharts |
| 部署 | Docker Compose |
| 监控 | Prometheus + Grafana |
| 链路追踪 | Micrometer Tracing + OpenTelemetry |


## **24.3 最终架构约束**
以下内容作为 V1.0 架构基线：

1. 必须保留五个业务微服务。
2. Gateway 独立部署。
3. Redirect Service 独立部署。
4. 各服务独立拥有业务数据。
5. 禁止跨服务直接访问数据库。
6. 短链接采用随机 Base62 短码。
7. MySQL 唯一索引保证短码唯一。
8. Redis 作为短链接缓存。
9. RabbitMQ 负责异步访问统计和缓存失效通知。
10. Analytics Service 负责 PV、UV 和访问分析。
11. AI Service 使用 Spring AI。
12. AI 通过 Tool Calling 调用业务能力。
13. AI 不直接访问业务数据库。
14. AI 创建建议必须经过用户确认。
15. 缓存失效采用 Cache Aside + Outbox 补偿。
16. 消息采用至少一次投递 + 幂等消费。
17. 不引入 Seata、Kubernetes、Elasticsearch、Kafka、Milvus。
18. 采用 Docker Compose 单机部署。
19. 建立日志、指标、链路追踪体系。
20. 所有性能指标通过实际测试验收。

## **24.4 需要在详细设计前冻结的事项（本轮已全部关闭）**

| 事项 | 冻结结论 | 状态 |
| --- | --- | --- |
| Spring 组件版本 | **Spring Boot 3.5.10 + Spring Cloud 2025.0.0 + Spring Cloud Alibaba 2025.0.0.0 + Spring AI 1.1.0**（`pom.xml` 统一管理） | 已冻结（D-01 版本锁定） |
| UV 口径 | HMAC-SHA256 匿名标识，`(link_id, stat_date, visitor_hash)` 每日去重，跨日重计，来源首次归因 | 已冻结（见 SRS 7.4.3） |
| 访问事件可靠性 | 有界异步投递 + Publisher Confirm + 手动 ACK + DLQ；队列满时丢弃并计数，不阻塞 302 | 已冻结（见 10.3） |
| 封禁生效时效 | Outbox + 缓存失效，最终一致；不承诺零延迟，P95 目标 ≤ 10s | 已冻结（见 19.2） |
| JWT 即时撤销 | 短 Access Token + Refresh Token 轮换 + `auth:user:status` 状态缓存，敏感写操作 fail-closed | 已冻结（见 9.7） |
| AI 模型 | 一个可配置外部模型供应商，通过 Model Adapter 抽象 | 已冻结 |
| 数据保留期限 | 配置化（`app.retention.*`），V1.0 不硬编码具体天数 | 已冻结 |
| 性能资源配置 | 开发 4 核/8GB；演示 8 核/16GB | 已冻结 |

这些属于架构参数的细化，不意味着需要推翻已经确定的服务边界。

## **24.5 本版修订记录（交叉校验修正）**

| 编号 | 修正位置 | 原内容 | 修正后 | 依据 |
| --- | --- | --- | --- | --- |
| SAD-C01 | 文档头 | 版本 V1.0.0 | V1.0.0-FROZEN + 冻结声明 | 六文档统一版本 |
| SAD-C02 | 4.1.4 路由表 | `/api/v1/admin/risks/**` → Analytics；缺 `/roles`、`/permissions`、`/tags` 路由；多余 `/admin/analytics` 悬空路由 | 风险路由 → **Link Service**；补齐三个缺失前缀；删除 `/admin/analytics` 并补 `/admin/audit-logs` | DDD 21.3、DB 6.1、API 4.2/4.4、TD 20.1（关闭 TD-BL-001） |
| SAD-C03 | 4.2.5 RBAC | 角色码 `USER`/`ADMIN` | `ROLE_USER`/`ROLE_ADMIN` | DB 4.3、SRS 7.1.4 |
| SAD-C04 | 4.3.8 数据所有权 | 仅列短链接/标签/审计 | 补 `sl_risk_record`、`group_name`、`sl_outbox_event` 与物理表名 | DB 2.2 |
| SAD-C05 | 4.4.4 缓存 | Value 5 字段 | 8 字段（补 `linkId`/`ownerUserId`/`version`），补负缓存 Key | API 7.2、DB 10.2、TD 7.1 |
| SAD-C06 | 4.5.3 访问事件 | 扁平结构、`LINK_VISIT`、`userId`、`userAgent` | 统一信封、`LinkVisited`、`ownerUserId`、`visitorHash`、去 UA | API 11.1/11.4、TD 8.2、DB 16.1 |
| SAD-C07 | 7.5 AI 创建时序 | 前端直连 `POST /links` | `POST /ai/links/confirm` → AI → `POST /internal/v1/links` | API 9.6、TD 11.3/11.5 |
| SAD-C08 | 8.3–8.6 DDL | 复制一套简化 DDL，与 DB 字段冲突 | 改为表清单 + 关键字段口径，声明 DB Design 为 DDL 唯一权威 | DB 全章、TD 6.5 |
| SAD-C09 | 8.4 | `short_code` 无列级排序规则 | `utf8mb4_0900_bin`，大小写敏感 | TD 6.5（关闭 TD-BL-008） |
| SAD-C10 | 8.5 | 保留 `sl_visit_event_consume` 幂等表 | 删除，改用 `sl_visit_event.uk_event_id` | DB 8.2.4、TD 8.5 |
| SAD-C11 | 8.6 | `ai_message` 缺 `message_id`/`sequence_no`/`suggestion_id`；缺 `ai_report` | 补齐并声明 5 张表清单 | DB 9.2–9.6、TD 11.4 |
| SAD-C12 | 9.2 | 缺用户状态缓存 Key | 补 `auth:user:status:{userId}` 并新增 9.7 | 冻结 TD-BL-003 |
| SAD-C13 | 10.2 | 缺事件类型与拓扑映射 | 补 `LinkVisited`/`LinkChanged` 映射表 | SRS 9.3、API 11.3/11.4 |
| SAD-C14 | 20.1 | 缺用户状态校验与风险辅助调用关系 | 补齐 Link/AI → User 状态校验、Link → AI 风险辅助 | 9.7、TD 14.1 |
| SAD-C15 | 21.1 追踪矩阵 | 风险复核归 Link/Analytics | 明确归 Link | 与 C02 一致 |
| SAD-C16 | 24.4 | 8 项"待确认" | 全部给出冻结结论 | 本轮校验成果 |
| SAD-C17 | 4.3.6 状态说明 | "建议采用软删除""可以根据时间动态判断"等未定措辞 | 改为冻结规则：软删除、动态判定、解封目标状态、到期不可启用恢复 | SRS 7.2.6、DDD 6.5.2、DB 5.2.3 |
| SAD-C18 | 7.5 创建确认时序 | 回写建议状态 `SUBMITTED`（已废弃状态） | 改为 `COMPLETED`/`FAILED` | DDD 9.5、API 9.6 |
| SAD-C19 | 4.3.4 短码冲突 | "最多重试有限次数，例如 5 次" | 冻结为 5 次，并写明超限返回 500 + 告警指标 | SRS 7.2.1、TD 6.3 |
| SAD-C20 | 4.1.4 路由表 | 含 `/api/v1/admin/analytics/**` 悬空路由；缺 `/admin/audit-logs` | 删除悬空路由，补审计聚合路由（Gateway 扇出） | API 4.2 / 4.4、SRS 22 章 |
| SAD-C21 | 文档信息表 | 只列上游文档 | 补"下游文档（均已冻结）"一行 | 六文档实际状态 |
| SAD-C22 | 24.6 | 标题为"我的最终建议：下一阶段先做…"，与已冻结状态矛盾 | 改写为"四条核心链路的下游落地情况"+ 交付衔接结论 | 六文档实际状态 |
| SAD-C23 | 3.1 技术选型 / 24.4 冻结事项 | 组件版本写 `Boot 3.2.x + Cloud 2023.0.x + Alibaba 2023.0.x` | 锁定 Boot 3.5.10 / Cloud 2025.0.0 / Alibaba 2025.0.0.0 / Spring AI 1.1.0（D-01：Spring AI GA 基线为 Boot 3.4+，3.2.x 无可用版本） | 工程 P0 交付、父 POM |

# **第二十五章：从 SAD 到详细设计的实施路线**
现在已经完成：

1. **SRS：需求规格说明书**

已输出

明确系统做什么、业务规则和验收标准。

2. **SAD：系统架构设计**

已输出

明确服务边界、技术选型、数据所有权和核心链路。

3. **DDD：领域建模与服务详细设计**

定义聚合、实体、值对象、领域服务、业务状态机和事务边界。

4. **数据库详细设计**

完整 ER 图、字段定义、索引、数据字典、初始化 SQL。

5. **API 详细设计**

每个接口的请求响应、校验规则、错误码、权限、幂等。

6. **核心技术方案详细设计**

短码生成、缓存一致性、RabbitMQ 可靠性、AI Tool Calling、统计口径。

7. **工程骨架与编码实现**

Maven 多模块、服务启动、Nacos、Docker Compose。

8. **测试与部署**

自动化测试、性能压测、安全测试、部署交付。

## **24.6 四条核心链路的下游落地情况**

本节原为"下一阶段先做数据库与核心链路详细设计"的建议。**截至本版，四条链路均已在 DB Design 与 TD 中给出确定性方案**：

| 优先级 | 核心链路 | 落地位置 | 状态 |
| --- | --- | --- | --- |
| P0 | 短链接创建与短码生成 | DB 5.2（含 `utf8mb4_0900_bin`）、TD 6（SecureRandom + Base62 + 冲突重试） | 已冻结 |
| P0 | 短链接跳转与缓存一致性 | SAD 4.4、DB 10（Key 注册表）、TD 7（Cache Aside + Outbox + 删除策略） | 已冻结 |
| P0 | RabbitMQ 访问统计与消费幂等 | SAD 10、DB 8.2/16.1、TD 8/9（`uk_event_id` 幂等） | 已冻结 |
| P1 | AI Tool Calling 与权限隔离 | SAD 8.4、DDD 9.9、TD 11（8 个白名单工具 + 建议确认） | 已冻结 |

全部服务的数据库 ER 图、数据字典与 API 契约也已完成：DB Design 覆盖 23 张表，API Design 覆盖全部外部与内部接口。

**最终架构结论：**

本项目不需要追求大型互联网系统的复杂度。真正值得体现工程能力的是：六个部署单元职责清晰、五个业务服务数据自治、跳转链路足够轻量、统计异步且幂等、AI 真正调用业务能力，并且整个系统能够通过 Docker Compose 一键运行、监控、测试和排障。

这才是符合当前 SRS 的一套完整、合理、可落地的微服务架构。

**交付衔接：** 本 SAD 的架构决策已被 DDD、DB Design、API Design、TD 完整继承，六文档强一致性校验结论见 TD 第 28 章（49 项校验、0 项冲突）。可直接进入编码。

