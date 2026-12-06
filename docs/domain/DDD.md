DDD V1.0.0-FROZEN · 基于 SRS V1.0.0-FROZEN 与 SAD V1.0.0-FROZEN · 领域建模基线

**设计原则：SRS 决定业务做什么，SAD 决定系统如何拆分和部署，DDD 负责把业务需求与架构边界转化为可实现的领域模型、聚合、实体、值对象、领域服务、领域事件和事务边界。**

本文严格以《AI + 短链接系统——企业级软件需求规格说明书（SRS）》和《AI ShortLink Platform 企业级系统架构设计说明书（SAD）》为依据。不会擅自增加微服务、基础设施或 V1.0 业务能力。

> **冻结声明：** 本 DDD 已完成与 SRS、SAD、DB Design、API Design、TD 的交叉校验，状态为**已冻结（FROZEN）**，冻结日期 2026-12-05。第 21 章列出的"待冻结事项"已全部关闭，结论写入各节正文与本文件末尾的修订记录。**RiskRecord 权威归属正式确定为 Link Service。** 全文表名已统一为 DB Design 的物理表名（`sys_*` / `sl_*` / `ai_*`）。

# **第一章：文档概述**
## **1.1 文档基本信息**
| 属性 | 内容 |
| --- | --- |
| 项目名称 | AI ShortLink Platform |
| 项目代号 | AI-SLP |
| 文档名称 | 企业级领域驱动设计说明书 |
| 文档编号 | DDD-AISLP-001 |
| 文档版本 | V1.0.0-FROZEN |
| 文档状态 | 已冻结（FROZEN）· 冻结日期 2026-12-05 |
| 关联需求文档 | SRS-AISLP-001 V1.0.0 |
| 关联架构文档 | SAD-AISLP-001 V1.0.0 |
| 设计方法 | DDD + 分层架构 + 事件驱动 |
| 适用范围 | V1.0 的 P0 + P1 需求 |
| 项目规模 | 小型微服务应用 |


## **1.2 文档目的**
SRS 已经明确系统的业务需求，包括：

+ 用户注册、登录、认证和 RBAC 权限管理。
+ 短链接创建、查询、修改、删除、启用、禁用和过期管理。
+ 随机短码、自定义短码及唯一性约束。
+ 短链接解析、缓存查询和 HTTP 302 重定向。
+ 访问事件采集、PV、UV、趋势、来源和设备统计。
+ AI 智能创建建议、自然语言统计查询、运营报告和 URL 风险辅助识别。
+ AI 多轮会话、Tool Calling、SSE 和 Token 成本统计。
+ 管理员用户管理、链接治理、风险管理和审计。
+ 微服务独立部署、服务治理、消息可靠性和可观测性。

SAD 已经明确系统采用：

**1 个 Gateway + 5 个业务微服务。**

DDD 进一步解决：

1. 每个微服务内部应该有哪些领域模型？
2. 每个业务能力属于哪个限界上下文？
3. 哪些对象应该成为实体，哪些应该成为值对象？
4. 哪些实体应该组成聚合？
5. 聚合根应该如何保护业务不变量？
6. 哪些业务规则必须放在领域层？
7. 哪些流程应该由应用层编排？
8. 哪些场景需要领域事件和集成事件？
9. 每个服务的本地事务边界在哪里？
10. 跨服务调用如何避免形成领域耦合？
11. AI 如何在不绕过领域规则和权限边界的前提下调用业务能力？

## **1.3 DDD 的使用原则**
本项目采用的是**轻量级、实用型 DDD**，而不是为了体现理论复杂度而全面引入复杂领域框架。

采用以下原则：

| 原则 | 在本项目中的落实 |
| --- | --- |
| 领域边界优先 | 先明确五个业务服务的职责，再组织领域模型 |
| 聚合保护一致性 | 聚合根负责维护自身业务不变量 |
| 业务规则归领域 | 状态转换、唯一性约束语义、权限相关业务规则不能散落在 Controller |
| 应用层负责编排 | 跨聚合、跨服务流程由应用层组织 |
| 基础设施依赖倒置 | Domain 不直接依赖 MyBatis、Redis、RabbitMQ、Feign |
| 数据归属唯一 | 一个业务数据只能有一个权威服务 |
| 事件解耦 | 跨服务异步协作使用集成事件 |
| 不滥用聚合 | 不把整个服务的所有数据放进一个大聚合 |
| 不滥用领域事件 | 只有确实需要表达业务事实或跨边界通知时才定义事件 |


**重要：DDD 不会改变 SAD 中已经冻结的微服务数量。**

不新增：

+ ShortCode Service。
+ Risk Service。
+ Report Service。
+ Auth Service。
+ Tag Service。
+ 独立的统计计算微服务。

这些能力分别作为现有业务服务内部的领域模型、应用服务或模块存在。

# **第二章：DDD 核心概念与本项目映射**
## **2.1 领域（Domain）**
领域是系统需要解决的业务问题空间。

本项目的核心领域是：

**短链接的全生命周期管理，以及围绕短链接访问行为形成的数据运营和 AI 智能辅助能力。**

可以分为三个业务层次：

```plain
AI ShortLink Platform
          │
          ├── 基础业务领域
          │      ├── 用户与权限
          │      ├── 短链接管理
          │      └── 短链接跳转
          │
          ├── 数据运营领域
          │      ├── 访问事件
          │      ├── PV / UV
          │      ├── 趋势统计
          │      ├── 来源分析
          │      └── 设备分析
          │
          └── AI 智能领域
                 ├── 智能创建建议
                 ├── 自然语言统计查询
                 ├── 运营报告
                 ├── URL 风险辅助识别
                 ├── AI 会话
                 └── Token 与成本统计
```

## **2.2 子域（Subdomain）**
根据 SRS 的业务目标，将领域划分为以下子域。

| 子域 | 类型 | 核心职责 | 对应服务 |
| --- | --- | --- | --- |
| 用户身份管理 | 支撑子域 | 注册、登录、用户资料、账号状态 | User |
| 权限管理 | 支撑子域 | RBAC、角色、权限 | User |
| 短链接生命周期管理 | 核心子域 | 创建、修改、删除、启用、禁用、过期 | Link |
| 短码管理 | 核心子域 | 随机短码、自定义短码、全局唯一 | Link |
| 短链接解析 | 核心子域 | 短码解析、状态判断、302 跳转 | Redirect |
| 访问数据采集 | 支撑子域 | 访问事件生成和传递 | Redirect |
| 访问统计分析 | 支撑子域 | PV、UV、趋势、来源、设备 | Analytics |
| AI 智能运营 | 差异化子域 | AI 统计分析、报告、智能交互 | AI |
| AI 智能创建 | 差异化子域 | 自然语言理解、结构化建议 | AI + Link |
| URL 风险辅助识别 | 差异化子域 | 规则检查和 AI 辅助判断 | AI + Link |
| 审计管理 | 支撑子域 | 重要操作留痕和审计查询 | 按数据归属分配 |


这里需要区分：

+ **核心子域**：决定短链接平台能否完成核心业务闭环。
+ **支撑子域**：为核心业务提供必要能力。
+ **差异化子域**：让系统区别于普通短链接 CRUD 系统。

AI 是差异化能力，但不能成为短链接创建、跳转和统计基础链路的强制依赖。

## **2.3 限界上下文（Bounded Context）**
限界上下文是 DDD 中最重要的概念之一。

它解决的问题是：

一个业务概念在哪个边界内具有明确、统一的含义，以及由谁负责维护它的业务规则和数据。

本项目的限界上下文与 SAD 的五个业务微服务保持一一对应。

| 限界上下文 | 所属微服务 | 核心领域模型 |
| --- | --- | --- |
| Identity Context | User Service | User、Role、Permission、RefreshToken |
| Link Management Context | Link Service | Link、ShortCode、URL、Tag、RiskRecord |
| Redirect Context | Redirect Service | RedirectEntry、RedirectDecision、VisitEvent |
| Analytics Context | Analytics Service | VisitEvent、DailyStats、SourceStats、DeviceStats |
| AI Context | AI Service | Conversation、Message、AIRequest、AIReport、TokenUsage |


Gateway 不属于业务限界上下文。它是系统接入和技术治理边界。

需要特别注意：

**Redirect Context 不拥有短链接的权威业务数据。**

短链接的权威数据始终由 Link Service 管理。Redirect Service 只维护跳转所需的查询缓存和运行时模型。

同样：

**AI Context 不拥有短链接和统计数据。**

AI 通过受权限控制的业务工具调用 Link Service 和 Analytics Service。

## **2.4 限界上下文关系图**
<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796438839409-c8b5ae6a-b04d-4f72-8472-0785b4000d02.png)

flowchart TB

    G[API Gateway]



    U[Identity Context<br/>User Service]

    L[Link Management Context<br/>Link Service]

    R[Redirect Context<br/>Redirect Service]

    A[Analytics Context<br/>Analytics Service]

    AI[AI Context<br/>AI Service]



    MQ[(RabbitMQ)]

    REDIS[(Redis)]



    G --> U

    G --> L

    G --> A

    G --> AI



    R -->|缓存未命中：内部查询| L

    L -->|Outbox：缓存失效事件| MQ

    MQ -->|缓存失效| R



    R -->|访问事件| MQ

    MQ -->|消费访问事件| A



    AI -->|短链接业务工具| L

    AI -->|统计查询工具| A



    R --> REDIS

    L --> REDIS

# **第三章：领域边界与上下文映射**
## **3.1 五个业务上下文的职责边界**
### **3.1.1 Identity Context：用户身份上下文**
所属：User Service。

负责：

+ 用户注册。
+ 用户登录。
+ 用户身份认证。
+ Access Token 签发。
+ Refresh Token 管理。
+ Token 刷新和注销。
+ 用户资料管理。
+ 用户状态管理。
+ 角色管理。
+ 权限管理。

不负责：

+ 短链接创建。
+ 短链接资源归属判断的最终业务决策。
+ 访问统计。
+ AI 会话。
+ 短链接跳转。

Identity Context 对外提供可信的用户身份信息和认证能力。

### **3.1.2 Link Management Context：短链接管理上下文**
所属：Link Service。

这是整个系统最重要的业务上下文。

负责：

+ 创建短链接。
+ 生成随机短码。
+ 校验自定义短码。
+ 保证短码全局唯一。
+ 修改短链接。
+ 删除短链接。
+ 启用和禁用短链接。
+ 过期管理。
+ 用户资源归属校验。
+ 标签关联。
+ 分组信息维护。
+ URL 格式和协议校验。
+ 创建流程中的风险校验协调。
+ 短链接缓存失效事件发布。
+ 短链接操作审计。

不负责：

+ JWT 的签发和刷新。
+ 高频 HTTP 跳转。
+ PV、UV 聚合统计。
+ LLM 模型调用。
+ AI 会话持久化。

Link Service 是短链接业务的唯一权威数据源。

### **3.1.3 Redirect Context：跳转上下文**
所属：Redirect Service。

负责：

+ 接收短码访问请求。
+ 校验短码格式。
+ 查询 Redis。
+ 缓存未命中时调用 Link Service。
+ 检查短链接状态。
+ 检查过期时间。
+ 返回 HTTP 302。
+ 产生访问事件。
+ 消费缓存失效事件并清理 Redis。

不负责：

+ 短链接创建。
+ 修改短链接。
+ 管理短码唯一性。
+ 用户账号管理。
+ 统计数据聚合。
+ AI 模型调用。

Redirect Service 的核心目标是低延迟、低耦合和故障隔离。

### **3.1.4 Analytics Context：统计分析上下文**
所属：Analytics Service。

负责：

+ 消费访问事件。
+ 访问事件幂等。
+ 访问明细存储。
+ PV 统计。
+ UV 统计。
+ 每日统计。
+ 来源统计。
+ 设备统计。
+ 访问趋势。
+ 热门短链接。
+ 统计总览。
+ 访问明细查询。

不负责：

+ 短链接创建。
+ 短链接状态管理。
+ 短码生成。
+ 访问请求的同步跳转决策。
+ AI 模型调用。

Analytics Service 的统计数据必须来自真实访问事件，不能由 AI 生成或猜测。

### **3.1.5 AI Context：AI 智能上下文**
所属：AI Service。

负责：

+ 模型接入。
+ Prompt 管理。
+ 多轮会话。
+ 消息历史。
+ AI 智能创建建议。
+ AI 自然语言统计查询。
+ AI 运营报告。
+ AI URL 风险辅助识别。
+ Tool Calling。
+ Token 统计。
+ 模型调用日志。
+ 成本估算。
+ SSE 流式输出。

不负责：

+ 短链接数据库写入。
+ 直接访问 Link 数据库。
+ 直接访问 Analytics 数据库。
+ 直接修改链接状态。
+ 自动删除短链接。
+ 自动封禁短链接。
+ 自动访问目标 URL。

AI 是业务能力的编排者和解释者，不是业务规则的最终执行者。

## **3.2 上下文映射关系**
| 上下文 A | 上下文 B | 关系 | 通信方式 | 说明 |
| --- | --- | --- | --- | --- |
| Identity | Gateway | 身份提供 | JWT | Gateway 验证 Token |
| Gateway | Link | 接入调用 | HTTP | 短链接管理 API |
| Gateway | Analytics | 接入调用 | HTTP | 统计查询 API |
| Gateway | AI | 接入调用 | HTTP/SSE | AI 对话和报告 |
| Redirect | Link | 查询依赖 | OpenFeign | 缓存未命中回源 |
| Link | Redirect | 缓存失效通知 | RabbitMQ | Outbox 发布 |
| Redirect | Analytics | 访问事件通知 | RabbitMQ | 异步统计 |
| AI | Link | 业务能力调用 | OpenFeign | 创建建议确认后提交、查询 |
| AI | Analytics | 业务能力调用 | OpenFeign | 查询真实统计数据 |


## **3.3 上下文之间的数据交换原则**
跨上下文不允许直接共享内部领域对象。

例如：

错误做法：

```plain
// 错误：AI Service 直接依赖 Link Service 内部领域模型
import com.example.link.domain.link.Link;
```

正确做法：

```plain
// AI Service 只依赖 Link Service 对外定义的业务契约
public interface LinkToolClient {

    LinkDetailDTO getLinkDetail(Long linkId);

}
```

跨服务传递的数据应该是：

+ DTO。
+ Query Result。
+ Command。
+ Integration Event。

而不是对方服务的 Domain Entity、Repository 或数据库 Entity。

# **第四章：统一领域建模规范**
## **4.1 实体（Entity）**
实体具有唯一身份标识。

即使实体属性发生变化，它仍然是同一个业务对象。

本项目典型实体：

| 实体 | 所属上下文 | 身份标识 |
| --- | --- | --- |
| User | Identity | userId |
| Role | Identity | roleId |
| Permission | Identity | permissionId |
| Link | Link Management | linkId |
| Tag | Link Management | tagId |
| VisitEvent | Analytics | eventId |
| Conversation | AI | conversationId |
| Message | AI | messageId |
| AIReport | AI | reportId |
| RiskRecord | Link Management | riskRecordId |


## **4.2 值对象（Value Object）**
值对象没有独立身份，主要通过属性表达业务含义。

本项目典型值对象：

| 值对象 | 所属上下文 | 作用 |
| --- | --- | --- |
| Email | Identity | 邮箱格式与规范化 |
| PasswordHash | Identity | 密码哈希值 |
| UserStatus | Identity | 用户状态 |
| ShortCode | Link | 短码格式和合法性 |
| OriginalUrl | Link | 原始 URL |
| LinkStatus | Link | 短链接状态 |
| ExpireAt | Link | 过期时间 |
| LinkMetadata | Link | 标题、描述等业务信息 |
| TagName | Link | 标签名称 |
| UserIdentity | 通用身份契约 | 用户身份上下文 |
| RedirectDecision | Redirect | 是否允许跳转及原因 |
| VisitorId | Analytics | 匿名访问标识 |
| VisitTime | Analytics | 访问时间 |
| DateRange | Analytics | 统计时间范围 |
| RiskAssessment | AI/Link | 风险等级和判断依据 |
| TokenUsage | AI | Token 消耗 |
| AIModelInfo | AI | 模型供应商和模型名称 |


## **4.3 聚合（Aggregate）**
聚合是业务一致性边界。

聚合根负责：

+ 对外暴露受控业务操作。
+ 保证聚合内部状态合法。
+ 控制业务状态转换。
+ 保护核心不变量。

聚合不是简单地把多张表组合在一起。

**本项目不应将一个微服务中的全部实体放进一个巨大聚合。**

## **4.4 领域服务（Domain Service）**
当某项业务规则：

+ 不适合归属于单个实体；
+ 涉及多个领域对象；
+ 或需要抽象为独立领域能力；

可以使用领域服务。

例如：

+ ShortCodeGenerator。
+ LinkCreationPolicy。
+ LinkExpirationPolicy。
+ RedirectPolicy。
+ VisitorIdentityPolicy。
+ RiskAssessmentPolicy。

领域服务不应直接承担 HTTP 请求、数据库访问或消息发布。

## **4.5 应用服务（Application Service）**
应用服务负责业务用例编排。

例如：

```plain
CreateLinkApplicationService
          │
          ├── 获取用户身份
          ├── 校验创建权限
          ├── 校验配额
          ├── 校验 URL
          ├── 协调风险检测
          ├── 生成短码
          ├── 创建 Link 聚合
          ├── 保存聚合
          ├── 保存 Outbox 事件
          └── 返回创建结果
```

应用服务负责组织流程，但不应该把所有业务规则写成大量 if/else。

## **4.6 仓储（Repository）**
仓储是领域模型与持久化机制之间的抽象。

例如：

```plain
public interface LinkRepository {

    Optional<Link> findById(Long linkId);

    Optional<Link> findByShortCode(ShortCode shortCode);

    boolean existsByShortCode(ShortCode shortCode);

    void save(Link link);

}
```

具体实现放在 Infrastructure：

```plain
LinkRepository
       ▲
       │ implements
       │
MybatisPlusLinkRepository
       │
       ▼
MySQL
```

Domain 只依赖 Repository 接口，不依赖 MyBatis-Plus。

# **第五章：User Service 领域模型设计**
## **5.1 Identity Context 领域模型总览**
```plain
Identity Context
       │
       ├── User Aggregate
       │      ├── User
       │      ├── Email
       │      ├── PasswordHash
       │      └── UserStatus
       │
       ├── Role Aggregate
       │      └── Role
       │
       ├── Permission Aggregate
       │      └── Permission
       │
       └── Authentication Model
              ├── AccessToken
              ├── RefreshToken
              └── TokenSession
```

## **5.2 User 聚合**
核心聚合根

### **5.2.1 聚合结构**
```plain
User Aggregate
       │
       ▼
      User
       │
       ├── userId
       ├── username
       ├── email
       ├── passwordHash
       ├── status
       ├── createdAt
       └── updatedAt
```

User 是聚合根。

用户身份、账号状态和认证相关属性属于 User 聚合。

### **5.2.2 User 核心属性**
| 属性 | 类型 | 说明 |
| --- | --- | --- |
| userId | Long | 用户唯一 ID |
| username | String | 用户名 |
| email | Email | 邮箱值对象 |
| passwordHash | PasswordHash | 密码哈希 |
| status | UserStatus | 用户状态 |
| createdAt | LocalDateTime | 创建时间 |
| updatedAt | LocalDateTime | 更新时间 |
| deleted | Boolean | 逻辑删除标记 |


### **5.2.3 User 业务方法**
```plain
public class User {

    private Long userId;
    private String username;
    private Email email;
    private PasswordHash passwordHash;
    private UserStatus status;

    public void changeProfile(
            String username,
            Email email) {
        ensureNormal();

        // 更新用户资料
    }

    public void changePassword(
            PasswordHash newPasswordHash) {
        ensureNormal();

        // 更新密码哈希
    }

    public void disable() {
        if (status == UserStatus.DELETED) {
            throw new DomainException(
                "已删除用户不能再次禁用"
            );
        }

        this.status = UserStatus.DISABLED;
    }

    public void enable() {
        if (status == UserStatus.DELETED) {
            throw new DomainException(
                "已删除用户不能启用"
            );
        }

        this.status = UserStatus.NORMAL;
    }

    public void ensureNormal() {
        if (status != UserStatus.NORMAL) {
            throw new DomainException(
                "当前用户状态不允许执行操作"
            );
        }
    }
}
```

以上代码展示领域行为的组织方式，不是完整生产代码。

### **5.2.4 User 核心业务规则**
来自 SRS：

1. 用户名必须唯一。
2. 邮箱必须唯一。
3. 用户名长度为 4～32 个字符。
4. 密码长度为 8～64 个字符。
5. 密码必须满足复杂度要求。
6. 密码不得明文存储。
7. 新用户默认获得普通用户角色。
8. 注册接口需要防刷。
9. 用户可以使用用户名或邮箱登录。
10. 登录失败不能泄露账号是否存在。
11. 用户禁用后禁止登录、创建短链接和使用 AI。
12. 用户资源必须执行服务端身份与归属校验。

其中：

+ 长度、格式等规则可以由值对象和参数校验共同承担。
+ 用户名、邮箱全局唯一必须由数据库唯一索引最终保证。
+ 用户状态转换由 User 聚合控制。
+ 登录频率限制属于应用层和基础设施治理，不属于 User 聚合内部状态。

## **5.3 Role 聚合**
### **5.3.1 聚合结构**
```plain
Role Aggregate
      │
      ▼
     Role
      │
      ├── roleId
      ├── roleCode
      ├── roleName
      └── description
```

初始角色：

+ ROLE_USER
+ ROLE_ADMIN

Role 负责维护角色定义。

### **5.3.2 Role 业务规则**
1. 角色编码唯一。
2. 角色名称必须合法。
3. 角色只能被授权的管理员维护。
4. 普通用户不能自行修改角色。
5. 不允许通过客户端传入的角色字段获得管理员身份。

## **5.4 Permission 聚合**
```plain
Permission Aggregate
        │
        ▼
    Permission
        │
        ├── permissionId
        ├── permissionCode
        └── permissionName
```

初始权限以 SRS 为准：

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

## **5.5 User 与 Role、Permission 的关系**
<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796438945222-6c2aa1e3-56a3-43a0-abe8-b487f041f287.png)

erDiagram

    USER ||--o{ USER_ROLE : has

    ROLE ||--o{ USER_ROLE : assigned

    ROLE ||--o{ ROLE_PERMISSION : contains

    PERMISSION ||--o{ ROLE_PERMISSION : granted



    USER {

        bigint id PK

        varchar username UK

        varchar email UK

        varchar password_hash

        tinyint status

    }



    ROLE {

        bigint id PK

        varchar role_code UK

        varchar role_name

    }



    PERMISSION {

        bigint id PK

        varchar permission_code UK

        varchar permission_name

    }



    USER_ROLE {

        bigint id PK

        bigint user_id FK

        bigint role_id FK

    }



    ROLE_PERMISSION {

        bigint id PK

        bigint role_id FK

        bigint permission_id FK

    }

这里的外键关系表达 User Service 内部逻辑关系，不代表跨服务可以直接使用数据

库外键。

## **5.6 RefreshToken 模型**
RefreshToken 用于支持 Token 刷新、轮换和注销。

```plain
RefreshToken
      │
      ├── tokenId
      ├── userId
      ├── tokenHash
      ├── expiresAt
      ├── revoked
      ├── createdAt
      └── lastUsedAt
```

它属于认证基础模型，不需要为了它再建立一个微服务。

SAD 给出的初始参数：

| 参数 | 初始设计 |
| --- | --- |
| Access Token | 30 分钟 |
| Refresh Token | 7 天 |
| 密码存储 | BCrypt |
| Refresh Token | 随机高熵值 |
| 刷新策略 | Refresh Token 轮换 |


这些是 SAD 的初始设计参数，不是 SRS 的业务硬编码要求。

## **5.7 User Service 应用服务**
| 应用服务 | 用例 | 说明 |
| --- | --- | --- |
| RegisterUserService | 用户注册 | 创建 User、分配默认角色 |
| LoginUserService | 用户登录 | 校验凭证、签发 Token |
| RefreshTokenService | 刷新 Token | 校验并轮换 Refresh Token |
| LogoutUserService | 注销 | 撤销 Refresh Token |
| UpdateUserProfileService | 修改资料 | 更新用户名或邮箱 |
| ChangePasswordService | 修改密码 | 更新密码哈希 |
| DisableUserService | 禁用用户 | 管理员操作 |
| EnableUserService | 启用用户 | 管理员操作 |
| AssignRoleService | 分配角色 | RBAC 管理 |


## **5.8 User 领域事件**
| 事件 | 触发时机 | 用途 |
| --- | --- | --- |
| UserRegistered | 用户注册成功 | 表达用户创建事实 |
| UserProfileChanged | 用户资料修改成功 | 记录资料变更 |
| UserDisabled | 用户被禁用 | 通知相关业务边界 |
| UserEnabled | 用户被启用 | 通知相关业务边界 |
| UserRoleChanged | 用户角色变更 | 权限变更审计 |


**传播机制已冻结（见 21.7、SAD 9.7）：**

| 事件 | 是否有集成事件 | 说明 |
| --- | --- | --- |
| `UserRegistered` | 否 | 领域事件，仅限 User 边界内使用 |
| `UserProfileChanged` | 否 | 领域事件 |
| `UserDisabled` | **否** | **不发布集成事件**；改由 `auth:user:status:{userId}` 状态缓存传播，消费方 fail-closed |
| `UserEnabled` | **否** | 同上，覆盖缓存为 `NORMAL` |
| `UserRoleChanged` | 否 | 领域事件 + 审计；权限变更通过令牌刷新生效 |

**关键约束：** Link / AI 不得仅凭 JWT 签名有效就默认用户状态永久有效，必须先校验 `auth:user:status`（未命中回源 User Service，缓存 60s）。V1.0 **不引入** `sys_outbox_event`，User Service 不新增 Outbox 表。

# **第六章：Link Service 领域模型设计**
## **6.1 Link Management Context 总览**
Link Service 是系统核心业务上下文。

领域模型：

```plain
Link Management Context
           │
           ├── Link Aggregate
           │      ├── Link
           │      ├── ShortCode
           │      ├── OriginalUrl
           │      ├── LinkStatus
           │      ├── ExpireAt
           │      └── LinkMetadata
           │
           ├── Tag Aggregate
           │      ├── Tag
           │      └── TagName
           │
           ├── Link Policy
           │      ├── LinkCreationPolicy
           │      ├── LinkExpirationPolicy
           │      └── LinkStatusPolicy
           │
           └── Infrastructure Coordination
                  ├── Outbox
                  ├── Cache Invalidation
                  └── Audit
```

## **6.2 Link 聚合**
系统核心聚合根

### **6.2.1 聚合结构**
```plain
Link Aggregate
       │
       ▼
      Link
       │
       ├── linkId
       ├── shortCode
       ├── originalUrl
       ├── userId
       ├── title
       ├── description
       ├── status
       ├── expireAt
       ├── version
       ├── createdAt
       ├── updatedAt
       └── deleted
```

Link 是聚合根。

短链接的创建、修改、删除、启用、禁用和过期状态必须通过 Link 聚合控制。

### **6.2.2 为什么 Link 是聚合根？**
因为 Link 是短链接业务的核心对象。

以下不变量必须由 Link 聚合及其领域服务保护：

1. 短链接必须具有合法短码。
2. 短链接必须具有合法目标 URL。
3. 短链接必须具有合法状态。
4. 已删除链接不能正常跳转。
5. 已禁用链接不能正常跳转。
6. 已封禁链接不能正常跳转。
7. 已过期链接不能正常跳转。
8. 到期后不能仅通过普通启用操作恢复。
9. 目标 URL 修改必须遵循业务规则。
10. 删除不能导致历史统计被删除。
11. 短码不能自动重新分配给其他用户。

其中，短码的**全局唯一性**不能仅靠聚合内部判断，因为它涉及整个 Link Service 的所有链接。

最终由：

+ ShortCode 值对象保证格式合法；
+ ShortCodeGenerator 负责生成候选短码；
+ LinkRepository 负责持久化查询；
+ MySQL 唯一索引保证并发情况下的最终唯一性。

## **6.3 ShortCode 值对象**
### **6.3.1 业务含义**
ShortCode 表示短链接的唯一访问标识。

示例：

```plain
a8Kx92B
b7Yp31Q
M9qW2zA
```

SRS 要求：

+ 随机短码。
+ 支持自定义短码。
+ 短码全局唯一。
+ 安全随机数生成器。
+ Base62 字符集。
+ 并发创建安全。
+ 冲突重试。
+ 自定义短码保留字校验。

SAD 最终冻结：

**SecureRandom + 7 位 Base62 + MySQL 唯一索引 + 有限重试。**

因此 DDD 以 SAD 的 7 位随机 Base62 为架构实现基线。

### **6.3.2 ShortCode 设计**
```plain
public record ShortCode(String value) {

    private static final String BASE62 =
        "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";

    public ShortCode {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                "短码不能为空"
            );
        }

        if (value.length() != 7) {
            throw new IllegalArgumentException(
                "短码长度必须为 7 位"
            );
        }

        for (char c : value.toCharArray()) {
            if (BASE62.indexOf(c) < 0) {
                throw new IllegalArgumentException(
                    "短码包含非法字符"
                );
            }
        }
    }
}
```

说明：以上展示 SAD 的自动生成短码约束。SRS 允许自定义短码，但没有完整冻结自定义短码长度规则；因此自定义短码是否也严格限定 7 位，需要在详细设计阶段确认，不能把示例代码直接当作最终自定义短码规则。

### **6.3.3 ShortCodeGenerator 领域服务**
```plain
ShortCodeGenerator
       │
       ├── SecureRandom
       ├── Base62 字符集
       └── 生成候选短码
```

核心职责：

1. 使用 SecureRandom 产生随机字符。
2. 使用 Base62 字符集。
3. 按 SAD 的 7 位规则生成候选短码。
4. 不承担数据库唯一性最终保证。
5. 不直接写 Redis。
6. 不直接操作 Link 数据库。

### **6.3.4 短码唯一性业务流程**
<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796439007849-1db308d7-0252-4ec9-b418-a489edbb3cf7.png)

flowchart TD

    A[接收创建请求] --> B{是否自定义短码}

    B -->|是| C[校验自定义短码格式]

    B -->|否| D[SecureRandom 生成 7 位 Base62]

    C --> E[执行唯一性检查]

    D --> E

    E --> F[尝试保存 Link]

    F --> G{MySQL 唯一索引冲突?}

    G -->|否| H[创建成功]

    G -->|是| I{是否自定义短码?}

    I -->|是| J[返回 409 冲突]

    I -->|否| K{是否达到重试上限?}

    K -->|否| D

    K -->|是| L[返回可识别的系统错误]

SAD 建议自动生成短码冲突最多重试 5 次。

这里要特别强调：

**应用层预检查只是优化，MySQL 唯一索引才是最终正确性保障。**

不能通过“Redis 中不存在”直接认定短码一定可用。

## **6.4 OriginalUrl 值对象**
OriginalUrl 表示短链接指向的原始 URL。

SRS 要求：

+ URL 非空。
+ 默认只允许 HTTP、HTTPS。
+ URL 长度上限为 2048 个字符（冻结值，与 SRS 7.2.1、DB `VARCHAR(2048)`、API 校验一致）。
+ 禁止 `javascript:`、`file:` 等危险协议。
+ 校验有效主机名。
+ 不允许不必要的用户名和密码信息。
+ 不主动访问目标 URL。

值对象示例：

```plain
public record OriginalUrl(String value) {

    public OriginalUrl {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                "原始 URL 不能为空"
            );
        }

        if (value.length() > 2048) {
            throw new IllegalArgumentException(
                "URL 长度超过限制"
            );
        }

        URI uri;

        try {
            uri = URI.create(value);
        } catch (Exception e) {
            throw new IllegalArgumentException(
                "URL 格式不合法"
            );
        }

        String scheme = uri.getScheme();

        if (scheme == null ||
            !(scheme.equalsIgnoreCase("http")
              || scheme.equalsIgnoreCase("https"))) {
            throw new IllegalArgumentException(
                "只允许 HTTP 或 HTTPS"
            );
        }

        if (uri.getHost() == null ||
            uri.getHost().isBlank()) {
            throw new IllegalArgumentException(
                "URL 必须包含合法主机名"
            );
        }

        if (uri.getUserInfo() != null) {
            throw new IllegalArgumentException(
                "URL 不允许包含用户凭证"
            );
        }
    }
}
```

实际工程还需要根据 URL 规范处理国际化域名、端口、特殊字符和规范化问题。

### **URL 安全边界**
本项目 V1.0 不主动请求目标网站。

因此：

```plain
创建短链接
    │
    ▼
URL 格式校验
    │
    ▼
协议校验
    │
    ▼
域名与规则校验
    │
    ▼
必要时 AI 风险辅助判断
    │
    ▼
业务创建
```

不能把 URL 格式校验误写成 URL 网络访问检测。

## **6.5 LinkStatus 值对象与状态机**
### **6.5.1 状态定义**
| 状态 | 含义 | 是否允许跳转 |
| --- | --- | --- |
| ACTIVE | 正常有效 | 是 |
| DISABLED | 用户主动禁用 | 否 |
| EXPIRED | 已过期 | 否 |
| BLOCKED | 管理员封禁 | 否 |
| DELETED | 已删除 | 否 |


### **6.5.2 状态流转**
<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796439054246-b77bd290-b707-4f29-b750-40d860c2a4e0.png)

stateDiagram-v2

    [*] --> ACTIVE: 创建成功



    ACTIVE --> DISABLED: 用户禁用

    DISABLED --> ACTIVE: 用户启用



    ACTIVE --> BLOCKED: 管理员封禁

    DISABLED --> BLOCKED: 管理员封禁



    ACTIVE --> EXPIRED: 达到过期时间

    DISABLED --> EXPIRED: 达到过期时间



    ACTIVE --> DELETED: 删除

    DISABLED --> DELETED: 删除

    BLOCKED --> DELETED: 删除策略允许时



    BLOCKED --> ACTIVE: 解除封禁（未到期）

    BLOCKED --> EXPIRED: 解除封禁（已到期）

这里的状态图表达业务状态关系。

**已冻结的转换规则（见 21.8）：**

+ SRS 明确有封禁、解除封禁接口。
+ SRS 明确有启用、禁用接口。
+ **解除封禁的目标状态冻结为：** `expire_at` 为空或未到期 → `ACTIVE`；`expire_at` 已到期 → `EXPIRED`。**不再存在 `BLOCKED → DISABLED` 这条转换**，因为系统不持久化"封禁前的状态"，无法可靠恢复到用户主动禁用的状态。
+ **删除不可恢复：** `DELETED` 为终态，V1.0 无恢复接口，短码不重新分配。

### **6.5.3 状态判断原则**
不能只判断 `status == ACTIVE`。

还必须检查：

```plain
是否已经逻辑删除？
是否已经达到过期时间？
是否被管理员封禁？
是否处于用户禁用状态？
```

建议将跳转许可判断抽象为：

```plain
public boolean canRedirect(Instant now) {

    if (deleted) {
        return false;
    }

    if (status != LinkStatus.ACTIVE) {
        return false;
    }

    if (expireAt != null &&
        !expireAt.isAfter(now)) {
        return false;
    }

    return true;
}
```

注意：这里将过期时间作为最终判断条件，避免后台定时任务尚未执行时，过期链接仍然能够访问。

## **6.6 Link 聚合核心行为**
```plain
public class Link {

    private Long linkId;
    private ShortCode shortCode;
    private OriginalUrl originalUrl;
    private Long userId;
    private String title;
    private String description;
    private LinkStatus status;
    private Instant expireAt;
    private Integer version;
    private boolean deleted;

    public void changeOriginalUrl(
            OriginalUrl newUrl) {

        ensureNotDeleted();
        this.originalUrl = newUrl;
    }

    public void disable() {

        ensureNotDeleted();

        if (status == LinkStatus.EXPIRED) {
            throw new DomainException(
                "过期链接不能通过禁用操作改变状态"
            );
        }

        if (status == LinkStatus.BLOCKED) {
            throw new DomainException(
                "被封禁链接不能由普通用户启用或禁用"
            );
        }

        this.status = LinkStatus.DISABLED;
    }

    public void enable(Instant now) {

        ensureNotDeleted();

        if (status == LinkStatus.BLOCKED) {
            throw new DomainException(
                "被封禁链接不能由普通用户启用"
            );
        }

        if (expireAt != null &&
            !expireAt.isAfter(now)) {
            throw new DomainException(
                "已过期链接不能直接启用"
            );
        }

        if (status == LinkStatus.EXPIRED) {
            throw new DomainException(
                "已过期链接不能直接启用"
            );
        }

        this.status = LinkStatus.ACTIVE;
    }

    public void block() {

        ensureNotDeleted();

        this.status = LinkStatus.BLOCKED;
    }

    public void delete() {

        if (deleted) {
            return;
        }

        this.deleted = true;
        this.status = LinkStatus.DELETED;
    }

    public boolean canRedirect(Instant now) {

        return !deleted
            && status == LinkStatus.ACTIVE
            && (expireAt == null
                || expireAt.isAfter(now));
    }

    private void ensureNotDeleted() {

        if (deleted) {
            throw new DomainException(
                "短链接已删除"
            );
        }
    }
}
```

领域对象只负责自身状态和业务规则，不直接：

+ 操作数据库。
+ 删除 Redis Key。
+ 发布 RabbitMQ 消息。
+ 调用其他微服务。

这些由应用层和基础设施层完成。

## **6.7 Tag 聚合**
SRS 明确支持标签。

数据模型包含：

+ `short_link_tag`
+ `short_link_tag_relation`

因此标签可以作为独立的 Tag 聚合。

```plain
Tag Aggregate
      │
      ▼
     Tag
      │
      ├── tagId
      ├── userId
      ├── tagName
      └── createdAt
```

业务规则：

1. 标签属于创建它的用户。
2. 标签名称必须合法。
3. 用户不能随意关联其他用户的标签。
4. 一个标签可以被该用户的多个短链接关联。
5. 删除短链接不应误删其他链接仍在使用的标签。

Link 与 Tag 通过 ID 关联。

在 Link Service 内部，可以由应用层在同一个本地事务中完成：

```plain
创建 Link
    │
    ▼
校验 Tag 所属用户
    │
    ▼
建立 Link-Tag 关联
    │
    ▼
提交本地事务
```

## **6.8 分组模型**
SRS 创建请求包含 `groupName`，列表查询也支持分组筛选。

但是 SRS 的核心数据模型没有定义独立的分组表，也没有明确分组的创建、修改、删除、成员管理和权限规则。

因此 V1.0 DDD 采用：

**将 groupName 作为 Link 的分组属性，而不是独立的 Group 聚合。**

```plain
Link
 ├── linkId
 ├── shortCode
 ├── originalUrl
 ├── userId
 ├── groupName
 └── ...
```

这样不会擅自增加完整的分组管理领域。

如果未来需要分组的独立生命周期，再通过需求变更将其升级为独立聚合。

## **6.9 Link 创建业务用例**
P0 核心用例

### **6.9.1 创建命令**
```plain
public record CreateLinkCommand(
    Long userId,
    String originalUrl,
    String customCode,
    String title,
    String description,
    Instant expireAt,
    List<String> tags,
    String groupName
) {}
```

`userId` 必须来自可信服务端身份上下文，不能直接信任客户端或 LLM 输出。

### **6.9.2 创建流程**
<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796439087178-364ae985-9e42-4dc6-94fd-a32d70440e8d.png)

sequenceDiagram

    participant U as 用户

    participant G as Gateway

    participant L as Link Service

    participant D as Domain

    participant DB as Link MySQL

    participant O as Outbox



    U->>G: POST /api/v1/links

    G->>G: JWT 校验

    G->>L: 传递可信身份上下文

    L->>L: 创建参数校验

    L->>L: 用户状态/权限/配额校验

    L->>D: 构建 OriginalUrl

    D->>D: URL 业务规则校验

    L->>L: 协调风险检查

    L->>D: 生成 ShortCode

    D->>D: 创建 Link 聚合

    L->>DB: 保存 Link 与关联数据

    L->>O: 写入 Outbox 事件

    DB-->>L: 提交成功

    L-->>G: 返回短链接

    G-->>U: 创建成功

### **6.9.3 创建业务规则**
| 规则 | 负责位置 |
| --- | --- |
| 用户必须登录 | Gateway + Link Application |
| 用户必须有创建权限 | Link Application |
| 用户状态必须允许创建 | User 身份状态校验机制 |
| 用户配额检查 | Link Application |
| URL 格式合法 | OriginalUrl |
| URL 风险检查 | Link Application 协调 Risk Policy |
| 短码格式合法 | ShortCode |
| 短码生成 | ShortCodeGenerator |
| 短码唯一 | MySQL 唯一索引 |
| 创建不留半成品 | Link Service 本地事务 |
| 缓存通知可靠 | Outbox + RabbitMQ |


### **6.9.4 事务边界**
创建短链接的本地事务：

```plain
BEGIN

1. 保存 short_link
2. 保存标签关系
3. 保存操作审计记录（如采用本地审计）
4. 保存必要的 Outbox 事件

COMMIT
```

不能将 User Service、Redis、RabbitMQ、AI 模型调用等全部纳入一个数据库事务。

如果创建时风险检查需要调用 AI，应在持久化事务开始前完成必要的外部调用，避免长时间持有数据库事务和连接。

## **6.10 Link 修改、删除、启用、禁用**
| 用例 | 应用服务 | 领域行为 | 关键约束 |
| --- | --- | --- | --- |
| 修改短链接 | UpdateLinkService | changeOriginalUrl、更新元数据 | 资源归属校验 |
| 删除短链接 | DeleteLinkService | delete | 软删除，保留统计 |
| 启用短链接 | EnableLinkService | enable | 不允许绕过过期和封禁状态 |
| 禁用短链接 | DisableLinkService | disable | 用户只能操作自己的链接 |
| 管理员封禁 | BlockLinkService | block | 需要管理员权限 |
| 管理员解除封禁 | UnblockLinkService | unblock | 恢复规则需明确 |
| 查询详情 | GetLinkDetailService | 读取聚合 | 用户隔离 |
| 查询列表 | ListLinksService | 查询模型 | 分页和过滤 |


修改、删除、禁用、封禁等会影响跳转结果的操作，必须在数据库事务中写入缓存失效 Outbox 事件。

## **6.11 Link 领域事件**
| 领域事件 | 触发时机 | 作用 |
| --- | --- | --- |
| LinkCreated | 创建成功 | 表达短链接创建事实 |
| LinkUpdated | 链接属性修改 | 表达链接信息变化 |
| LinkDisabled | 用户禁用 | 通知相关边界 |
| LinkEnabled | 用户启用 | 通知相关边界 |
| LinkBlocked | 管理员封禁 | 通知缓存清理 |
| LinkUnblocked | 管理员解除封禁 | 通知缓存清理 |
| LinkDeleted | 逻辑删除成功 | 通知缓存清理 |
| LinkExpired | 业务确认过期 | 表达过期事实 |


需要区分：

+ Domain Event：服务内部领域事实。
+ Integration Event：跨服务传播的契约消息。

例如：

```plain
LinkBlocked
    │
    ▼
Link Application
    │
    ▼
写入 Outbox
    │
    ▼
LinkCacheInvalidationEvent
    │
    ▼
RabbitMQ
    │
    ▼
Redirect Service
    │
    ▼
删除 Redis 缓存
```

## **6.12 Link Service 数据所有权**
Link Service 独占（物理表名与 DB Design 一致）：

| 数据 | 物理表 |
| --- | --- |
| 短链接聚合（含状态、短码唯一性、`group_name`） | `sl_link` |
| 标签聚合 | `sl_link_tag` |
| 链接-标签关联 | `sl_link_tag_relation` |
| **风险记录与复核** | `sl_risk_record` |
| 短链接操作审计 | `sl_link_audit_log` |
| 缓存失效事件 Outbox | `sl_outbox_event` |

**RiskRecord 归属已冻结为 Link Management Context。** 原本文写作"待明确归属"，是因为 SAD 4.1.4 曾把 `/api/v1/admin/risks/**` 路由到 Analytics Service。该冲突已在 SAD 修订中关闭：风险记录直接关联短链接、直接影响短链接是否允许创建与是否封禁，只有 Link Service 能完成"风险结论 → Link 状态转换 → 审计"的原子闭环。Analytics Service 无 `sl_risk_record` 表，也不拥有短链接状态，不具备承担该职责的数据基础。

# **第七章：Redirect Service 领域模型设计**
## **7.1 Redirect Context 的特殊性**
Redirect Service 虽然是独立业务微服务，但它不拥有短链接的权威业务数据。

这是本项目一个重要的领域边界。

```plain
Link Service
    │
    │ 权威短链接数据
    ▼
MySQL
    │
    │ 内部查询接口
    ▼
Redirect Service
    │
    ▼
Redis 查询缓存
```

Redirect Service 的领域模型主要围绕：

+ 短码解析。
+ 跳转许可判断。
+ 目标地址获取。
+ HTTP 302 响应。
+ 访问事件生成。

## **7.2 Redirect 领域模型**
```plain
Redirect Context
       │
       ├── RedirectEntry
       │      ├── shortCode
       │      ├── originalUrl
       │      ├── linkStatus
       │      ├── expireAt
       │      ├── deleted
       │      └── version
       │
       ├── RedirectDecision
       │      ├── allowed
       │      ├── targetUrl
       │      └── rejectReason
       │
       └── VisitEvent
              ├── eventId
              ├── linkId
              ├── ownerUserId
              ├── eventTime
              ├── visitorInfo
              └── deviceInfo
```

其中：

+ RedirectEntry 是跳转查询模型，不是 Link 的权威领域实体。
+ RedirectDecision 是值对象。
+ VisitEvent 是跨服务事件契约，Analytics Service 是访问统计数据的权威拥有者。

## **7.3 RedirectEntry**
RedirectEntry 是 Redis 缓存反序列化后的模型。

字段与 SAD 缓存结构保持一致：

| 字段 | 说明 |
| --- | --- |
| shortCode | 短码 |
| originalUrl | 原始 URL |
| linkId | 短链接 ID |
| ownerUserId | 短链接所有者 ID |
| status | 链接状态 |
| expireAt | 过期时间 |
| deleted | 删除标记 |
| version | 版本 |


RedirectEntry 不能通过修改 Redis 数据反向改变 Link Service 的业务状态。

Redis 不是业务事实源。

## **7.4 RedirectDecision**
```plain
public record RedirectDecision(
    boolean allowed,
    String targetUrl,
    String rejectReason
) {

    public static RedirectDecision allow(
            String targetUrl) {
        return new RedirectDecision(
            true,
            targetUrl,
            null
        );
    }

    public static RedirectDecision reject(
            String reason) {
        return new RedirectDecision(
            false,
            null,
            reason
        );
    }
}
```

核心判断：

```plain
短码是否存在？
      │
      ▼
是否逻辑删除？
      │
      ▼
状态是否 ACTIVE？
      │
      ▼
是否已经过期？
      │
      ▼
是否允许跳转？
```

## **7.5 RedirectPolicy 领域服务**
RedirectPolicy 负责判断当前短链接是否允许跳转。

```plain
public class RedirectPolicy {

    public RedirectDecision evaluate(
            RedirectEntry entry,
            Instant now) {

        if (entry == null) {
            return RedirectDecision.reject(
                "LINK_NOT_FOUND"
            );
        }

        if (entry.deleted()) {
            return RedirectDecision.reject(
                "LINK_DELETED"
            );
        }

        if (entry.status() != LinkStatus.ACTIVE) {
            return RedirectDecision.reject(
                "LINK_NOT_ACTIVE"
            );
        }

        if (entry.expireAt() != null
                && !entry.expireAt().isAfter(now)) {
            return RedirectDecision.reject(
                "LINK_EXPIRED"
            );
        }

        return RedirectDecision.allow(
            entry.originalUrl()
        );
    }
}
```

RedirectPolicy 不依赖 MySQL、Redis 或 OpenFeign。

它只负责跳转业务规则。

## **7.6 跳转应用服务**
核心用例：

`ResolveShortLinkService`

流程：

```plain
flowchart TD
    A[收到 GET /{shortCode}] --> B[校验短码格式]
    B --> C[查询 Redis]
    C --> D{缓存命中?}
    D -->|是| E[获取 RedirectEntry]
    D -->|否| F[调用 Link Service 内部接口]
    F --> G{短链接是否存在?}
    G -->|否| H[返回 404]
    G -->|是| I[构建 RedirectEntry]
    I --> J[回填 Redis]
    E --> K[RedirectPolicy]
    J --> K
    K --> L{是否允许跳转?}
    L -->|否| M[返回 404/410 等业务响应]
    L -->|是| N[返回 HTTP 302]
    N --> O[异步产生访问事件]
```

### **7.6.1 HTTP 状态码**
| 场景 | 状态码 |
| --- | --- |
| 正常跳转 | 302 |
| 短码不存在 | 404 |
| 链接过期 | 410 |
| 链接禁用 | 410 或统一拒绝页面 |
| 链接封禁 | 410 或统一拒绝页面 |
| 参数非法 | 400 |
| 服务暂时不可用 | 503 |


外部访问者不应通过响应信息获知管理员封禁的内部细节。

### **7.6.2 缓存 TTL**
SAD 给出的初始 TTL 为 5 分钟。

同时受链接有效期约束：

\[ TTL = \min(300s,\ 剩余有效时间) \]

永久有效链接按照 TTL 上限缓存。

已经过期的链接不能作为有效缓存返回。

### **7.6.3 缓存失效**
Link Service 更新数据库后：

1. 同一数据库事务写入 Outbox。
2. Outbox 发布缓存失效事件。
3. RabbitMQ 将事件投递给 Redirect Service。
4. Redirect Service 删除对应 Redis Key。
5. 失败时重试。
6. TTL 作为兜底。

需要明确：

**异步缓存失效是最终一致性方案，不保证封禁在所有并发情况下绝对即时生效。**

如果产品要求管理员封禁必须零延迟生效，需要单独设计强一致状态检查，不能只依靠普通缓存失效。

## **7.7 访问事件产生**
Redirect Service 负责产生访问事件，不负责统计聚合。

事件示例（统一信封，与 API Design 11.4 / SAD 4.5.3 / DB 16.1 一致）：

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

注意：

+ `ownerUserId` 是短链接所有者快照，不是访问者。原 DDD 使用 `userId`，与 DB `owner_user_id`、API `ownerUserId` 不一致且易误读，现已改名。
+ `visitorHash` 是 UV 去重标识，`ipHash` 是 IP 匿名化标识，二者用途不同，不能互相替代。原 DDD 只有 `ipHash` 却要求按 `visitorId` 做 UV 去重，缺少可用字段。
+ `eventId` 是访问事件唯一标识，也是消费幂等键。
+ **原始 `userAgent` 不进入事件契约**，只传解析后的 `deviceType` / `browser` / `os`。
+ `ipHash` 应使用带密钥的 HMAC 等隐私保护方式。
+ User-Agent 和 Referer 需要考虑保留期限和脱敏。
+ 访问事件不能将 IP 哈希误当成精确自然人身份。
+ 事件类型名统一为 `LinkVisited`（原 `LINK_VISIT` 已废弃）。

## **7.8 Redirect Service 事务边界**
Redirect Service 不承担短链接业务数据库事务。

其主要运行过程是：

```plain
HTTP 请求
   │
   ▼
Redis 查询
   │
   ├── 命中：本地规则判断
   │
   └── 未命中：Feign 查询 Link
   │
   ▼
返回 302
   │
   ▼
有界异步发布访问事件
```

访问事件发布失败不能无限阻塞跳转。

SAD 不承诺跳转链路完全零丢失，因此 DDD 也不能把它描述成绝对可靠的 Exactly Once 统计。

# **第八章：Analytics Service 领域模型设计**
## **8.1 Analytics Context 总览**
```plain
Analytics Context
       │
       ├── VisitEvent Aggregate
       │      ├── eventId
       │      ├── linkId
       │      ├── visitorId
       │      ├── visitTime
       │      ├── referer
       │      └── deviceInfo
       │
       ├── DailyStats Aggregate
       │      ├── linkId
       │      ├── ownerUserId
       │      ├── statDate
       │      └── pv
       │
       ├── VisitorIdentity（UV 去重明细）
       │      ├── linkId
       │      ├── statDate
       │      └── visitorHash
       │
       ├── SourceStats Aggregate
       │      ├── linkId
       │      ├── statDate
       │      ├── sourceType
       │      └── sourceDomain
       │
       └── DeviceStats Aggregate
              ├── linkId
              ├── statDate
              ├── deviceType
              ├── browser
              └── os
```

**命名与结构修正：**

1. `shortLinkId` → `linkId`。DB Design 全部统计表使用 `link_id`，DDD 原用 `shortLinkId` 与物理列不一致。
2. `DailyStats` 不再包含 `uv` 字段。UV 由 `sl_visit_uv_daily` 的唯一约束推导，不维护冗余计数列（见 SRS 10.9.1、SAD 8.5）。
3. 新增 `VisitorIdentity`（对应 `sl_visit_uv_daily`），否则 UV 去重没有对应领域模型。
4. `SourceStats` 补 `sourceDomain`，`DeviceStats` 补 `browser`/`os`，与 `uk_link_date_source`、`uk_link_date_device` 唯一键组成一致。

## **8.2 VisitEvent 聚合**
统计数据入口

### **8.2.1 聚合结构**
```plain
VisitEvent
    │
    ├── eventId
    ├── shortLinkId
    ├── visitorId
    ├── visitTime
    ├── referer
    ├── deviceType
    ├── browser
    ├── os
    ├── ipHash
    └── createdAt
```

### **8.2.2 核心业务规则**
1. 每个事件必须具有唯一 eventId。
2. 相同 eventId 不得重复累计统计。
3. PV 按有效访问事件累计。
4. UV 按统计周期内的匿名访问标识去重。
5. 来源信息需要标准化分类。
6. 设备信息需要标准化分类。
7. 访问事件必须考虑隐私保护。
8. 统计数据必须可追溯。

### **8.2.3 事件幂等**
SAD 采用：

**至少一次投递 + 消费幂等。**

核心处理：

```plain
收到 RabbitMQ 消息
       │
       ▼
校验 eventId
       │
       ▼
尝试插入访问事件
       │
       ├── 唯一键冲突
       │       │
       │       ▼
       │     已处理
       │       │
       │       ▼
       │      ACK
       │
       └── 插入成功
               │
               ▼
           更新 PV
               │
               ▼
           更新 UV
               │
               ▼
           更新来源统计
               │
               ▼
           更新设备统计
               │
               ▼
           提交事务
               │
               ▼
              ACK
```

数据库事务成功提交之后才能 ACK。

## **8.3 PV 统计模型**
PV 表示访问次数。

SRS 定义：

**一次有效访问事件计为一次 PV。**

因此：

\[ PV = \text{有效访问事件数量} \]

例如：

| 事件 | 访问标识 | PV 增量 |
| --- | --- | --- |
| 第一次访问 | A | 1 |
| 第二次访问 | A | 1 |
| 第三次访问 | B | 1 |
| 第四次访问 | C | 1 |


总 PV：

\[ PV = 4 \]

## **8.4 UV 统计模型**
UV 表示指定统计周期内的匿名访问标识去重数量。

例如：

| 事件 | 访问标识 | UV 增量 |
| --- | --- | --- |
| 第一次访问 | A | 1 |
| 第二次访问 | A | 0 |
| 第三次访问 | B | 1 |
| 第四次访问 | C | 1 |


总 UV：

\[ UV = 3 \]

UV 不等于真实独立自然人数。

**UV 口径已冻结（见 21.6）：** `visitor_hash = HMAC-SHA256(daily_secret, client_ip + "|" + user_agent)`，`daily_secret` 每自然日轮换；唯一键 `(link_id, stat_date, visitor_hash)`；`stat_date` 按 UTC+08:00 计算；跨自然日重新计数。同一访客当日首次到达时的来源计入来源 UV（首次来源归因）。

## **8.5 DailyStats 聚合**
```plain
DailyStats
     │
     ├── statsId
     ├── shortLinkId
     ├── statDate
     └── pv
```

唯一约束：

```plain
UNIQUE KEY uk_link_date(
    link_id,
    stat_date
)
```

**结构修正：** `DailyStats` 只承载 PV（对应 `sl_visit_pv_daily`）。UV 由独立的 `VisitorIdentity`（`sl_visit_uv_daily`）通过唯一键去重推导，不在 PV 聚合上挂 `uv` 字段，避免"去重明细与计数值不一致"。

聚合根负责维护指定短链接在指定日期的 PV 聚合结果。

### **8.5.1 核心行为**
```plain
public class DailyStats {

    private Long shortLinkId;
    private LocalDate statDate;
    private long pv;
    private long uv;

    public void incrementPv() {
        this.pv++;
    }

    public void incrementUv() {
        this.uv++;
    }
}
```

注意：重复事件不能再次调用 `incrementPv()` 或 `incrementUv()`。

幂等检查必须在聚合更新前完成，并通过数据库唯一约束保障并发安全。

## **8.6 SourceStats 聚合**
```plain
SourceStats
      │
      ├── shortLinkId
      ├── statDate
      ├── sourceType
      └── pv
```

用于统计：

+ 直接访问。
+ 搜索引擎。
+ 社交平台。
+ 外部网站。
+ 其他来源。

具体来源分类规则属于统计口径详细设计。

## **8.7 DeviceStats 聚合**
```plain
DeviceStats
      │
      ├── shortLinkId
      ├── statDate
      ├── deviceType
      └── pv
```

用于统计：

+ PC。
+ MOBILE。
+ TABLET。
+ UNKNOWN。

Browser 和 OS 也在访问明细中记录，是否单独建立聚合表不属于当前 SRS 已冻结的数据模型。

## **8.8 统计领域服务**
| 领域服务 | 职责 |
| --- | --- |
| VisitEventIdempotencyService | 访问事件幂等判断 |
| PVCalculationService | PV 增量计算 |
| UVCalculationService | UV 去重计算 |
| SourceClassificationService | 来源分类 |
| DeviceClassificationService | 设备分类 |
| AnalyticsAggregationService | 聚合统计协调 |


这些属于 Analytics Service 内部领域能力，不需要拆成额外微服务。

## **8.9 统计消费事务**
一个访问事件的消费过程应尽量放在 Analytics Service 的同一个本地事务中：

```plain
BEGIN

1. 插入 sl_visit_event（event_id 唯一索引即幂等判断）
2. 插入/累加 sl_visit_pv_daily.pv
3. 插入 sl_visit_uv_daily（唯一键冲突即非首次访客）
4. 首次访客才累加来源/设备 UV；PV 按事件累加
5. 插入/累加 sl_visit_source_daily
6. 插入/累加 sl_visit_device_daily

COMMIT

ACK RabbitMQ
```

**修正说明：** 原伪代码第 2 步"检查 eventId 唯一性"与第 1 步"插入 visit_event"重复，且把 UV 拆成"执行去重"与"更新 uv"两步——但 `sl_visit_uv_daily` 只做去重、不维护冗余计数列，不存在"更新 link_daily_stats.uv"这一步。现按 DB Design 的实际表结构（PV 表 + UV 去重表分离）重写。

如果数据库事务失败：

+ 不 ACK。
+ 按配置进行有限重试。
+ 达到失败策略后进入死信队列。
+ 记录异常和监控指标。

## **8.10 Analytics 查询模型**
Analytics 的查询主要面向看板和 AI 工具。

| 查询模型 | 对应需求 |
| --- | --- |
| AnalyticsOverview | 总览 |
| VisitTrend | 访问趋势 |
| SourceDistribution | 来源分布 |
| DeviceDistribution | 设备分布 |
| TopLinks | 热门短链接 |
| VisitDetail | 访问明细 |
| LinkAnalytics | 指定链接统计 |


查询模型不一定都需要独立聚合根。

对于纯统计展示数据，可以使用 Query DTO 或 Read Model，避免为了 DDD 而给每一个查询结果建立复杂领域实体。

## **8.11 Analytics Service 数据所有权**
Analytics Service 独占（物理表名）：

+ `sl_visit_event`
+ `sl_visit_pv_daily`
+ `sl_visit_uv_daily`
+ `sl_visit_source_daily`
+ `sl_visit_device_daily`
+ 访问事件幂等由 `sl_visit_event.uk_event_id` 承担，**不另建幂等表**。

不允许直接查询 Link Service 的 `sl_link` 表。

如果统计页面需要短链接名称、短码或标题，应通过明确的服务接口或必要的事件投影获得数据，不能跨库 JOIN。

# **第九章：AI Service 领域模型设计**
## **9.1 AI Context 总览**
```plain
AI Context
      │
      ├── Conversation Aggregate
      │      ├── Conversation
      │      └── Message
      │
      ├── AIRequest Model
      │      ├── RequestId
      │      ├── UserId
      │      ├── Prompt
      │      └── ModelInfo
      │
      ├── LinkAssistant
      │      └── LinkCreationSuggestion
      │
      ├── AnalyticsAssistant
      │      └── AnalyticsQueryIntent
      │
      ├── Report Aggregate
      │      └── AIReport
      │
      └── AI Usage
             ├── TokenUsage
             ├── AI Call Log
             └── EstimatedCost
```

## **9.2 Conversation 聚合**
### **9.2.1 聚合结构**
```plain
Conversation Aggregate
       │
       ▼
  Conversation
       │
       ├── conversationId
       ├── userId
       ├── title
       ├── status
       ├── createdAt
       │
       └── Messages
              ├── User Message
              ├── Assistant Message
              └── Tool Message
```

Conversation 是聚合根。

Message 是会话中的实体。

### **9.2.2 核心规则**
1. 会话必须属于一个用户。
2. 用户只能访问自己的会话。
3. 不同用户的会话上下文必须隔离。
4. 消息必须具有明确角色。
5. 支持 USER、ASSISTANT、TOOL。
6. 会话历史长度必须受控。
7. 会话删除按数据保留策略处理。
8. 工具调用过程必须记录。
9. Token 使用量需要记录。

### **9.2.3 Message**
```plain
Message
   │
   ├── messageId
   ├── conversationId
   ├── role
   ├── content
   ├── toolName
   ├── tokenUsage
   └── createdAt
```

Message 是 Conversation 内部实体，不需要单独成为微服务。

## **9.3 AIRequest 模型**
AIRequest 表示一次 AI 请求。

```plain
AIRequest
    │
    ├── requestId
    ├── userId
    ├── conversationId
    ├── prompt
    ├── provider
    ├── modelName
    ├── status
    ├── startTime
    └── endTime
```

用于协调：

+ 请求接收。
+ 用户身份确认。
+ Prompt 组装。
+ 模型调用。
+ 工具选择。
+ 工具执行。
+ 响应生成。
+ 调用日志记录。

AIRequest 不代表模型调用结果天然可信。

模型输出必须经过结构化校验和业务规则校验。

## **9.4 LinkCreationSuggestion 值对象**
AI 核心业务能力

AI 智能创建的核心输出不是最终 Link，而是创建建议。

```plain
LinkCreationSuggestion
       │
       ├── originalUrl
       ├── suggestedAlias
       ├── expireAt
       ├── tags
       └── description
```

这与 SRS 的 AI 创建建议结构保持一致。

示例：

```plain
{
  "originalUrl": "https://example.com/spring-sale",
  "suggestedAlias": "spring-sale",
  "expireAt": "2027-03-31T23:59:59",
  "tags": [
    "微信公众号",
    "春季活动"
  ],
  "description": "春季营销活动短链接"
}
```

### **9.4.1 为什么建议对象不能直接等同于 Link？**
因为：

+ AI 可能提取错误。
+ AI 可能产生非法短码。
+ AI 可能输出无效 URL。
+ AI 可能理解错过期时间。
+ AI 可能生成重复短码。
+ AI 不能决定用户是否真的创建。
+ AI 不拥有 Link 的业务数据库。

因此：

**AI 负责生成建议，Link Service 负责最终创建。**

## **9.5 AI 创建建议状态**
**冻结状态机（与 API Design 9.6、TD 11.5 完全一致）：**

| 状态 | 含义 | 是否为终态 |
| --- | --- | --- |
| `PENDING_CONFIRMATION` | 建议已生成，等待用户确认 | 否 |
| `PROCESSING` | 用户已确认，正在调用 Link Service | 否 |
| `COMPLETED` | Link Service 创建成功，携带 `linkId`/`shortCode` | 是 |
| `FAILED` | 创建失败（业务校验不通过或下游异常） | 是 |
| `REJECTED` | 用户主动拒绝 | 是 |
| `EXPIRED` | 建议超时未确认失效 | 是 |

```plain
PENDING_CONFIRMATION
        │
        ├── 用户确认 ──▶ PROCESSING ──┬── 创建成功 ──▶ COMPLETED
        │                             └── 创建失败 ──▶ FAILED
        ├── 用户拒绝 ──▶ REJECTED
        └── 超时 ─────▶ EXPIRED
```

这些状态属于 AI 创建流程的内部状态，**不改变 Link 的业务状态机**。

**状态收敛说明：** 原 DDD 使用 7 个状态（`DRAFT`/`PENDING_CONFIRMATION`/`CONFIRMED`/`REJECTED`/`EXPIRED`/`SUBMITTED`/`FAILED`），TD 11.5 使用 4 个（`PENDING_CONFIRMATION`/`PROCESSING`/`COMPLETED`/`FAILED`），API Design 只暴露 2 个（`PENDING_CONFIRMATION`/`CONFIRMED`）。三份文档状态集合两两不等，实现时无法对齐。现统一为上表 6 个状态：`CONFIRMED` 与 `SUBMITTED` 合并为 `PROCESSING`（确认即进入执行），`DRAFT` 合并进 `PENDING_CONFIRMATION` 之前的过程（不落库），并补 `COMPLETED` 以表达"创建结果已确定"这一必要终态。

流程（可直接用于 PlantUML 渲染）：

```plain
stateDiagram-v2

    [*] --> PENDING_CONFIRMATION

    PENDING_CONFIRMATION --> PROCESSING: 用户确认（CAS 更新，失败即视为已消费）

    PENDING_CONFIRMATION --> REJECTED: 用户拒绝

    PENDING_CONFIRMATION --> EXPIRED: 超时失效

    PROCESSING --> COMPLETED: Link Service 创建成功

    PROCESSING --> FAILED: 创建失败

    COMPLETED --> [*]

    FAILED --> [*]

    REJECTED --> [*]

    EXPIRED --> [*]
```

**一次性消费保证：** `PENDING_CONFIRMATION → PROCESSING` 必须使用条件更新（`UPDATE ... WHERE status='PENDING_CONFIRMATION'`），受影响行数为 0 即判定重复确认，直接返回既有结果，不得再次调用 Link Service。

### **9.5.1 用户确认机制**
必须满足：

```plain
AI 生成建议
     │
     ▼
JSON Schema 校验
     │
     ▼
前端展示建议卡片
     │
     ▼
用户检查并修改
     │
     ▼
用户明确确认
     │
     ▼
前端提交创建请求
     │
     ▼
AI Service 调用 Link Service
     │
     ▼
Link Service 重新校验
     │
     ▼
真正创建短链接
```

未确认：

**不允许创建短链接。**

确认也不代表业务创建必然成功。Link Service 必须重新执行：

+ 用户身份校验。
+ 资源权限校验。
+ URL 校验。
+ 短码唯一性校验。
+ 过期时间校验。
+ 配额校验。
+ 必要的风险校验。

## **9.6 AnalyticsQueryIntent**
用于表达用户的自然语言统计查询意图。

例如：

```plain
用户：
分析我最近 7 天的访问情况，
告诉我哪个短链接表现最好。
```

AI 解析为：

```plain
{
  "queryType": "TOP_LINKS",
  "startDate": "2026-11-28",
  "endDate": "2026-12-05",
  "limit": 5
}
```

这里只是示例结构。

实际查询参数需要经过 JSON Schema 和业务校验。

AI 不允许：

+ 生成任意 SQL。
+ 自行决定访问其他用户数据。
+ 传入伪造 userId。
+ 自行访问 Analytics 数据库。

真正的用户身份由 AI Service 从可信请求上下文获取。

## **9.7 AIReport 聚合**
SRS 要求支持运营报告生成和保存。

AIReport 可以建模为独立聚合。

```plain
AIReport Aggregate
       │
       ▼
    AIReport
       │
       ├── reportId
       ├── userId
       ├── title
       ├── reportType
       ├── timeRange
       ├── sourceData
       ├── content
       ├── status
       ├── createdAt
       └── updatedAt
```

注意：

+ 统计事实必须来自 Analytics Service。
+ 报告中的统计数字不能由 LLM 自行编造。
+ LLM 负责解释、总结和建议。
+ 推测性结论必须与真实统计数据区分。
+ 报告只能被所属用户访问，管理员是否可以跨用户查询需按 SRS 权限规则处理。

## **9.8 TokenUsage 值对象**
```plain
TokenUsage
     │
     ├── promptTokens
     ├── completionTokens
     └── totalTokens
```

需要满足：

<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796439350233-ed77062b-7cba-4422-8411-cefba3b6bbaf.png)

\[ totalTokens = promptTokens + completionTokens \]

AI 调用日志还需要记录：

+ provider。
+ modelName。
+ latency。
+ status。
+ errorCode。
+ estimatedCost。
+ userId。
+ conversationId。

成本估算需要基于所选模型供应商的计价配置，不能将估算成本当作实际扣费金额。

## **9.9 AI Tool Calling 领域边界**
AI Tool Calling 是 AI Service 的应用能力，不是一个新的微服务。

SAD 已定义以下 **8 个工具**（名称冻结，与 SAD 8.4、TD 11.1 完全一致）：

| 工具 | 实际业务归属 | 作用 |
| --- | --- | --- |
| `createLinkDraft` | AI Service | 生成创建建议，**持久化到 `ai_message`（`content_type=LINK_SUGGESTION`）并返回 `suggestionId`**，但不写任何 Link 数据 |
| `createShortLink` | Link Service | 用户确认后创建（仅由 `/ai/links/confirm` 调用，不接受模型直接触发） |
| `getLinkDetail` | Link Service | 查询短链接 |
| `listUserLinks` | Link Service | 查询用户短链接 |
| `getAnalyticsOverview` | Analytics Service | 查询统计总览（含 `topLinks`，"今日"由日期参数表达） |
| `getVisitTrend` | Analytics Service | 查询访问趋势 |
| `getTrafficSources` | Analytics Service | 查询来源分布 |
| `getDeviceDistribution` | Analytics Service | 查询设备分布 |

**修正说明：** 原 DDD 将 `createLinkDraft` 写成"不落库"，与 SAD 8.4 的修正结论（必须持久化建议，否则 `suggestionId` 无权威来源、无法校验归属与重复消费）矛盾。现与 SAD 对齐。


工具执行流程：

<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796439382106-d674e5a9-1044-4a65-ac00-9eefe60478c4.png)

sequenceDiagram

    participant U as 用户

    participant AI as AI Service

    participant LLM as LLM

    participant L as Link Service

    participant A as Analytics Service



    U->>AI: 自然语言请求

    AI->>LLM: 发送上下文

    LLM-->>AI: 返回工具调用意图

    AI->>AI: 白名单检查与参数校验

    AI->>AI: 获取可信用户身份



    alt 短链接查询

        AI->>L: 查询业务工具

        L->>L: 资源归属校验

        L-->>AI: 返回真实数据

    else 统计查询

        AI->>A: 统计业务工具

        A->>A: 用户数据权限校验

        A-->>AI: 返回真实统计

    else 创建建议

        AI->>LLM: 生成结构化建议

        LLM-->>AI: 返回建议

        AI-->>U: 展示确认卡片

        U->>AI: 明确确认

        AI->>L: 调用创建接口

        L->>L: 重新执行业务校验

        L-->>AI: 返回创建结果

    end



    AI-->>U: 返回自然语言结果

## **9.10 Tool Calling 安全规则**
必须遵守：

1. 用户身份由服务端上下文提供。
2. 工具参数通过 JSON Schema 校验。
3. 工具执行前执行服务端权限检查。
4. 业务服务再次进行资源归属校验。
5. 工具白名单固定。
6. 不允许任意 SQL。
7. 不允许任意 HTTP 请求。
8. 不允许任意内部服务调用。
9. 限制工具调用次数和执行时间。
10. 高风险操作需要用户确认。
11. 工具执行过程需要审计。
12. Prompt 不能替代后端安全控制。

**真正的安全边界是业务服务的授权和校验，而不是 Prompt 中写了什么。**

## **9.11 AI URL 风险辅助识别**
SRS 明确要求：

```plain
URL 提交
   │
   ▼
基础格式校验
   │
   ▼
域名与协议检查
   │
   ▼
风险规则检查
   │
   ▼
AI 风险辅助判断
   │
   ▼
风险分类
   │
   ├── 低风险：允许创建
   ├── 中风险：提示用户或待审核
   └── 高风险：拒绝创建
```

DDD 中建议分为两部分：

**Link Service：**

+ 负责创建流程中的安全校验协调。
+ 负责最终是否允许创建的业务决策。
+ 负责短链接状态的最终维护。

**AI Service：**

+ 提供风险辅助分析能力。
+ 根据 URL 字符串及必要上下文输出结构化风险判断。
+ 不直接创建、封禁或修改短链接。
+ 不将 LLM 的结论直接作为最终安全事实。

本项目不主动抓取目标网站内容。因此，AI 风险识别只处理系统已经获得的 URL 字符串和规则检查结果，不访问目标网站。

### **9.11.1 RiskAssessment 值对象**
```plain
RiskAssessment
       │
       ├── riskLevel
       ├── riskReason
       ├── detectionSource
       └── confidence
```

其中：

+ riskLevel：风险等级。
+ riskReason：风险原因。
+ detectionSource：规则或 AI。
+ confidence：模型辅助置信度（若模型支持且需要记录）。

风险等级的最终枚举、置信度阈值、规则库内容以及中风险是否直接进入待审核状态，仍需在详细设计中冻结。

### **9.11.2 风险决策原则**
| 风险等级 | 业务决策 | 执行方 |
| --- | --- | --- |
| 低风险 | 允许创建 | Link Service |
| 中风险 | 提示用户或进入待审核 | Link Service |
| 高风险 | 拒绝创建 | Link Service |


AI 只能提供风险辅助意见，不能绕过 Link Service 直接改变链接状态。

## **9.12 AI Service 数据所有权**
AI Service 独占（物理表名）：

| 数据 | 物理表 |
| --- | --- |
| AI 会话 | `ai_conversation` |
| 会话消息（含创建建议结构化内容） | `ai_message` |
| 模型/工具调用记录（请求级） | `ai_request_log` |
| Token 用量与费用（调用级） | `ai_token_usage` |
| AI 运营报告 | `ai_report` |

**创建建议流程数据不单独建表**：以 `ai_message.structured_content` + `suggestion_id` 承载，执行结果记录在 `ai_request_log.suggestion_id`。
**工具调用审计不单独建表**：由 `ai_request_log`（`call_type=TOOL`）承担。

不拥有：

+ `sl_link`
+ `sl_visit_event` 及其聚合表
+ `sl_risk_record`（权威风险记录归 Link）
+ `sys_user` 等 User Service 表。

# **第十章：聚合边界总表**
这是整个 DDD 设计的核心汇总。

| 微服务 | 聚合 | 聚合根 | 内部实体/值对象 | 数据权威归属 |
| --- | --- | --- | --- | --- |
| User | User | User | Email、PasswordHash、UserStatus | User |
| User | Role | Role | RoleCode | User |
| User | Permission | Permission | PermissionCode | User |
| User | RefreshToken | RefreshToken/TokenSession | Token 状态 | User |
| Link | Link | Link | ShortCode、OriginalUrl、LinkStatus、ExpireAt、Metadata | Link |
| Link | Tag | Tag | TagName | Link |
| Link | RiskRecord | RiskRecord | RiskLevel、RiskSource、ReviewStatus | Link |
| Redirect | 无持久化业务聚合 | — | RedirectEntry、RedirectDecision | 依赖 Link 权威数据 |
| Analytics | VisitEvent | VisitEvent | VisitorHash、VisitTime、DeviceInfo | Analytics |
| Analytics | DailyStats | DailyStats | StatDate、PV | Analytics |
| Analytics | VisitorIdentity | VisitorIdentity | StatDate、VisitorHash | Analytics |
| Analytics | SourceStats | SourceStats | SourceType、SourceDomain、PV、UV | Analytics |
| Analytics | DeviceStats | DeviceStats | DeviceType、Browser、OS、PV、UV | Analytics |
| AI | Conversation | Conversation | Message | AI |
| AI | AIReport | AIReport | ReportContent、DateRange | AI |
| AI | AI Usage | AI 调用记录 | TokenUsage、ModelInfo | AI |


补充说明：

+ Outbox（`sl_outbox_event`）是 Link Service 的基础设施持久化模型，不是业务聚合。
+ RedirectEntry 是跳转查询模型，不是 Link 聚合的副本所有权转移。
+ DTO、VO、Query Result 不应为了 DDD 而强行成为聚合。
+ **RiskRecord 权威归属已冻结为 Link（`sl_risk_record`）**，见 6.12 与 21.3。
+ Audit Log 不是聚合根，是各服务本地只追加的审计记录（`sys_audit_log` / `sl_link_audit_log`）。

# **第十一章：领域事件与集成事件设计**
## **11.1 为什么需要领域事件？**
领域事件表达：

**某个业务事实已经发生。**

例如：

+ 用户注册成功。
+ 短链接创建成功。
+ 短链接被封禁。
+ 短链接被删除。
+ 访问事件产生。
+ AI 报告生成完成。

领域事件让业务行为与后续处理解耦。

但并不是所有方法调用都需要事件。

## **11.2 领域事件与集成事件的区别**
| 对比维度 | Domain Event | Integration Event |
| --- | --- | --- |
| 使用范围 | 单个限界上下文内部 | 跨服务 |
| 主要目的 | 表达领域事实 | 通知其他服务 |
| 数据内容 | 可包含内部领域信息 | 只包含跨服务契约所需信息 |
| 传输方式 | 进程内发布即可 | RabbitMQ 或服务间契约 |
| 版本管理 | 服务内部管理 | 需要兼容性管理 |


## **11.3 本项目核心事件清单**
| 事件 | 类型 | 生产者 | 消费者 | 用途 |
| --- | --- | --- | --- | --- |
| `UserRegistered` | 领域事件 | User | 无强制消费者 | 用户注册事实 |
| `UserDisabled` | 领域事件 | User | Link / AI（经 `auth:user:status` 缓存传播） | 用户状态传播 |
| `LinkCreated` | 领域事件 | Link | 无强制消费者 | 创建事实 |
| `LinkUpdated` | 领域事件 | Link | — | 属性变更事实 |
| `LinkDisabled` | 领域事件 | Link | — | 用户禁用事实 |
| `LinkBlocked` | 领域事件 | Link | — | 管理员封禁事实 |
| `LinkDeleted` | 领域事件 | Link | — | 删除事实 |
| **`LinkChanged`** | **集成事件** | Link | Redirect | 缓存失效（经 Outbox） |
| **`LinkVisited`** | **集成事件** | Redirect | Analytics | 访问统计 |
| `AIReportGenerated` | 领域事件 | AI | 无强制消费者 | 报告完成事实 |

**V1.0 明确需要实现的两个跨服务集成事件：**

1. `LinkVisited`（拓扑：`link.event.exchange` / `link.visit` → `link.visit.queue`）
2. `LinkChanged`（拓扑：`link.cache.exchange` / `link.cache.invalidate` → `link.cache.queue`）

其他领域事件只在服务进程内发布，**不无差别投递到 RabbitMQ**。原 DDD 事件清单把 `LinkUpdated`/`LinkDisabled`/`LinkBlocked`/`LinkDeleted` 都标注为 Redirect 的消费者，与 API Design 11.2（只有需要跨服务传播的才转集成事件）冲突，现改为"领域事件内部发布，跨服务统一由 `LinkChanged` 承载"。

**`UserDisabled` 的传播方式已冻结：** 不通过 MQ 事件传播（User Service 没有 Outbox 表，且新增一张表属 C2 变更），改为 Redis 状态缓存 `auth:user:status:{userId}` + 敏感写操作 fail-closed，详见 SAD 9.7。

## **11.4 LinkCacheInvalidationEvent（集成事件类型：`LinkChanged`）**
示例（统一信封，与 API Design 11.3 / TD 8.2 一致）：

```plain
{
  "eventId": "evt-link-changed-001",
  "eventType": "LinkChanged",
  "eventVersion": 1,
  "occurredAt": "2026-12-05T10:30:00Z",
  "producer": "link-service",
  "traceId": "trace-001",
  "payload": {
    "linkId": 10001,
    "shortCode": "a8Kx92B",
    "version": 4,
    "changeType": "UPDATED"
  }
}
```

用途：

Redirect Service 根据 `payload.shortCode` 删除 `sl:link:{shortCode}` 缓存。

需要具备：

+ 消息持久化。
+ Publisher Confirm。
+ Outbox 发布。
+ 消费幂等。
+ 失败重试。
+ 死信队列。
+ 失败监控。

**命名统一：** 原 DDD 在此使用 `LINK_CACHE_INVALIDATION` 扁平结构，与 API Design 的 `LinkChanged` + 统一信封不一致，消费者无法共用同一套反序列化逻辑。现统一为 `LinkChanged`。`linkVersion` 字段改名 `version`（与 API Design 11.3 一致），事件信封中的 `eventVersion` 表示契约版本，二者不能同名混淆。

## **11.5 LinkVisitEvent（集成事件类型：`LinkVisited`）**
示例：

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
    "visitorHash": "hmac-anonymous-value",
    "ipHash": "anonymous-ip-hash",
    "referer": "https://example.com/",
    "sourceType": "REFERRAL",
    "deviceType": "MOBILE",
    "browser": "Chrome",
    "os": "Android"
  }
}
```

这里的 `visitorHash` 是统计用匿名标识，不代表登录用户 ID；`ownerUserId` 是短链接所有者，也不是访问者 ID。原 DDD 使用的 `visitorId`、`userId` 均与 DB/API 字段名不一致，已统一。

## **11.6 消息幂等原则**
RabbitMQ 采用至少一次投递。

因此：

```plain
消息投递一次
      │
      ▼
消费者处理
      │
      ▼
数据库提交
      │
      ▼
ACK 失败
      │
      ▼
消息重新投递
```

必须防止重复统计。

Analytics Service 通过 `eventId` 唯一约束保护幂等性。

**不能宣称端到端 Exactly Once。**

# **第十二章：微服务内部 DDD 分层与代码组织**
## **12.1 统一分层**
所有业务服务统一采用：

```plain
┌─────────────────────────────────────────┐
│              Interfaces                 │
│                                         │
│ Controller / DTO / VO / API             │
└────────────────────┬────────────────────┘
                     │
                     ▼
┌─────────────────────────────────────────┐
│              Application                │
│                                         │
│ ApplicationService / Command / Query    │
│ Transaction / Workflow / Event Mapping  │
└────────────────────┬────────────────────┘
                     │
                     ▼
┌─────────────────────────────────────────┐
│                Domain                   │
│                                         │
│ Aggregate / Entity / ValueObject         │
│ DomainService / Repository Port          │
│ DomainEvent / BusinessPolicy             │
└────────────────────┬────────────────────┘
                     │
                     ▼
┌─────────────────────────────────────────┐
│             Infrastructure              │
│                                         │
│ MyBatis / Redis / RabbitMQ / Feign       │
│ RepositoryImpl / External Adapter        │
│ Outbox / Model Adapter                   │
└─────────────────────────────────────────┘
```

## **12.2 Interfaces Layer**
负责：

+ HTTP 接口。
+ 请求参数接收。
+ DTO 校验。
+ DTO 到 Command/Query 的转换。
+ Application Service 调用。
+ VO 返回。
+ OpenAPI 文档。

不负责：

+ 业务规则。
+ 数据库操作。
+ 聚合状态修改。
+ 跨服务事务编排。

## **12.3 Application Layer**
负责：

+ 用例编排。
+ 事务控制。
+ 调用领域模型。
+ 调用领域服务。
+ 调用外部服务端口。
+ 发布集成事件。
+ 转换 DTO 与领域对象。
+ 处理业务流程中的权限上下文。

例如：

```plain
@Service
@RequiredArgsConstructor
public class CreateLinkApplicationService {

    private final LinkRepository linkRepository;
    private final ShortCodeGenerator shortCodeGenerator;
    private final LinkCreationPolicy linkCreationPolicy;
    private final OutboxRepository outboxRepository;

    @Transactional
    public LinkResult create(
            CreateLinkCommand command) {

        // 1. 用户身份和权限校验
        // 2. 创建参数校验
        // 3. URL 安全校验
        // 4. 风险检查协调
        // 5. 生成短码
        // 6. 创建 Link 聚合
        // 7. 保存 Link
        // 8. 写入 Outbox
        // 9. 返回结果

        return null;
    }
}
```

注意：此处是结构示意。真正的用户状态查询、风险检查和短码冲突处理需要通过明确的应用层端口实现，不能在 Domain 中直接调用远程服务。

## **12.4 Domain Layer**
负责：

+ 聚合根。
+ 实体。
+ 值对象。
+ 领域服务。
+ Repository 接口。
+ 领域事件。
+ 业务状态机。
+ 领域不变量。

Domain 不依赖：

+ Spring Web。
+ MyBatis-Plus。
+ Redis Client。
+ RabbitMQ Client。
+ OpenFeign。
+ Spring AI。

## **12.5 Infrastructure Layer**
负责：

+ MyBatis-Plus Entity。
+ Mapper。
+ Repository 实现。
+ Redis Adapter。
+ RabbitMQ Publisher/Consumer。
+ Outbox 发布器。
+ OpenFeign Client。
+ JWT 实现。
+ Spring AI 模型适配器。
+ 外部服务适配。

# **第十三章：各微服务内部工程结构**
> 包根冻结：`com.aislp.{user|link|redirect|analytics|ai}`（DDD-C24），四层包 interfaces / application / domain / infrastructure 与工程骨架、启动类 `@MapperScan` 保持一致。
>
> **范围说明**：本章只覆盖 5 个领域服务的内部工程结构；`com.aislp.gateway` 与 `backend/common/common-*`（7 个模块）以 `docs/architecture/SAD.md` 22.1 的真实目录树为准。下文出现的 `User.java`、`Email.java`、`LinkCreationPolicy.java`、`RedirectEntry.java`、`UVCalculationPolicy.java` 等为**设计示例类名**，实际实现可能合并或改名，以代码为准。
## **13.1 User Service**
```plain
user-service
└── src/main/java/com/aislp/user
    ├── interfaces
    │   ├── controller
    │   ├── dto
    │   └── vo
    │
    ├── application
    │   ├── service
    │   ├── command
    │   ├── query
    │   └── assembler
    │
    ├── domain
    │   ├── user
    │   │   ├── User.java
    │   │   ├── UserStatus.java
    │   │   ├── Email.java
    │   │   └── UserRepository.java
    │   │
    │   ├── role
    │   │   ├── Role.java
    │   │   └── RoleRepository.java
    │   │
    │   ├── permission
    │   │   ├── Permission.java
    │   │   └── PermissionRepository.java
    │   │
    │   └── authentication
    │       ├── RefreshToken.java
    │       └── PasswordHash.java
    │
    └── infrastructure
        ├── persistence
        │   ├── entity
        │   ├── mapper
        │   └── repository
        ├── security
        ├── jwt
        ├── redis
        └── config
```

## **13.2 Link Service**
```plain
link-service
└── src/main/java/com/aislp/link
    ├── interfaces
    │   ├── controller
    │   ├── dto
    │   └── vo
    │
    ├── application
    │   ├── service
    │   ├── command
    │   ├── query
    │   ├── event
    │   └── assembler
    │
    ├── domain
    │   ├── link
    │   │   ├── Link.java
    │   │   ├── LinkStatus.java
    │   │   ├── LinkRepository.java
    │   │   └── LinkDomainService.java
    │   │
    │   ├── shortcode
    │   │   ├── ShortCode.java
    │   │   └── ShortCodeGenerator.java
    │   │
    │   ├── url
    │   │   └── OriginalUrl.java
    │   │
    │   ├── tag
    │   │   ├── Tag.java
    │   │   └── TagRepository.java
    │   │
    │   └── policy
    │       ├── LinkCreationPolicy.java
    │       └── LinkExpirationPolicy.java
    │
    └── infrastructure
        ├── persistence
        ├── redis
        ├── messaging
        ├── outbox
        ├── client
        └── config
```

## **13.3 Redirect Service**
```plain
redirect-service
└── src/main/java/com/aislp/redirect
    ├── interfaces
    │   └── controller
    │
    ├── application
    │   ├── service
    │   └── event
    │
    ├── domain
    │   ├── redirect
    │   │   ├── RedirectEntry.java
    │   │   ├── RedirectDecision.java
    │   │   └── RedirectPolicy.java
    │   │
    │   └── visit
    │       └── VisitEvent.java
    │
    └── infrastructure
        ├── redis
        ├── client
        ├── messaging
        └── config
```

Redirect Service 不需要建立完整 Link Repository，因为短链接权威数据归 Link Service。

## **13.4 Analytics Service**
```plain
analytics-service
└── src/main/java/com/aislp/analytics
    ├── interfaces
    │   ├── controller
    │   ├── dto
    │   └── vo
    │
    ├── application
    │   ├── service
    │   ├── query
    │   ├── consumer
    │   └── assembler
    │
    ├── domain
    │   ├── visit
    │   │   ├── VisitEvent.java
    │   │   └── VisitEventRepository.java
    │   │
    │   ├── daily
    │   │   ├── DailyStats.java
    │   │   └── DailyStatsRepository.java
    │   │
    │   ├── source
    │   │   └── SourceStats.java
    │   │
    │   ├── device
    │   │   └── DeviceStats.java
    │   │
    │   └── policy
    │       └── UVCalculationPolicy.java
    │
    └── infrastructure
        ├── persistence
        ├── messaging
        ├── parser
        └── config
```

## **13.5 AI Service**
```plain
ai-service
└── src/main/java/com/aislp/ai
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
    │   ├── risk-assistant
    │   ├── report
    │   └── tool
    │
    ├── domain
    │   ├── conversation
    │   ├── message
    │   ├── ai-request
    │   ├── suggestion
    │   ├── report
    │   └── usage
    │
    └── infrastructure
        ├── llm
        ├── prompt
        ├── tools
        ├── persistence
        ├── client
        └── config
```

# **第十四章：核心业务用例与领域协作**
## **14.1 用户注册**
<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796439429409-70474be3-d153-4184-81e1-825b96bb1848.png)

sequenceDiagram

    participant U as 用户

    participant C as UserController

    participant A as RegisterUserService

    participant D as User Domain

    participant DB as User MySQL



    U->>C: 注册请求

    C->>A: RegisterUserCommand

    A->>A: 参数校验

    A->>DB: 检查用户名/邮箱唯一性

    A->>D: 创建 User

    D->>D: 校验用户规则

    A->>DB: 保存 User

    A->>DB: 分配 ROLE_USER

    DB-->>A: 提交成功

    A-->>C: 注册结果

    C-->>U: 注册成功

本地事务：

```plain
BEGIN

1. 创建用户
2. 分配默认角色

COMMIT
```

唯一性必须由数据库唯一索引兜底。

## **14.2 用户登录**
```plain
登录请求
    │
    ▼
校验账号格式
    │
    ▼
按用户名或邮箱查询用户
    │
    ▼
检查账号状态
    │
    ▼
校验密码哈希
    │
    ▼
生成 Access Token
    │
    ▼
生成 Refresh Token
    │
    ▼
保存 Refresh Token 状态
    │
    ▼
返回 Token
```

登录失败应使用统一错误信息，避免泄露账号是否存在。

## **14.3 短链接创建**
```plain
用户
 │
 ▼
Gateway
 │
 ▼
Link Controller
 │
 ▼
CreateLinkApplicationService
 │
 ├── 身份与权限校验
 ├── 用户配额校验
 ├── URL 值对象校验
 ├── 风险检查协调
 ├── ShortCodeGenerator
 ├── 创建 Link 聚合
 ├── 保存 Link
 ├── 保存标签关联
 └── 写入 Outbox
        │
        ▼
     MySQL
        │
        ▼
   返回短链接
```

核心不变量：

+ 短码全局唯一。
+ URL 合法。
+ 用户只能创建自己的资源。
+ 创建失败不能留下半成品。
+ 创建成功后能够被 Redirect Service 解析。

## **14.4 修改短链接**
```plain
修改请求
   │
   ▼
身份认证
   │
   ▼
查询 Link
   │
   ▼
资源归属校验
   │
   ▼
构建新的 OriginalUrl
   │
   ▼
Link 聚合执行业务修改
   │
   ▼
更新数据库
   │
   ▼
写入缓存失效 Outbox
   │
   ▼
提交事务
   │
   ▼
异步发布缓存失效事件
   │
   ▼
Redirect 删除 Redis
```

## **14.5 短链接跳转**
```plain
浏览器
  │
  ▼
Nginx
  │
  ▼
Redirect Service
  │
  ▼
Redis
  │
  ├── 命中
  │     │
  │     ▼
  │  RedirectPolicy
  │
  └── 未命中
        │
        ▼
    Link Service
        │
        ▼
      MySQL
        │
        ▼
    回填 Redis
        │
        ▼
 RedirectPolicy
        │
        ▼
    HTTP 302
        │
        ▼
   异步访问事件
        │
        ▼
    RabbitMQ
        │
        ▼
 Analytics Service
```

跳转不经过普通 Gateway 业务链路。

## **14.6 访问统计**
```plain
Redirect Service
      │
      ▼
LinkVisitEvent
      │
      ▼
RabbitMQ
      │
      ▼
Analytics Consumer
      │
      ▼
eventId 幂等检查
      │
      ▼
访问事件入库
      │
      ▼
PV 聚合
      │
      ▼
UV 去重
      │
      ▼
来源统计
      │
      ▼
设备统计
      │
      ▼
提交事务
      │
      ▼
ACK
```

## **14.7 AI 智能创建**
```plain
用户自然语言
      │
      ▼
AI Service
      │
      ▼
LLM
      │
      ▼
结构化参数提取
      │
      ▼
JSON Schema 校验
      │
      ▼
LinkCreationSuggestion
      │
      ▼
前端展示建议卡片
      │
      ▼
用户修改和确认
      │
      ▼
AI Service
      │
      ▼
Link Service
      │
      ▼
重新执行业务校验
      │
      ▼
创建 Link 聚合
      │
      ▼
返回真实创建结果
```

## **14.8 AI 统计分析**
```plain
用户自然语言
      │
      ▼
AI Service
      │
      ▼
LLM 识别统计意图
      │
      ▼
选择白名单工具
      │
      ▼
参数 Schema 校验
      │
      ▼
Analytics Service
      │
      ▼
用户权限校验
      │
      ▼
查询真实聚合统计
      │
      ▼
返回真实数据
      │
      ▼
LLM 总结与分析
      │
      ▼
区分事实与推测
      │
      ▼
返回自然语言报告
```

AI 只能对真实统计数据进行解释和分析，不能自行生成统计数字。

# **第十五章：数据所有权、数据库模型与领域模型映射**
## **15.1 数据所有权总表**
SRS 和 SAD 都明确要求：

**每个业务服务只能维护自己的业务数据，禁止跨服务直接访问对方数据库。**

最终数据归属如下：

| 数据库 | 所属服务 | 核心数据 |
| --- | --- | --- |
| shortlink_user | User Service | 用户、角色、权限、用户角色、角色权限、认证状态 |
| shortlink_link | Link Service | 短链接、标签、标签关系、短链接操作审计、Outbox |
| shortlink_analytics | Analytics Service | 访问事件、每日统计、来源统计、设备统计 |
| shortlink_ai | AI Service | AI 会话、消息、调用记录、报告、AI 使用量 |
| Redis | 共享基础设施，按服务访问边界使用 | 短链接缓存、Token 状态等 |


Redirect Service 不单独持有短链接核心业务数据库。

## **15.2 数据库与聚合映射**
| 数据表（物理表名） | 所属库 | 所属服务 | 对应领域模型 | 说明 |
| --- | --- | --- | --- | --- |
| `sys_user` | shortlink_user | User | User | 用户聚合 |
| `sys_role` | shortlink_user | User | Role | 角色聚合 |
| `sys_user_role` | shortlink_user | User | User-Role 关系 | RBAC 关系 |
| `sys_permission` | shortlink_user | User | Permission | 权限聚合 |
| `sys_role_permission` | shortlink_user | User | Role-Permission 关系 | RBAC 关系 |
| `sys_refresh_token` | shortlink_user | User | RefreshToken | 认证状态 |
| `sys_audit_log` | shortlink_user | User | Authentication Audit | 认证安全审计 |
| `sl_link` | shortlink_link | Link | Link | 短链接聚合 |
| `sl_link_tag` | shortlink_link | Link | Tag | 标签聚合 |
| `sl_link_tag_relation` | shortlink_link | Link | Link-Tag 关系 | 标签关联 |
| `sl_risk_record` | shortlink_link | Link | RiskRecord | **风险记录聚合** |
| `sl_link_audit_log` | shortlink_link | Link | OperationLog | 短链接操作审计 |
| `sl_outbox_event` | shortlink_link | Link | Outbox | 基础设施事件表 |
| `sl_visit_event` | shortlink_analytics | Analytics | VisitEvent | 访问事件 |
| `sl_visit_pv_daily` | shortlink_analytics | Analytics | DailyStats | 每日 PV |
| `sl_visit_uv_daily` | shortlink_analytics | Analytics | VisitorIdentity | 每日 UV 去重 |
| `sl_visit_source_daily` | shortlink_analytics | Analytics | SourceStats | 来源统计 |
| `sl_visit_device_daily` | shortlink_analytics | Analytics | DeviceStats | 设备统计 |
| `ai_conversation` | shortlink_ai | AI | Conversation | 会话聚合 |
| `ai_message` | shortlink_ai | AI | Message | 会话内部实体 |
| `ai_request_log` | shortlink_ai | AI | AI Call Log | 请求级调用记录 |
| `ai_token_usage` | shortlink_ai | AI | TokenUsage | 调用级 Token 用量 |
| `ai_report` | shortlink_ai | AI | AIReport | 报告聚合 |

共 **23 张**表（7 + 6 + 5 + 5），与 DB Design 21.1 完全一致。

说明：

1. 原 DDD 使用 `user`/`role`/`short_link`/`visit_event`/`link_daily_stats`/`ai_call_log`/`risk_record`/`operation_log` 等逻辑名，与 DB Design 的物理表名 `sys_*`/`sl_*`/`ai_*` 不一致，会导致 ORM 映射与 Flyway 脚本对不上。现全部改为物理表名。
2. `risk_record` → `sl_risk_record`，归属 **Link Service**，不再"待统一"。
3. `operation_log` → 拆为 `sys_audit_log` + `sl_link_audit_log` + `ai_request_log`，**不存在跨服务共享的 `operation_log` 表**（与 SRS 10.16、DB 6.4 一致）。
4. `outbox_event` → `sl_outbox_event`；不存在 `sys_outbox_event`。
5. `ai_call_log` → 拆为 `ai_request_log`（请求级）+ `ai_token_usage`（调用级），解决"一请求多次模型调用"的粒度冲突。
6. `link_daily_stats` → 拆为 `sl_visit_pv_daily` + `sl_visit_uv_daily`。

## **15.3 数据库关系边界**
允许：

```plain
Link Service
     │
     ▼
shortlink_link
```

允许：

```plain
Analytics Service
       │
       ▼
shortlink_analytics
```

禁止：

```plain
Analytics Service
       │
       ▼
直接 JOIN
       │
       ▼
shortlink_link.sl_link
```

如果 Analytics 需要短链接名称、短码等信息，应通过 Link Service 对外接口或明确的数据投影获取。

## **15.4 数据模型与领域模型不是一回事**
例如：

`sl_link` 是数据库表。

`Link` 是领域聚合根。

两者不能简单画等号。

数据库表负责存储：

+ 字段。
+ 索引。
+ 约束。
+ 持久化状态。

领域聚合负责：

+ 业务行为。
+ 状态转换。
+ 不变量。
+ 业务规则。

一个聚合可能映射多张表；一个查询模型也可能组合多张表。

# **第十六章：事务边界与一致性设计**
## **16.1 事务设计总原则**
本项目采用：

**服务内本地事务 + Outbox + RabbitMQ 异步事件 + 消费幂等。**

不引入 Seata。

原因：

+ 当前没有必须跨多个微服务同步提交的核心业务事务。
+ 服务边界清晰。
+ 统计和缓存通知可以异步化。
+ 减少分布式事务基础设施和维护成本。

## **16.2 各服务事务边界**
| 业务场景 | 事务所属服务 | 事务内容 |
| --- | --- | --- |
| 用户注册 | User | 用户创建、默认角色分配 |
| 用户资料修改 | User | 用户资料更新 |
| Token 刷新 | User | Refresh Token 轮换 |
| 短链接创建 | Link | Link、标签关系、必要审计、Outbox |
| 短链接修改 | Link | Link 更新、Outbox |
| 短链接删除 | Link | 逻辑删除、Outbox |
| 短链接封禁 | Link | 状态更新、Outbox |
| 访问事件消费 | Analytics | 事件入库、PV/UV、聚合更新 |
| AI 会话保存 | AI | Conversation、Message |
| AI 调用记录 | AI | AI Call Log |
| AI 报告保存 | AI | AIReport |


## **16.3 为什么不能跨服务事务？**
错误方式：

```plain
Link Service
      │
      ▼
BEGIN
      │
      ├── 更新 Link MySQL
      │
      ├── 更新 Redirect Redis
      │
      ├── 更新 Analytics MySQL
      │
      └── 更新 AI MySQL
      │
      ▼
COMMIT
```

这种做法会使一个业务操作依赖多个服务和多个存储系统。

可能出现：

+ 某个服务超时。
+ 数据库提交成功但 Redis 失败。
+ MQ 不可用。
+ 外部模型调用超时。
+ 分布式锁和事务协调复杂化。

正确方式：

```plain
Link Service 本地事务
        │
        ├── 更新 short_link
        │
        └── 写入 Outbox
        │
        ▼
      COMMIT
        │
        ▼
   Outbox 发布器
        │
        ▼
     RabbitMQ
        │
        ▼
 Redirect Service
        │
        ▼
   删除 Redis 缓存
```

## **16.4 Outbox 机制**
Outbox 用于解决：

**业务数据库事务已经提交，但消息还没有成功发布的问题。**

### **16.4.1 Outbox 数据模型**
建议字段：

| 字段 | 说明 |
| --- | --- |
| id | 主键 |
| event_id | 事件唯一 ID |
| aggregate_type | 聚合类型 |
| aggregate_id | 聚合 ID |
| event_type | 事件类型 |
| payload | 事件内容 |
| status | 发布状态 |
| retry_count | 重试次数 |
| created_at | 创建时间 |
| published_at | 发布成功时间 |


### **16.4.2 发布流程**
```plain
业务本地事务
      │
      ├── 更新业务数据
      │
      └── 插入 Outbox
      │
      ▼
事务提交
      │
      ▼
Outbox Publisher
      │
      ▼
RabbitMQ Publisher Confirm
      │
      ├── 成功
      │      │
      │      ▼
      │   标记 PUBLISHED
      │
      └── 失败
             │
             ▼
          有限重试
             │
             ▼
          记录异常
```

Outbox 发布任务可以由 Link Service 内部的 Spring 定时任务承担，不新增调度微服务。

### **16.4.3 消费幂等**
RabbitMQ 消息可能重复投递。

Redirect Service 消费缓存失效事件时，可以使用：

+ 幂等删除 Redis Key。
+ eventId 去重（如业务处理确实需要）。
+ 事件版本控制，避免旧事件覆盖新状态。

Analytics Service 消费访问事件时，必须通过数据库唯一约束保证 eventId 不重复累计。

## **16.5 一致性分类**
| 数据 | 一致性要求 | 实现方式 |
| --- | --- | --- |
| 用户信息 | User 本地事务一致 | MySQL |
| 短链接业务状态 | Link 本地事务一致 | MySQL |
| 短码唯一性 | 强约束 | MySQL 唯一索引 |
| Redis 缓存 | 最终一致 | Cache Aside + Outbox |
| 访问统计 | 最终一致 | RabbitMQ + 幂等 |
| AI 报告 | 以真实统计数据为依据 | Analytics 查询 + AI 生成 |
| AI Token 记录 | AI 服务本地持久化 | MySQL |


# **第十七章：权限模型与领域安全设计**
## **17.1 权限校验的三层职责**
本项目的权限校验不能全部依赖 Gateway。

```plain
客户端请求
     │
     ▼
Gateway
     │
     ├── JWT 验证
     ├── 基础权限前置校验
     └── 注入可信身份上下文
     │
     ▼
业务服务
     │
     ├── 角色权限校验
     ├── 用户状态校验
     └── 资源归属校验
     │
     ▼
Domain
     │
     └── 业务状态和操作规则校验
```

### **第一层：Gateway 身份认证**
负责：

+ JWT 签名校验。
+ Token 有效期校验。
+ Token 发行者校验。
+ 提取用户身份。
+ 删除客户端伪造身份头。
+ 传递可信身份上下文。

### **第二层：Application 权限校验**
负责：

+ 当前用户是否具备对应权限。
+ 是否允许访问指定资源。
+ 是否允许执行管理员操作。
+ 用户状态是否允许操作。

### **第三层：Domain 业务规则校验**
负责：

+ 已删除链接不能正常修改。
+ 已过期链接不能直接启用。
+ 被封禁链接不能由普通用户解除封禁。
+ 不允许非法状态转换。

## **17.2 用户数据归属**
普通用户只能操作自己的短链接。

例如：

```plain
用户 A
  │
  ▼
GET /api/v1/links/1002
  │
  ▼
Link Service
  │
  ▼
查询 Link
  │
  ▼
比较 link.userId 与当前 userId
  │
  ├── 相同：允许
  │
  └── 不同：403
```

不能使用客户端提交的 userId 作为资源权限判断依据。

## **17.3 AI 工具的权限隔离**
AI 工具调用必须：

1. 获取当前可信用户身份。
2. 校验用户状态。
3. 校验工具权限。
4. 对工具参数进行 Schema 校验。
5. 调用业务服务。
6. 业务服务再次进行资源归属校验。
7. 记录工具执行日志。

AI 不可以通过模型输出的 `userId` 修改当前身份。

## **17.4 用户禁用的状态传播**
SRS 要求用户禁用后：

+ 禁止登录。
+ 禁止创建短链接。
+ 禁止使用 AI。
+ 历史短链接按平台安全策略处理。
+ 不自动删除历史统计。

User Service 是用户状态权威服务。

但是 SAD 没有完整冻结用户禁用状态传播机制。因此，在实现前需要明确：

+ Access Token 是否允许在有效期内继续使用。
+ Gateway 是否需要短期缓存用户状态。
+ UserDisabled 是否需要发布集成事件。
+ Link Service 和 AI Service 如何感知用户被禁用。
+ 已创建短链接是否需要被同步禁用。

不能将用户禁用与短链接禁用直接等同。

用户账号状态和短链接状态属于两个不同的领域。

# **第十八章：领域异常与错误处理**
## **18.1 异常分类**
| 异常类别 | 示例 | 对应结果 |
| --- | --- | --- |
| 参数异常 | URL 不合法 | 400 |
| 身份异常 | Token 无效 | 401 |
| 权限异常 | 无权操作资源 | 403 |
| 资源不存在 | 短码不存在 | 404 |
| 资源冲突 | 短码重复 | 409 |
| 链接过期 | 链接已过期 | 410 |
| 频率限制 | 请求过多 | 429 |
| 服务异常 | 服务不可用 | 503 |
| AI 异常 | 模型超时 | AI 专用错误码 |
| MQ 异常 | 消息处理失败 | 重试与死信 |


## **18.2 Domain Exception**
领域异常表达业务规则被违反。

例如：

```plain
public class DomainException
        extends RuntimeException {

    private final String errorCode;

    public DomainException(
            String errorCode,
            String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
```

典型领域错误：

```plain
USER_DISABLED
USER_NOT_ALLOWED
LINK_NOT_FOUND
LINK_ALREADY_DELETED
LINK_EXPIRED
LINK_DISABLED
LINK_BLOCKED
SHORT_CODE_INVALID
SHORT_CODE_CONFLICT
URL_SCHEME_NOT_ALLOWED
URL_INVALID
AI_SUGGESTION_NOT_CONFIRMED
```

这些错误码只是领域语义建议，最终应由统一 API 错误码规范进行冻结。

## **18.3 不要混淆领域异常与技术异常**
| 异常 | 类型 |
| --- | --- |
| 短码重复 | 领域/业务冲突 |
| 链接过期 | 领域异常 |
| 用户无权访问 | 权限异常 |
| MySQL 连接失败 | 技术异常 |
| Redis 超时 | 技术异常 |
| RabbitMQ 发布失败 | 技术异常 |
| 模型 API 超时 | 外部依赖异常 |
| JSON Schema 校验失败 | 输入/契约校验异常 |


领域层不应该感知具体数据库连接异常、Redis 超时或 Feign 异常。

# **第十九章：DDD 与 SAD 技术架构的对应关系**
## **19.1 技术组件与领域职责映射**
| 技术组件 | 所在层 | 领域职责 |
| --- | --- | --- |
| Spring Boot | 服务运行层 | 承载各业务上下文 |
| Spring Cloud Gateway | 接入层 | API 路由和认证 |
| Spring Security | 安全基础设施 | 身份和权限基础能力 |
| JWT | 身份凭证 | 用户身份传递 |
| MyBatis-Plus | Infrastructure | 持久化实现 |
| MySQL | 数据基础设施 | 业务数据持久化 |
| Redis | Infrastructure | 缓存和认证辅助状态 |
| RabbitMQ | Integration | 集成事件传递 |
| Nacos | 服务治理 | 服务注册与配置 |
| OpenFeign | Integration | 同步业务服务调用 |
| Resilience4j | 技术治理 | 超时、熔断和隔离 |
| Spring AI | AI Infrastructure | LLM 接入和 Tool Calling |
| Prometheus | 可观测性 | 指标采集 |
| Grafana | 可观测性 | 指标展示 |
| OpenTelemetry | 可观测性 | Trace 传播 |


## **19.2 不能把技术组件当成领域模型**
错误：

```plain
Redis Aggregate
RabbitMQ Aggregate
MySQL Domain
Feign Entity
```

正确：

```plain
领域模型
   │
   ▼
Repository Port / Gateway Port
   │
   ▼
Infrastructure Adapter
   │
   ├── MyBatis
   ├── Redis
   ├── RabbitMQ
   ├── Feign
   └── Spring AI
```

技术组件是领域能力的实现载体，不是业务领域本身。

## **19.3 技术选型保持 SAD 不变**
| 类别 | 固定选型 |
| --- | --- |
| Java | JDK 21 |
| 后端框架 | Spring Boot |
| 微服务体系 | Spring Cloud Alibaba |
| Gateway | Spring Cloud Gateway |
| 服务注册配置 | Nacos |
| 服务调用 | OpenFeign |
| 熔断 | Spring Cloud CircuitBreaker / Resilience4j |
| ORM | MyBatis-Plus |
| 数据库 | MySQL 8.x |
| 缓存 | Redis |
| 消息队列 | RabbitMQ |
| AI | Spring AI |
| 前端 | Vue 3 + TypeScript |
| UI | Element Plus |
| 图表 | ECharts |
| 部署 | Docker Compose |
| 监控 | Prometheus + Grafana |
| 链路追踪 | Micrometer Tracing + OpenTelemetry |


不引入：

+ Seata。
+ Kafka。
+ Elasticsearch。
+ Milvus。
+ Kubernetes。
+ Service Mesh。
+ 独立风控微服务。
+ 独立报告微服务。

# **第二十章：需求追踪矩阵（SRS → SAD → DDD）**
本章用于检查三个文档之间是否一致。

| SRS 需求 | SAD 架构实现 | DDD 领域实现 | 服务 |
| --- | --- | --- | --- |
| FR-USER-001 用户注册 | User Service | User Aggregate | User |
| FR-USER-002 用户登录 | Spring Security + JWT | User、RefreshToken | User |
| FR-USER-003 用户信息管理 | User API | User Aggregate | User |
| FR-USER-004 RBAC | 用户、角色、权限模型 | User、Role、Permission | User |
| FR-LINK-001 创建短链接 | Link Application | Link Aggregate | Link |
| 随机短码 | SecureRandom + Base62 | ShortCode + Generator | Link |
| 自定义短码 | 唯一索引 | ShortCode | Link |
| URL 校验 | Link Service | OriginalUrl | Link |
| 链接状态 | Link Service | LinkStatus | Link |
| 修改短链接 | Link Application | Link.change | Link |
| 删除短链接 | 软删除 | Link.delete | Link |
| 启用/禁用 | Link Application | Link 状态行为 | Link |
| 管理员封禁 | Link Application + Outbox | Link.block | Link |
| 短链接跳转 | Redis + 302 | RedirectPolicy | Redirect |
| 缓存失效 | Outbox + RabbitMQ | Link 状态事件 | Link/Redirect |
| 访问事件 | RabbitMQ | VisitEvent | Redirect/Analytics |
| PV 统计 | Analytics Service | DailyStats | Analytics |
| UV 统计 | 匿名标识去重 | UVCalculationPolicy | Analytics |
| 来源分析 | 统计聚合 | SourceStats | Analytics |
| 设备分析 | 统计聚合 | DeviceStats | Analytics |
| AI 多轮会话 | Spring AI | Conversation、Message | AI |
| AI 智能创建 | Tool Calling + 用户确认 | LinkCreationSuggestion | AI/Link |
| AI 统计查询 | Tool Calling | AnalyticsQueryIntent | AI/Analytics |
| AI 运营报告 | 统计查询 + LLM 总结 | AIReport | AI |
| AI 风险辅助 | 规则 + LLM | RiskAssessment | AI/Link |
| AI Token 统计 | 调用日志 | TokenUsage | AI |
| 用户资源隔离 | JWT + 资源归属校验 | Application Policy | 对应服务 |
| 审计日志 | 操作审计 | OperationLog | 需统一归属 |
| Docker 部署 | Compose | 不涉及领域模型 | Infrastructure |


## **20.1 需求覆盖判断**
核心领域已覆盖

当前 DDD 已覆盖 SRS 中的核心业务模型：

+ 用户与 RBAC。
+ 短链接全生命周期。
+ 短码与 URL。
+ 跳转。
+ 访问事件。
+ PV/UV。
+ 来源与设备统计。
+ AI 会话。
+ AI 智能创建。
+ AI 统计查询。
+ AI 报告。
+ AI 风险辅助。

但“覆盖领域模型”不等于“数据库和接口已经最终冻结”。

风险数据归属、审计数据归属、用户禁用状态传播、UV 口径等仍需要在详细设计前统一。

# **第二十一章：SRS 与 SAD 一致性审查及待冻结事项（已全部关闭）**

> **本章状态：已关闭（CLOSED）· 2026-12-05**
>
> 本章记录的是 DDD 设计阶段发现的 8 项跨文档不一致。**六文档交叉校验已完成，以下事项全部给出冻结结论**，各小节保留原始问题描述（作为决策依据留痕），并在小节末尾标注冻结结论。进入编码阶段时，以"冻结结论"为准，不再以"待确认"为准。

这一章非常重要。

严格依据两个基线文档进行 DDD 设计时，不能把文档中尚未明确的内容擅自解释成已经确定的业务规则。

以下是本次检查发现的需要继续统一的事项。

## **21.1 短码长度存在需求与架构细化差异**
| 来源 | 描述 |
| --- | --- |
| SRS 7.2.1 | 自动短码初始建议 7～8 位 |
| SAD 4.3.4 | 最终采用 7 位 Base62 |
| 本 DDD | 自动生成短码按 SAD 的 7 位 Base62 实现 |


处理原则：

+ 自动生成短码以 SAD 的 7 位作为 V1.0 架构实现基线。
+ 自定义短码规则已冻结（见下）。
+ 如果希望自动短码支持 7～8 位，需要修改 SAD 的 ADR-003 和相关实现约束。

不能在代码中一部分使用 7 位，另一部分默认 8 位。

**冻结结论（21.1）：** 自动短码固定 7 位 Base62；自定义短码 4–16 位 Base62、首字符必须为字母或数字、大小写敏感、禁用系统保留字（`api`/`admin`/`internal`/`health`/`actuator`/`static`/`assets`/`login`/`register`/`favicon.ico` 及以 `api`、`internal` 开头的值）。SRS 7.2.1 已同步删除"7～8 位"的表述，DB 19.3 DB-001、API-001、TD-BL-004 全部关闭。

## **21.2 分组需求与数据模型不完全一致**
SRS 中：

+ 创建短链接支持 `groupName`。
+ 列表支持分组筛选。

但核心数据模型没有独立分组表。

因此本 DDD 暂时将 `groupName` 作为 Link 的普通属性，不建立 Group 聚合。

如果未来需要：

+ 分组创建。
+ 分组修改。
+ 分组删除。
+ 分组成员管理。
+ 分组级权限。

则需要提交需求变更，而不是直接在 V1.0 中增加完整分组领域。

## **21.3 风险记录的权威数据归属不明确**
这是目前最需要统一的地方之一。

SRS 定义了：

+ 风险记录表（现为 `sl_risk_record`）。
+ AI URL 风险识别。
+ 管理员风险列表。
+ 管理员风险复核。

SAD 中：

+ AI 风险辅助识别归 AI Service。
+ 管理员风险接口路由到 Analytics Service。
+ 架构追踪矩阵写为 Link / Analytics。
+ Link Service 负责短链接业务状态。

这几项描述没有完全形成唯一的数据所有权定义。

### **建议的统一方案**
推荐方案

将 `RiskRecord` 的权威数据归属放在 Link Service。

原因：

1. 风险记录直接关联短链接。
2. 风险结果可能影响短链接是否允许创建。
3. 高风险链接最终由 Link Service 拒绝创建或改变链接状态。
4. Link Service 是短链接业务的权威服务。
5. 不应让 Analytics Service 成为短链接风险状态的权威来源。

建议职责：

| 能力 | 所属服务 |
| --- | --- |
| URL 风险规则协调 | Link |
| AI 风险辅助判断 | AI |
| 最终创建决策 | Link |
| RiskRecord 持久化 | Link |
| 短链接封禁状态 | Link |
| 风险记录查询 | Link |
| 管理员风险复核 | Link |
| 审计 | 按统一审计方案 |


相应地，SAD 中：

```plain
/admin/risks/**
```

的 Gateway 路由应调整为 Link Service，而不是 Analytics Service。

这属于 SAD 的接口路由修订，不是增加新微服务。

**冻结结论（21.3）：已在 SAD 修订中关闭。** SAD 4.1.4 的 `/api/v1/admin/risks/**` 路由已由 Analytics Service 改为 **Link Service**，4.3.8 数据所有权已补入 `sl_risk_record`，21.1 需求追踪矩阵已改为归 Link。DB Design 19.3 的 DB-008/DB-009、API Design 的 API-015、TD 的 TD-BL-001 全部关闭。**风险记录权威归属 = Link Service，无残留分歧。**

## **21.4 AI 风险识别与目标 URL 抓取的边界**
SRS 要求 AI URL 风险辅助识别。

SAD 明确不主动访问目标网站，避免引入 SSRF 风险。

两者并不冲突。

可以采用：

```plain
URL 字符串
   │
   ▼
格式和协议检查
   │
   ▼
域名规则检查
   │
   ▼
风险规则分析
   │
   ▼
AI 分析 URL 字符串
   │
   ▼
RiskAssessment
   │
   ▼
Link Service 最终决策
```

不包含：

+ HTTP 抓取。
+ 网页截图。
+ 网页内容解析。
+ 自动跟随目标网站重定向。
+ 外部网页爬取。

如果未来需要这些能力，必须单独进行需求变更和 SSRF 安全设计。

## **21.5 审计日志的数据归属需要统一**
SRS 定义了统一的 `operation_log`，SAD 又要求重要操作具备审计能力。

但目前没有完全冻结：

+ 是否由各业务服务独立记录本地审计。
+ 是否由某个现有服务集中保存审计记录。
+ RabbitMQ 的 `shortlink.audit` 是否作为统一审计事件。
+ 审计查询接口由哪个服务负责。

本项目不应为了审计而增加 Audit Service。

建议：

1. 业务事实首先由对应服务记录。
2. Link 操作审计归 Link Service。
3. 用户认证审计归 User Service。
4. AI 工具调用审计归 AI Service。
5. 如果需要统一审计查询，可以通过事件投影形成查询模型，但必须明确该查询模型的权威边界。

如果选择集中查询，必须修改 SAD，明确由哪个现有服务承担查询投影和 API。

**冻结结论（21.5）：** 审计按上述 1–4 分散落地，物理表为 `sys_audit_log`（User）、`sl_link_audit_log`（Link）、`ai_request_log` + `ai_message`（AI）。**不通过 MQ 汇聚、不建 `audit.queue`、不建 Audit Service。** 统一审计查询 `GET /api/v1/admin/audit-logs` 由 **Gateway 侧聚合读模型**并发调用三域查询接口后合并分页，禁止跨库 JOIN。DB-010 关闭。

## **21.6 UV 统计口径仍需冻结**
当前基线：

+ SRS：匿名访客标识。
+ SAD：HMAC 匿名标识，建议每日去重。
+ DDD：VisitorId + UVCalculationPolicy。

仍需确认：

| 问题 | 需要明确的内容 |
| --- | --- |
| 访客标识 | IP、UA 或其他组合方式 |
| HMAC | 密钥管理和轮换策略 |
| 统计周期 | 自然日还是其他周期 |
| 去重维度 | 每个短链接、每个用户还是全平台 |
| 隐私保留 | 原始 IP 是否完全不存储 |
| 跨日访问 | 是否重新计为 UV |


当前不能把 UV 说成真实自然人数。

**冻结结论（21.6）：**

| 问题 | 冻结答案 |
| --- | --- |
| 访客标识 | `HMAC-SHA256(daily_secret, IP + "\|" + 原始 User-Agent)`，输入仅参与计算不落库 |
| 密钥管理 | `daily_secret` 每日轮换，环境变量 / KMS 注入，禁止入库入 Git |
| 统计周期 | 自然日（`stat_date` 按 UTC+08:00 计算） |
| 去重维度 | `(link_id, stat_date, visitor_hash)`，短链接维度 |
| 隐私保留 | 原始 IP 与原始 UA 均不落库，只保留 `ip_hash` / `visitor_hash` / 解析后分类 |
| 跨日访问 | 重新计数（次日同一访客计为 1 UV） |
| 来源 UV | 首次来源归因 |

DB-004/005/006、API-007/008、TD-BL-005 全部关闭。

## **21.7 用户禁用后的状态传播仍需冻结**
SRS 要求用户被禁用后不能使用 AI 和创建短链接。

SAD 采用短 Access Token + Refresh Token 轮换，但没有完全明确即时禁用机制。

需要确定：

+ 用户禁用是否立即使所有 Access Token 失效。
+ Gateway 是否使用短期用户状态缓存。
+ 是否通过 UserDisabled 事件通知 Link 和 AI。
+ 用户禁用后已有短链接如何处理。

在规则冻结之前，不应在多个服务中各自实现不同的用户状态判断策略。

**冻结结论（21.7）：** 采用 **Redis 状态缓存 + 敏感写操作强校验**，详见 SAD 9.7。

| 问题 | 冻结答案 |
| --- | --- |
| Access Token 是否立即失效 | **否**。不引入 Token 黑名单，Access Token 自然过期（30 分钟） |
| 状态缓存 | `auth:user:status:{userId}`，User Service 唯一写入，TTL 与 Access Token 有效期对齐 |
| 是否用 UserDisabled 事件通知 | **否**。User Service 不引入 Outbox，避免新增 `sys_outbox_event` 表 |
| Link / AI 如何感知 | 读 Redis；未命中则调 `GET /internal/v1/users/{userId}/status` 回源，回源结果缓存 60 秒 |
| 敏感写操作行为 | 状态为 `DISABLED` 立即拒绝；User 接口不可用时 **fail-closed（503）** |
| 已有短链接如何处理 | **不自动删除、不禁用**，历史统计保留；跳转链路不校验用户状态（保持跳转零额外依赖） |
| 禁用时的连带动作 | 撤销该用户全部 Refresh Token；写状态缓存 |

DB-007、API-005、TD-BL-003 全部关闭。**该方案的能力边界（不承诺 30 分钟内全域零延迟吊销）已写入 SAD 9.7，必须作为验收口径的一部分。**

## **21.8 其他需要冻结的事项（已关闭）**
| 事项 | 冻结结论 |
| --- | --- |
| 删除后恢复 | **不支持恢复**。`DELETED` 为终态，V1.0 不提供恢复接口，短码不重新分配（DB-002、API-006 关闭） |
| 封禁解除 | `unblock` 时：若 `expire_at` 为空或未到期 → `ACTIVE`；若已到期 → `EXPIRED`。固定为确定性规则，不假设"一律恢复 ACTIVE"（DB-003 关闭） |
| 自定义短码长度 | 4–16 位 Base62、首字符字母或数字、大小写敏感、保留字清单（见 SRS 7.2.1） |
| 风险等级 | `LOW / MEDIUM / HIGH`；`UNKNOWN`（无法判定）由规则层映射为 `MEDIUM` 并标记待人工复核 |
| 中风险处理 | **创建成功但标记 `review_status=PENDING`**，进入管理员复核队列；不阻塞用户创建 |
| 访问事件投递 | 有界队列 + 有限线程 + 超时；队列满时丢弃并计数（`event_publish_failure_total`），不阻塞 302（TD-BL-009 关闭） |
| 封禁生效时效 | 最终一致，P95 ≤ 10s；**不承诺**零延迟全域生效（见 SAD 19.2） |
| AI 报告 | 同步生成，`status` 为 `GENERATING/SUCCESS/FAILED`；`report_type` 枚举 `DAILY/WEEKLY/MONTHLY/CUSTOM`；失败不留空报告 |
| 数据保留 | 配置化（`app.retention.*`），V1.0 不硬编码天数（DB-011 关闭） |
| Spring 组件版本 | Spring Boot 3.5.10 / Spring Cloud 2025.0.0 / Spring Cloud Alibaba 2025.0.0.0 / Spring AI 1.1.0，`pom.xml` 统一管理（D-01 版本锁定） |

## **21.9 本版修订记录（交叉校验修正）**

| 编号 | 修正位置 | 原内容 | 修正后 | 依据 |
| --- | --- | --- | --- | --- |
| DDD-C01 | 文档头 / 1.1 | 版本 V1.0.0 | V1.0.0-FROZEN + 冻结声明 | 六文档统一版本 |
| DDD-C02 | 4.1 实体表 | `RiskRecord` 归属"待明确" | → Link Management | SAD 4.1.4 修订、DB 6.1 |
| DDD-C03 | 6.12 数据所有权 | `short_link` 等逻辑表名；风险归属待定 | 物理表名 + `sl_risk_record` 归 Link | DB 2.2 |
| DDD-C04 | 7.7 访问事件 | 扁平结构、`LINK_VISIT`、`userId`、`userAgent` | 统一信封、`LinkVisited`、`ownerUserId`、`visitorHash`、去 UA | API 11.4、SAD 4.5.3 |
| DDD-C05 | 8.1 统计模型 | `shortLinkId`、DailyStats 含 `uv`、缺 VisitorIdentity | `linkId`、移除冗余 `uv`、补 VisitorIdentity/SourceDomain/Browser/OS | DB 8.3–8.6 |
| DDD-C06 | 11.3 事件清单 | 领域事件直接投递 MQ | 区分领域事件与集成事件，跨服务仅 `LinkChanged`/`LinkVisited` | API 11.2 |
| DDD-C07 | 11.4 | `LINK_CACHE_INVALIDATION`、`linkVersion` | `LinkChanged`、`version`、统一信封 | API 11.3 |
| DDD-C08 | 11.5 | `visitorId`、`userId` | `visitorHash`、`ownerUserId` | DB 8.2.2 |
| DDD-C09 | 15.2 表映射 | 22 张逻辑表名，`operation_log`、`ai_call_log`、`risk_record` 待定 | 23 张物理表名，审计三分、Token 拆分、风险归 Link | DB 21.1 |
| DDD-C10 | 15.3 / 15.4 | `short_link` | `sl_link` | DB 5.2 |
| DDD-C11 | 21 全章 | 8 项"待冻结" | 全部给出冻结结论并标注关闭状态 | 本轮校验成果 |
| DDD-C12 | 9.5 建议状态 | 7 状态（DRAFT/CONFIRMED/SUBMITTED…） | 收敛为 `PENDING_CONFIRMATION / PROCESSING / COMPLETED / FAILED / REJECTED / EXPIRED`，与 API 9.6、TD 11.5 对齐 | API 9.6 |
| DDD-C13 | 9.5 状态图 | 状态图仍画 `DRAFT → CONFIRMED → SUBMITTED`，与同节收敛说明自相矛盾 | 重写为 6 状态图，补一次性消费 CAS 说明 | 本文 9.5 表格 |
| DDD-C14 | 9.9 工具表 | `createLinkDraft` 写"不落库" | 改为"持久化到 `ai_message` 并返回 `suggestionId`，不写 Link 数据" | SAD 8.4 |
| DDD-C15 | 5.8 领域事件 | 注"SAD 尚未冻结用户状态传播机制" | 改为 5 事件是否发布集成事件的冻结表；禁用走状态缓存 | SAD 9.7、本文 21.7 |
| DDD-C16 | 8.4 UV | "HMAC 规则与统计周期仍需产品确认" | 冻结 `HMAC(daily_secret, ip\|UA)`、UTC+08:00、跨日重计、首次来源归因 | SRS 7.4.3、DB 8.4.5 |
| DDD-C17 | 8.9 / 8.11 | 事务伪代码与数据所有权仍用 `visit_event`/`link_daily_stats` 等旧名，且含"更新 uv"一步 | 改为 5 张 `sl_visit_*` 物理表；UV 仅靠去重表推导，不维护冗余计数 | DB 8.x |
| DDD-C18 | 10 聚合表 | `DailyStats` 含 `UV`；`VisitEvent` 用 `VisitorId` | 拆出 `VisitorIdentity`；`DailyStats` 只含 PV；字段改 `VisitorHash` | DB 8.3–8.4 |
| DDD-C19 | 7.3 RedirectEntry | `userId` | `ownerUserId` | DB 5.2.1、API 7.2 |
| DDD-C20 | 24.3 | 标题"下一阶段应该做什么？"并建议"先输出 DB Design" | 改写为"下游文档完成情况与交付衔接"，逐项映射 DB/API/TD 落地位置 | 六文档实际状态 |
| DDD-C21 | 9.9 工具表 | `createLinkDraft` 注"不落库" | 改为"持久化到 `ai_message` 并返回 `suggestionId`，不写 Link 数据" | SAD 8.4 |
| DDD-C22 | 6.5.2 状态机 | 保留 `BLOCKED → DISABLED` 转换 | 删除该转换，解封只到 `ACTIVE` 或 `EXPIRED` | SRS 7.2.6、DB 5.2.3 |
| DDD-C23 | **21.8 其他需要冻结的事项** | `Boot 3.2.x / Cloud 2023.0.x / Alibaba 2023.0.x` | 锁定 Boot 3.5.10 / Cloud 2025.0.0 / Alibaba 2025.0.0.0 / Spring AI 1.1.0（D-01） | 工程 P0 交付、父 POM |
| DDD-C24 | 13.1–13.5 工程结构 | 包根写作 `com/example/{user,link,redirect,analytics,ai}` | 统一为 `com/aislp/{service}`，与父 POM 及启动类 `@MapperScan` 一致 | 工程骨架、SAD 5.3 |


# **第二十二章：DDD 设计质量约束**
## **22.1 Controller 不能承载领域业务**
错误：

```plain
@RestController
public class LinkController {

    @PostMapping
    public Object create() {

        // Controller 中生成短码
        // Controller 中查询数据库
        // Controller 中判断用户归属
        // Controller 中修改状态
        // Controller 中删除 Redis
        // Controller 中发送 MQ

        return null;
    }
}
```

正确：

```plain
@RestController
@RequiredArgsConstructor
public class LinkController {

    private final CreateLinkApplicationService
        createLinkApplicationService;

    @PostMapping
    public LinkVO create(
            @Valid @RequestBody CreateLinkRequest request) {

        CreateLinkCommand command =
            CreateLinkCommandAssembler.toCommand(request);

        LinkResult result =
            createLinkApplicationService.create(command);

        return LinkVO.from(result);
    }
}
```

Controller 只负责接口适配。

## **22.2 Domain 不能直接依赖 Infrastructure**
错误：

```plain
public class Link {

    private final LinkMapper mapper;
    private final RedisTemplate<String, Object> redis;

}
```

正确：

```plain
Application
    │
    ▼
Domain Model
    │
    ▼
Repository Interface
    ▲
    │
Infrastructure Repository Impl
    │
    ▼
MySQL
```

## **22.3 不能跨服务共享 Domain Entity**
错误：

```plain
common-domain
   ├── User
   ├── Link
   ├── VisitEvent
   └── Conversation
```

然后所有微服务共同依赖。

这会造成：

+ 领域模型边界消失。
+ 服务之间形成编译期耦合。
+ 一个服务修改实体，其他服务可能被迫修改。
+ 数据所有权难以维护。

正确：

```plain
common
   ├── common-core
   ├── common-web
   ├── common-security
   ├── common-redis
   ├── common-mq
   ├── common-feign
   └── common-observability
```

公共模块共享技术能力和稳定契约，不共享业务聚合。

## **22.4 不要把所有对象都设计为聚合**
例如：

+ Email 是值对象。
+ ShortCode 是值对象。
+ OriginalUrl 是值对象。
+ RedirectDecision 是值对象。
+ TokenUsage 是值对象。
+ Analytics Query Result 通常是查询模型。

不要给每个简单数据结构都创建 Repository 和 Aggregate Root。

## **22.5 不要把所有业务方法都放进领域服务**
例如：

`Link.enable()` 应该是 Link 聚合的行为。

而不是：

```plain
linkDomainService.enable(link);
```

如果只是单个实体自己的状态转换，应该让实体自己负责。

领域服务更适合：

+ 短码生成。
+ 跨实体业务规则。
+ UV 去重策略。
+ 复杂风险决策策略。

## **22.6 聚合不能无限膨胀**
例如：

不应该把：

```plain
Link
 ├── 所有访问事件
 ├── 所有 PV
 ├── 所有 UV
 ├── 所有来源统计
 ├── 所有设备统计
 ├── 所有 AI 报告
 └── 所有 AI 对话
```

都放入 Link 聚合。

原因：

+ 访问事件数量持续增长。
+ 聚合加载成本高。
+ 并发修改冲突。
+ 跨领域职责混乱。
+ 统计和管理生命周期不同。

正确方式是让 Link、VisitEvent、DailyStats、Conversation 等分别处于各自上下文。

# **第二十三章：最终领域架构定稿**
## **23.1 最终领域架构总图**
<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796403550838-a1027d45-c8f9-4e56-9938-0b649544669c.png)

flowchart TB

    subgraph ACCESS["接入层"]

        N[Nginx]

        G[API Gateway]

    end



    subgraph USER["User Service / Identity Context"]

        U1[User Aggregate]

        U2[Role Aggregate]

        U3[Permission Aggregate]

        U4[RefreshToken Model]

    end



    subgraph LINK["Link Service / Link Management Context"]

        L1[Link Aggregate]

        L2[ShortCode Value Object]

        L3[OriginalUrl Value Object]

        L4[Tag Aggregate]

        L5[Link Policy]

        L6[Outbox]

    end



    subgraph REDIRECT["Redirect Service / Redirect Context"]

        R1[RedirectEntry]

        R2[RedirectPolicy]

        R3[VisitEvent Producer]

    end



    subgraph ANALYTICS["Analytics Service / Analytics Context"]

        A1[VisitEvent Aggregate]

        A2[DailyStats Aggregate]

        A3[SourceStats Aggregate]

        A4[DeviceStats Aggregate]

    end



    subgraph AI["AI Service / AI Context"]

        AI1[Conversation Aggregate]

        AI2[LinkCreationSuggestion]

        AI3[AnalyticsQueryIntent]

        AI4[AIReport Aggregate]

        AI5[TokenUsage]

        AI6[RiskAssessment]

    end



    MQ[(RabbitMQ)]

    CACHE[(Redis)]

    DB[(MySQL)]



    N --> G

    G --> USER

    G --> LINK

    G --> ANALYTICS

    G --> AI



    REDIRECT --> CACHE

    REDIRECT -->|缓存未命中| LINK



    LINK -->|Outbox 事件| MQ

    MQ -->|缓存失效| REDIRECT



    REDIRECT -->|访问事件| MQ

    MQ --> ANALYTICS



    AI -->|短链接工具| LINK

    AI -->|统计工具| ANALYTICS



    USER --> DB

    LINK --> DB

    ANALYTICS --> DB

    AI --> DB

## **23.2 最终五大限界上下文**
| 序号 | 限界上下文 | 微服务 | 核心聚合 |
| --- | --- | --- | --- |
| 1 | Identity Context | User Service | User、Role、Permission |
| 2 | Link Management Context | Link Service | Link、Tag |
| 3 | Redirect Context | Redirect Service | 以查询模型和跳转策略为主 |
| 4 | Analytics Context | Analytics Service | VisitEvent、DailyStats、SourceStats、DeviceStats |
| 5 | AI Context | AI Service | Conversation、AIReport |


## **23.3 最终领域设计原则**
本项目最终遵循以下设计约束：

1. 一个业务微服务对应一个主要限界上下文。
2. User Service 是用户身份和 RBAC 的权威服务。
3. Link Service 是短链接数据和状态的权威服务。
4. Redirect Service 不拥有短链接权威数据。
5. Analytics Service 是访问统计数据的权威服务。
6. AI Service 不拥有其他业务服务的数据。
7. Link 是短链接管理的核心聚合根。
8. ShortCode、OriginalUrl、LinkStatus 是重要值对象。
9. 短码唯一性由 MySQL 唯一索引最终保证。
10. RedirectPolicy 负责跳转许可判断。
11. VisitEvent 通过 RabbitMQ 异步传递。
12. Analytics 通过 eventId 唯一约束保证消费幂等。
13. PV 和 UV 必须遵循明确统计口径。
14. AI 创建建议必须经过用户确认。
15. AI 统计分析必须使用真实业务数据。
16. AI 风险判断不能替代确定性业务规则。
17. 业务状态修改通过聚合行为完成。
18. 跨服务协作使用 API 和集成事件。
19. 不允许跨服务直接访问数据库。
20. 本地事务 + Outbox + 消费幂等是 V1.0 一致性方案。

## **23.4 最终实施顺序**
DDD 完成后，不建议马上同时编写六个部署单元的全部业务代码。

推荐按业务依赖顺序实现。

1. **阶段一：工程骨架与 Identity Context**
    - Maven 多模块。
    - Gateway。
    - User Service。
    - User、Role、Permission。
    - 注册、登录、JWT、RBAC。
2. **阶段二：Link Management Context**
    - Link 聚合。
    - ShortCode。
    - OriginalUrl。
    - 标签关联。
    - 创建、查询、修改、删除。
    - 启用、禁用、过期。
    - 短码唯一性和并发冲突处理。
3. **阶段三：Redirect Context**
    - RedirectEntry。
    - Redis 缓存。
    - Link Service 回源。
    - RedirectPolicy。
    - HTTP 302。
    - 缓存失效事件消费。
4. **阶段四：Analytics Context**
    - VisitEvent。
    - RabbitMQ 消费。
    - eventId 幂等。
    - PV/UV。
    - 来源和设备统计。
    - 看板查询。
5. **阶段五：AI Context**
    - Spring AI。
    - Conversation。
    - Message。
    - LinkCreationSuggestion。
    - Tool Calling。
    - 统计分析。
    - AIReport。
    - URL 风险辅助识别。
    - Token 和成本统计。
6. **阶段六：工程质量与部署**
    - 单元测试。
    - 集成测试。
    - 服务间契约测试。
    - 性能测试。
    - 安全测试。
    - AI 评估测试。
    - Prometheus + Grafana。
    - Docker Compose。
    - 数据备份和恢复。

## **23.5 DDD 阶段验收标准**
| 编号 | 验收内容 | 通过标准 |
| --- | --- | --- |
| DDD-001 | 限界上下文 | 五个业务上下文边界明确 |
| DDD-002 | 服务职责 | 与 SAD 五个业务服务一致 |
| DDD-003 | 数据所有权 | 不存在跨服务数据所有权冲突 |
| DDD-004 | 聚合根 | 核心聚合根定义明确 |
| DDD-005 | 实体和值对象 | 身份对象与属性对象区分清楚 |
| DDD-006 | Link 聚合 | 短链接核心规则完整 |
| DDD-007 | 短码规则 | 格式和唯一性约束明确 |
| DDD-008 | 状态机 | 链接状态转换规则明确 |
| DDD-009 | Redirect | 不绕过 Link Service 直接访问数据库 |
| DDD-010 | Analytics | 访问事件和统计聚合边界明确 |
| DDD-011 | 消费幂等 | 重复事件不会重复累计 |
| DDD-012 | AI 创建 | 未确认不能创建 |
| DDD-013 | AI 权限 | Tool Calling 不绕过业务授权 |
| DDD-014 | AI 统计 | 统计数据来自真实业务查询 |
| DDD-015 | 领域分层 | Domain 不依赖 Infrastructure |
| DDD-016 | 事务边界 | 每个服务本地事务清晰 |
| DDD-017 | 领域事件 | 领域事件和集成事件区分明确 |
| DDD-018 | 需求追踪 | SRS 需求能映射到 SAD 和 DDD |
| DDD-019 | 文档一致性 | 不擅自增加微服务和 V1.0 业务范围 |
| DDD-020 | 已冻结事项 | 风险、审计、UV 等问题已冻结 |


# **第二十四章：最终结论**
## **24.1 本项目 DDD 的核心认知**
整个项目最重要的领域关系可以归纳为：

```plain
User Service
负责：
谁在操作？
是否具有身份？
是否具有权限？
          │
          ▼
Link Service
负责：
短链接是什么？
短码是什么？
目标 URL 是什么？
链接处于什么状态？
是否允许创建、修改、删除？
          │
          ▼
Redirect Service
负责：
用户访问短码时，
是否允许跳转？
应该跳转到哪里？
          │
          ▼
Analytics Service
负责：
发生了什么访问？
访问了多少次？
有多少匿名访客？
来自什么渠道？
使用什么设备？
          │
          ▼
AI Service
负责：
如何理解用户意图？
如何生成创建建议？
如何查询真实统计？
如何解释数据？
如何生成运营报告？
如何辅助识别 URL 风险？
```

这五个上下文形成完整业务闭环。

## **24.2 三份文档之间的职责关系**
| 文档 | 解决的问题 | 当前状态 |
| --- | --- | --- |
| SRS | 做什么、为什么做、业务规则和验收标准 | V1.0 基线 |
| SAD | 服务如何拆分、技术如何选型、服务如何协作 | V1.0 基线 |
| DDD | 领域如何建模、聚合如何设计、业务规则放在哪里 | 本文 V1.0.0 |


三者不能互相替代。

尤其不能：

+ DDD 擅自改变 SRS 业务规则。
+ DDD 擅自改变 SAD 微服务数量。
+ 数据库设计擅自跨越服务数据所有权。
+ AI 绕过 Link Service 修改短链接。
+ Redirect Service 直接访问 Link Service 数据库。
+ Analytics Service 直接修改短链接业务状态。

## **24.3 下游文档完成情况与交付衔接**

本章原为"下一阶段：DB Design"的阶段建议。**截至本版，下游四份文档均已产出并冻结**，如下表：

| 序号 | 文档 | 「本 DDD 中的内容」如何落地 |
| --- | --- | --- |
| 1 | DB Design（DB-AISLP-001） | 5 个限界上下文 → 4 个逻辑库、23 张表；聚合 → 表映射见本文件 15.2；RiskRecord 归 Link、审计分域、UV 拆表、用户状态缓存均已落定 |
| 2 | API Design（API-AISLP-001） | 聚合行为 → 接口；`suggestionId` 确认流、资源归属校验、错误码、幂等键、Feign 契约均已定义 |
| 3 | 核心技术详设（TD-AISLP-001） | Base62 短码、Redis 缓存结构与 TTL、Cache Aside + Outbox、RabbitMQ 可靠性、PV/UV 去重、Tool Calling 白名单、SSE 协议均已给出实现方案 |
| 4 | 工程骨架与编码 | Maven 多模块 + 6 个部署单元 + Nacos/MySQL/Redis/RabbitMQ + Docker Compose，按 TD 22 章顺序推进 |

**交付衔接结论：** 本 DDD 中的 5 个限界上下文、聚合边界与数据所有权已被下游文档完整继承，且经六文档交叉校验（结论见 TD 第 28 章）确认无冲突。编码阶段可直接依据 DB 表结构与 API 契约实现，**不需要回头修改领域模型**。任何模型调整须走 SRS 第 32 章变更流程。

