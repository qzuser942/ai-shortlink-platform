# **AI + 短链接系统 企业级软件需求规格说明书（SRS）**

**项目代号：** AI ShortLink Platform（AI-SLP）

**文档类型：** Software Requirements Specification（软件需求规格说明书）

| 文档属性 | 内容 |
| --- | --- |
| 文档编号 | SRS-AISLP-001 |
| 文档版本 | V1.0.0-FROZEN |
| 文档状态 | 已冻结（FROZEN）· 后续变更须走第 32 章变更流程 |
| 冻结日期 | 2026-12-05 |
| 冻结范围 | 术语、实体定义、字段、接口、数据模型、业务流程 |
| 项目标签 | 需求基线 V1.0 · 微服务架构强制 · AI 原生业务增强 |
| 配套文档 | SAD-AISLP-001、DDD-AISLP-001、DB-AISLP-001、API-AISLP-001、TD-AISLP-001（均为 V1.0.0-FROZEN） |

**适用对象：** 产品经理、需求分析师、Java 高级工程师、AI 应用工程师、系统架构师、测试工程师、DevOps 工程师。

> **冻结声明（六文档统一口径）**
>
> 本 SRS 与 SAD、DDD、DB Design、API Design、TD 已完成交叉校验并同步修订。以下为六份文档共同遵守的强制基线，任何单份文档不得单独偏离：
>
> 1. 部署单元：1 个 Gateway + 5 个业务微服务（user / link / redirect / analytics / ai）。
> 2. 逻辑数据库：`shortlink_user`、`shortlink_link`、`shortlink_analytics`、`shortlink_ai`；Redirect 不持有业务库。
> 3. 表名：`sys_*`（User）、`sl_*`（Link / Analytics）、`ai_*`（AI）。
> 4. 自动短码：7 位 Base62（SecureRandom，冲突最多重试 5 次）。
> 5. 自定义短码：4–16 位 Base62，大小写敏感，禁用系统保留字。
> 6. 短链接状态：`ACTIVE / DISABLED / EXPIRED / BLOCKED / DELETED`（VARCHAR(16) 存储）。
> 7. 用户状态：`NORMAL / DISABLED / DELETED`。
> 8. 跳转缓存 Key：`sl:link:{shortCode}`；负缓存 Key：`sl:link:negative:{shortCode}`。
> 9. 消息拓扑：`link.event.exchange → link.visit.queue`、`link.cache.exchange → link.cache.queue`（含各自 DLQ）。
> 10. 风险记录 RiskRecord 的权威归属：**Link Service**。
> 11. 统一响应包装：`success / code / message / data / traceId / timestamp`。
> 12. 统计口径：PV 按事件计次；UV 按 `(link_id, stat_date, visitor_hash)` 去重，跨自然日重新计数。

# **第一部分：需求分析与项目定义**
## **1. 项目背景与定位**
### **1.1 项目背景**
短链接系统是一种将较长的原始 URL 转换为较短、易传播、易管理的 URL 的互联网基础服务。

例如：

原始链接：

```plain
https://www.example.com/product/detail?id=10001&source=wechat&campaign=2026
```

转换为：

```plain
https://s.example.com/a8Kx92
```

用户访问短链接后，系统根据短码找到对应的原始 URL，并执行 HTTP 重定向。

传统短链接系统主要解决：

1. URL 长度过长，不便于传播。
2. URL 不方便统计访问量。
3. URL 缺乏生命周期管理。
4. URL 缺乏访问渠道分析。
5. 大量链接难以统一管理。
6. 无法有效识别恶意链接。

但传统短链接系统通常停留在 CRUD（创建、查询、修改、删除）层面，AI 能力与业务结合不足。

因此，本项目定位为：

**一个以短链接生成、跳转、管理和访问分析为核心，以 AI 智能运营为差异化能力，采用强制微服务架构建设的轻量级智能短链接管理平台。**

### **1.2 项目核心价值**
| 维度 | 解决的问题 | 解决方案 |
| --- | --- | --- |
| 短链接 | 长 URL 不方便传播 | 长链接转换短链接 |
| 生命周期 | 链接无法有效管理 | 过期、禁用、删除、恢复 |
| 访问分析 | 不清楚链接传播效果 | PV、UV、地域、设备、来源分析 |
| 智能运营 | 依赖人工分析数据 | AI 自动生成运营分析报告 |
| 智能创建 | 创建链接需要手动填写 | AI 根据自然语言生成创建建议 |
| 安全治理 | 恶意链接传播 | URL 风险识别与拦截 |
| 智能交互 | 需要手动查询统计数据 | 自然语言查询与分析 |


### **1.3 项目边界**
本项目不是：

+ 大型商业广告投放平台。
+ 完整营销自动化平台。
+ 通用 AI Agent 平台。
+ 大规模数据分析平台。
+ 企业级 API 开放平台。
+ 复杂的多租户 SaaS 商业系统。

本项目是一个规模可控、业务闭环完整、具备实际部署能力的 AI + 短链接微服务系统。

核心原则：

**短链接是主业务，AI 是业务增强能力，微服务是强制架构约束。**

不能为了展示 AI 而让 AI 介入每一次短链接跳转，也不能为了体现微服务而把简单业务拆成几十个服务。

## **2. 项目目标**
### **2.1 总体目标**
建设一个具备以下能力的完整系统：

```plain
AI 短链接智能管理平台
                           │
          ┌────────────────┼────────────────┐
          │                │                │
       短链接管理        访问分析          AI 智能运营
          │                │                │
      创建短链接        PV / UV          自然语言交互
      修改短链接        来源分析          智能创建建议
      删除短链接        设备分析          AI 数据分析
      禁用短链接        趋势分析          AI 风险识别
      过期管理          访问明细          智能报告
          │                │                │
          └────────────────┼────────────────┘
                           │
                      核心基础设施
                           │
                MySQL / Redis / MQ
                           │
                     微服务架构
```

### **2.2 业务目标**
| 编号 | 目标 | 优先级 |
| --- | --- | --- |
| GO-01 | 用户可以注册、登录并管理自己的短链接 | P0 |
| GO-02 | 用户可以创建、查询、修改、删除短链接 | P0 |
| GO-03 | 用户访问短链接可以正确跳转 | P0 |
| GO-04 | 系统可以记录和统计访问行为 | P0 |
| GO-05 | 用户可以查看短链接访问数据 | P0 |
| GO-06 | AI 可以根据自然语言生成短链接创建建议 | P1 |
| GO-07 | AI 可以分析短链接访问数据并生成报告 | P1 |
| GO-08 | AI 可以识别存在风险的目标 URL | P1 |
| GO-09 | 系统具备基本的限流、熔断、监控和日志能力 | P0 |
| GO-10 | 所有核心业务采用微服务独立部署 | P0 |


### **2.3 技术目标**
本项目应当能够体现：

+ Java 后端工程化能力。
+ Spring Boot 微服务开发能力。
+ Spring Cloud 微服务治理能力。
+ MySQL 数据建模与事务设计能力。
+ Redis 缓存与高性能访问能力。
+ MQ 异步解耦能力。
+ AI 大模型接入与工程化能力。
+ AI Tool Calling 工具调用能力。
+ AI 结果校验与权限控制能力。
+ Docker Compose 部署能力。
+ 分布式系统问题分析和处理能力。

AI 技术不能只是简单调用一个 Chat API，必须具备明确的业务输入、处理过程、业务输出和结果验证。

## **3. 目标用户与角色分析**
系统采用 RBAC（Role-Based Access Control，基于角色的访问控制）模型。

### **3.1 用户角色**
| 角色 | 说明 | 核心权限 |
| --- | --- | --- |
| 游客 | 未登录用户 | 访问公开短链接 |
| 普通用户 | 注册并登录的用户 | 管理自己的短链接、查看自己的数据、使用 AI |
| 管理员 | 平台管理人员 | 用户管理、链接治理、风险管理、系统管理 |


### **3.2 权限矩阵**
| 功能 | 游客 | 普通用户 | 管理员 |
| --- | --- | --- | --- |
| 访问有效短链接 | √ | √ | √ |
| 用户注册 | √ | - | - |
| 用户登录 | √ | √ | √ |
| 创建短链接 | - | √ | √ |
| 查看自己的短链接 | - | √ | √ |
| 修改自己的短链接 | - | √ | √ |
| 删除自己的短链接 | - | √ | √ |
| 查看自己的统计数据 | - | √ | √ |
| AI 智能创建建议 | - | √ | √ |
| AI 数据分析 | - | √ | √ |
| 管理所有用户 | - | - | √ |
| 管理所有短链接 | - | - | √ |
| 查看全局风险记录 | - | - | √ |
| 修改系统配置 | - | - | √ |


### **3.3 数据隔离原则**
普通用户只能操作属于自己的资源。

所有涉及用户资源的查询、修改、删除操作，都必须进行服务端身份认证和资源归属校验。

不能仅依靠前端传入的 `userId` 判断数据权限。

# **第二部分：需求确认与变更决策**
## **4. 关键需求决策**
在正式编写需求之前，必须解决一些会直接影响架构、数据库和开发成本的问题。

本 SRS 将以下内容作为项目基线决策，而不是将所有技术方案留给开发阶段临时决定。

### **4.1 产品形态决策**
| 争议点 | 可选方案 | 最终决策 | 原因 |
| --- | --- | --- | --- |
| 系统定位 | 普通短链接 / AI 短链接 | AI 智能短链接平台 | 体现 AI 业务价值 |
| 用户体系 | 无登录 / 登录体系 | 必须登录 | 数据归属和权限管理 |
| 权限 | 无权限 / 简单 RBAC | 简单 RBAC | 支持普通用户和管理员 |
| 短码 | 随机 / 自增 ID / Base62 | 随机短码 | 避免暴露业务 ID |
| 自定义短码 | 不支持 / 支持 | 支持 | 增强业务实用性 |
| 链接过期 | 永不过期 / 可配置 | 支持可配置过期 | 完整生命周期管理 |
| 短链接跳转 | 302 / 301 | 默认 302 | 支持目标 URL 动态修改 |
| 访问统计 | 仅 PV / PV+UV | PV+UV | 提供基础运营分析 |
| AI 能力 | 纯聊天 / 业务型 AI | 业务型 AI | 具备真正业务闭环 |
| 部署 | 单体 / 微服务 | 微服务 | 满足强制架构要求 |


### **4.2 AI 能力决策**
AI 功能不应该无限扩展。

本项目采用三个核心 AI 场景。

**场景一：AI 智能创建助手**

用户输入：

```plain
我准备在微信公众号推广一个春季活动，
活动持续到2027年3月31日，
希望生成一个方便记忆的短链接，
并且帮我设置一个营销标签。
```

AI 输出结构化建议：

```plain
{
  "originalUrl": "https://example.com/spring-sale",
  "suggestedAlias": "spring-sale",
  "expireAt": "2027-03-31T23:59:59",
  "tags": ["微信公众号", "春季活动"],
  "description": "春季营销活动短链接"
}
```

注意：

AI 负责理解自然语言、生成建议和结构化参数。

真正的短链接创建必须经过后端业务校验，不能让 AI 直接写数据库。

**场景二：AI 智能数据分析**

用户输入：

```plain
分析我最近7天访问量最高的短链接，
并告诉我哪个渠道的传播效果最好。
```

AI 通过受权限控制的业务工具获取统计数据，生成自然语言分析报告。

分析内容包括：

+ 总访问量。
+ 独立访客数量。
+ 每日访问趋势。
+ 访问来源分布。
+ 设备分布。
+ 表现较好的短链接。
+ 数据变化及可能原因。
+ 可执行的优化建议。

AI 必须区分真实统计数据和推测性分析，不得编造访问量、转化率或增长率。

**场景三：AI URL 风险识别**

用户创建短链接时，系统对原始 URL 进行安全检查。

采用：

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
   │
   ├── 中风险：提示用户或进入待审核状态
   │
   └── 高风险：拒绝创建
```

AI 风险判断不能替代确定性安全规则，也不能将模型输出直接视为安全结论。

### **4.3 AI 功能范围**
| 功能 | 是否纳入 | 优先级 |
| --- | --- | --- |
| AI 智能创建建议 | 是 | P1 |
| AI 自然语言统计查询 | 是 | P1 |
| AI 数据分析报告 | 是 | P1 |
| AI URL 风险辅助识别 | 是 | P1 |
| AI 多轮对话 | 是 | P1 |
| AI 工具调用 | 是 | P1 |
| AI RAG 知识库 | 否 | 暂不纳入 |
| AI Agent 自主执行复杂任务 | 否 | 暂不纳入 |
| MCP 服务体系 | 否 | 暂不纳入 |
| AI 自动修改短链接 | 否 | 暂不纳入 |
| AI 自动删除短链接 | 否 | 暂不纳入 |
| AI 自动访问外部网站 | 否 | 暂不纳入 |


特别说明：

本系统的 AI 不需要为了展示技术而引入 RAG、向量数据库和复杂 Agent。

短链接创建、查询和统计属于结构化业务数据，优先通过经过授权的业务工具查询，而不是通过向量检索。

这能够使 AI 方案更加贴合实际业务。

## **5. 需求优先级定义**
采用 MoSCoW 与 P0/P1/P2 相结合的方式。

| 优先级 | 定义 | 处理原则 |
| --- | --- | --- |
| P0 | 核心必需功能 | 必须实现，否则系统不完整 |
| P1 | 重要增强功能 | 本项目计划纳入正式交付 |
| P2 | 后续扩展功能 | 当前版本不要求实现 |


### **P0：基础业务闭环**
1. 用户注册和登录。
2. 用户身份认证。
3. 短链接创建。
4. 短链接跳转。
5. 短链接查询。
6. 短链接修改。
7. 短链接删除。
8. 短链接禁用和启用。
9. 短链接过期管理。
10. 访问日志采集。
11. PV/UV 统计。
12. 基础统计看板。
13. 管理员管理。
14. 微服务治理。
15. Docker Compose 部署。

### **P1：AI 与企业工程化增强**
1. AI 智能创建建议。
2. AI 自然语言查询统计。
3. AI 智能运营分析。
4. AI URL 风险辅助识别。
5. AI 多轮会话。
6. AI Tool Calling。
7. AI 调用日志和成本统计。
8. 异步任务处理。
9. 服务熔断和限流。
10. 全链路监控。
11. 自动化测试。
12. 基础安全审计。

### **P2：未来扩展**
1. 自定义域名。
2. 多租户。
3. 团队协作。
4. 二维码生成。
5. 批量导入和导出。
6. A/B 测试。
7. 营销活动管理。
8. Webhook。
9. 开放 API。
10. 高级反爬与风控。
11. 企业级账单和套餐。
12. 更复杂的 AI Agent。
13. **访问地域分析（国家/省份）**——V1.0 事件契约与 `sl_visit_event` 均不含地域字段，需引入 IP 地理库并新增迁移脚本后方可交付。

# **第三部分：系统业务需求规格说明**
## **6. 系统总体业务架构**
### **6.1 核心业务模块**
系统划分为七个业务模块：

| 模块 | 核心职责 | 优先级 |
| --- | --- | --- |
| 用户与权限管理 | 注册、登录、认证、授权 | P0 |
| 短链接管理 | 创建、查询、修改、删除、生命周期 | P0 |
| 短链接跳转 | 短码解析、目标 URL 获取、HTTP 重定向 | P0 |
| 访问统计 | 行为采集、PV/UV、访问趋势、来源分析 | P0 |
| AI 智能助手 | 自然语言理解、工具调用、数据分析 | P1 |
| 安全风控 | URL 校验、风险识别、恶意链接治理 | P1 |
| 平台管理 | 用户管理、链接治理、系统配置、审计 | P0 |


### **6.2 系统整体业务流程**
**业务主流程：短链接创建与访问**

1. **用户登录**

获取身份凭证，建立用户会话。

2. **提交原始 URL**

输入目标地址、短码、有效期、标签等。

3. **业务校验**

检查 URL 格式、短码唯一性、用户权限和配额。

4. **安全检测**

检查协议、域名和风险规则，必要时调用 AI 辅助判断。

5. **生成短链接**

生成唯一短码，持久化业务数据，并更新缓存。

6. **用户传播**

将短链接分享给其他用户。

7. **访问与重定向**

通过 Redis 查询短码，校验状态，返回 302 重定向。

8. **异步统计**

采集访问行为，通过消息队列异步处理统计数据。

9. **数据分析**

用户查看统计看板，或使用 AI 生成运营分析报告。

### **6.3 系统核心业务闭环**
```plain
用户注册/登录
                       │
                       ▼
                 创建短链接
                       │
                       ▼
                 URL 安全校验
                       │
                       ▼
                 短码生成与存储
                       │
                       ▼
                 获取短链接
                       │
                       ▼
                 分享与传播
                       │
                       ▼
                 用户访问短链接
                       │
                       ▼
                 Redis 查询短码
                       │
                       ▼
                 HTTP 302 重定向
                       │
                       ▼
                 异步采集访问行为
                       │
                       ▼
                 统计数据聚合
                       │
                       ▼
                 用户查看统计
                       │
                       ▼
                 AI 分析访问数据
                       │
                       ▼
                 生成运营优化建议
                       │
                       ▼
                 用户调整推广策略
                       │
                       └───────形成业务闭环
```

## **7. 功能需求详细说明**
# **7.1 用户管理模块**
### **7.1.1 用户注册**
**需求编号：FR-USER-001**

P0

功能描述：

允许新用户通过注册页面创建系统账号。

输入：

+ 用户名。
+ 邮箱。
+ 密码。
+ 确认密码。

业务规则：

1. 用户名必须唯一。
2. 邮箱必须唯一。
3. 用户名长度为 4～32 个字符。
4. 密码长度为 8～64 个字符。
5. 密码必须满足复杂度要求。
6. 两次输入的密码必须一致。
7. 密码使用安全的单向哈希算法存储，禁止明文存储。
8. 注册成功后生成用户记录。
9. 新用户默认角色为普通用户。
10. 注册接口需要具备防刷机制。

输出：

```plain
{
  "success": true,
  "code": "SUCCESS",
  "message": "注册成功",
  "data": {
    "userId": 10001,
    "username": "test_user",
    "status": "NORMAL"
  },
  "traceId": "trace-001",
  "timestamp": "2026-12-05T10:00:00Z"
}
```

**注：** 新注册用户的 `status` 为 `NORMAL`（不是 `ACTIVE`）。API Design 5.1.1 的示例曾返回 `"status": "ACTIVE"`，与 DB Design 4.2.2 的 `NORMAL/DISABLED/DELETED` 枚举冲突，现已在该文档中同步修正为 `NORMAL`。

异常场景：

+ 用户名已存在。
+ 邮箱已注册。
+ 密码格式不符合要求。
+ 参数缺失。
+ 注册频率超限。
+ 数据库异常。

验收标准：

+ 正常注册成功。
+ 重复用户名注册失败。
+ 重复邮箱注册失败。
+ 密码不会以明文形式存储。

### **7.1.2 用户登录**
**需求编号：FR-USER-002**

P0

功能描述：

用户使用账号密码登录系统。

业务规则：

1. 支持用户名或邮箱登录。
2. 验证密码正确性。
3. 登录成功后签发 JWT。
4. JWT 包含用户身份和必要的授权信息。
5. 设置合理的 Token 有效期。
6. 登录失败不得泄露账号是否存在等敏感信息。
7. 支持登录失败次数限制。
8. 支持退出登录和 Token 失效控制。

Token 体系（冻结，与 SAD 9.7、API 5.1.2、DB `sys_refresh_token` 一致）：

+ Access Token：JWT，有效期 1800 秒。
+ Refresh Token：随机不透明串（非 JWT），有效期 604800 秒，**轮换使用**，服务端持久化于 `sys_refresh_token`。
+ 注销：撤销当前 Refresh Token 记录（`revoked = 1`）并删除 `auth:refresh:{tokenId}` 缓存；**已签发的 Access Token 不即时吊销**，自然过期。

不能仅仅删除前端 Token 就宣称实现了服务端注销。注销的可验证效果是"该 Refresh Token 无法再换取新的 Access Token"，而非"当前 Access Token 立即失效"。

验收标准：

+ 正确账号密码登录成功。
+ 错误密码登录失败。
+ 未认证用户不能访问受保护接口。
+ 过期 Token 不能继续访问受保护接口。
+ 注销后的 Token 按设计策略失效。

### **7.1.3 用户信息管理**
**需求编号：FR-USER-003**

P0

支持：

+ 查看个人信息。
+ 修改用户名展示信息（昵称）。
+ 修改邮箱（**V1.0 简化口径**：登录态下直接修改，仅做格式与唯一性校验，不实现邮箱验证码流程；验证码流程列入 P2，见 37 章）。
+ 修改密码（必须校验旧密码；成功后撤销该用户全部 Refresh Token，当前 Access Token 自然过期）。
+ 查看账号创建时间。
+ 查看账号状态。

用户状态：

| 状态 | 说明 |
| --- | --- |
| NORMAL | 正常 |
| DISABLED | 禁用 |
| DELETED | 已删除或逻辑删除 |


用户被禁用后：

+ 禁止登录。
+ 禁止创建短链接。
+ 禁止使用 AI 服务。
+ 历史短链接按平台安全策略处理。
+ 不应自动删除历史统计数据。

### **7.1.4 用户权限管理**
**需求编号：FR-USER-004**

P0

采用 RBAC 模型：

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

初始角色：

+ ROLE_USER
+ ROLE_ADMIN

初始权限：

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

# **7.2 短链接管理模块**
这是整个系统的核心业务模块。

### **7.2.1 创建短链接**
**需求编号：FR-LINK-001**

P0

功能描述：

用户输入原始 URL，系统生成短链接。

输入参数：

| 参数 | 必填 | 说明 |
| --- | --- | --- |
| originalUrl | 是 | 原始 URL |
| customCode | 否 | 自定义短码 |
| expireAt | 否 | 过期时间 |
| title | 否 | 链接名称 |
| description | 否 | 链接描述 |
| tags | 否 | 标签 |
| groupName | 否 | 分组名称 |


业务规则：

1. 原始 URL 必须符合 URL 格式。
2. 默认只允许 HTTP 和 HTTPS。
3. 禁止 `javascript:`、`file:` 等危险协议。
4. URL 长度上限为 **2048** 个字符（冻结值，与 DB `original_url VARCHAR(2048)`、DDD `OriginalUrl` 值对象、API 校验规则、TD 6.1 完全一致）。
5. 系统自动生成短码时必须保证唯一性。
6. 支持用户自定义短码。
7. 自定义短码需要进行格式校验。
8. 短码全局唯一。
9. 默认有效期为永不过期，也可以选择指定有效期。
10. 过期时间必须晚于当前时间。
11. 创建成功后返回完整短链接。
12. 创建失败不得留下半成品业务记录。
13. 创建操作需要进行用户身份认证和资源配额检查。
14. 同一个原始 URL 可以生成多个不同短码。
15. 禁止未经授权覆盖其他用户的短码。

短码生成方案：

采用随机字符生成方案，例如：

```plain
a8Kx92B
b7Yp31Q
M9qW2zA
```

**自动短码长度冻结为固定 7 位**，使用安全随机数生成器（SecureRandom）和 Base62 字符集（`0-9A-Za-z`，区分大小写）。不再保留"7～8 位"的可选描述，避免数据库唯一索引、值对象校验与各服务实现出现长度分歧。

**自定义短码规则冻结：**

| 规则 | 冻结值 |
| --- | --- |
| 长度 | 4–16 位 |
| 字符集 | Base62（`0-9`、`a-z`、`A-Z`） |
| 首字符 | 必须为字母或数字 |
| 大小写 | 敏感（`abc123A` 与 `abc123a` 视为不同短码） |
| 保留字 | `api`、`admin`、`internal`、`health`、`actuator`、`static`、`assets`、`login`、`register`、`favicon.ico` 及以 `api`、`internal` 开头的值 |
| 唯一性 | 与自动短码共用全局唯一索引 `uk_short_code` |
| 存储 | `VARCHAR(16)`，列级比较规则 `utf8mb4_0900_bin` |

自定义短码冲突返回 HTTP 409，不自动替用户改写短码。

必须考虑：

+ 短码冲突。
+ 唯一索引。
+ 并发创建。
+ 冲突重试。
+ 短码碰撞率。
+ 自定义短码保留字。

不能依赖 Redis 查询一次不存在，就认为短码一定可以创建成功，数据库唯一索引必须作为最终唯一性保障。

创建流程：

```plain
用户提交请求
     │
     ▼
身份认证与权限校验
     │
     ▼
参数格式校验
     │
     ▼
用户配额校验
     │
     ▼
URL 安全校验
     │
     ▼
生成随机短码
     │
     ▼
数据库唯一性约束
     │
     ├── 冲突：重新生成
     │
     └── 成功
           │
           ▼
       保存短链接
           │
           ▼
       更新缓存
           │
           ▼
       返回短链接
```

输出：

```plain
{
  "success": true,
  "code": "SUCCESS",
  "message": "创建成功",
  "data": {
    "linkId": 10001,
    "shortCode": "a8Kx92B",
    "shortUrl": "https://s.example.com/a8Kx92B",
    "originalUrl": "https://www.example.com/product?id=10001",
    "status": "ACTIVE",
    "expireAt": null,
    "createdAt": "2026-12-05T10:00:00Z"
  },
  "traceId": "trace-101",
  "timestamp": "2026-12-05T10:00:00Z"
}
```

**字段统一说明：** 主键在对外契约中统一命名为 `linkId`（原 SRS 用 `id`，API Design 用 `linkId`）；短码统一为 7 位（`a8Kx92B`）。

验收标准：

+ 正常 URL 可以创建。
+ 非法 URL 创建失败。
+ 自定义短码重复时创建失败。
+ 自动生成短码发生冲突时能够重试。
+ 不同用户不能通过伪造用户 ID 创建或修改其他人的资源。
+ 创建成功后短链接可以访问。

### **7.2.2 查询短链接列表**
**需求编号：FR-LINK-002**

P0

支持：

+ 分页查询。
+ 根据短码查询。
+ 根据原始 URL 查询。
+ 根据标题查询。
+ 根据状态筛选。
+ 根据创建时间筛选。
+ 根据过期时间筛选。
+ 根据标签筛选。
+ 根据分组筛选。

默认按创建时间倒序排列。

返回：

```plain
{
  "success": true,
  "code": "SUCCESS",
  "message": "查询成功",
  "data": {
    "records": [
      {
        "linkId": 10001,
        "shortCode": "a8Kx92B",
        "shortUrl": "https://s.example.com/a8Kx92B",
        "title": "春季活动",
        "groupName": "春季营销",
        "status": "ACTIVE",
        "expireAt": "2027-03-31T23:59:59Z",
        "createdAt": "2026-12-05T10:00:00Z"
      }
    ],
    "page": 1,
    "size": 20,
    "total": 100,
    "pages": 5
  },
  "traceId": "trace-102",
  "timestamp": "2026-12-05T10:00:00Z"
}
```

**列表响应修正说明：** 原 SRS 列表直接返回 `pv`、`uv` 数值。但 PV/UV 的权威数据在 Analytics Service（`sl_visit_pv_daily`），Link Service 并不持有；若在列表里返回，Link Service 必须逐条同步调用 Analytics 或跨库查询，两者都被架构禁止。现冻结：**列表不返回 `pv`/`uv`**，前端在列表页展示的统计值通过 `GET /api/v1/analytics/overview` 的 `topLinks` 或 `GET /api/v1/analytics/links/{linkId}` 单独获取。前端如需在列表内联展示，需在 C2 变更中明确跨服务批量查询接口，而不是让 Link Service 假装持有统计事实。

要求：

+ 普通用户只能查询自己的短链接。
+ 管理员可以查询全平台短链接。
+ 分页参数必须限制最大值。
+ 不允许通过客户端传入的任意 SQL 字段排序。

### **7.2.3 查询短链接详情**
**需求编号：FR-LINK-003**

P0

支持查看（由 `GET /api/v1/links/{linkId}` 返回）：

+ 短链接 ID（`linkId`）。
+ 短码（`shortCode`）。
+ 完整短链接（`shortUrl`）。
+ 原始 URL（`originalUrl`）。
+ 标题与描述（`title`、`description`）。
+ 创建时间（`createdAt`）。
+ 修改时间（`updatedAt`）。
+ 生效状态（`status`）。
+ 过期时间（`expireAt`）。
+ 标签（`tags`）。
+ 分组（`groupName`）。
+ 版本号（`version`，用于乐观锁）。

**PV/UV 不在本接口返回。** 短链接详情属于 Link Service 的职责，而 PV/UV 的权威数据在 Analytics Service。详情页的统计数值由前端并行调用 `GET /api/v1/analytics/links/{linkId}` 获取。若把 PV/UV 塞进 Link 详情响应，Link Service 就必须逐条同步调用 Analytics（增加 P95 延迟）或跨库查询（违反数据自治），二者都与架构约束冲突。

### **7.2.4 修改短链接**
**需求编号：FR-LINK-004**

P0

允许用户修改：

+ 原始 URL。
+ 标题。
+ 描述。
+ 标签。
+ 分组。
+ 过期时间。

业务规则：

1. 必须验证资源归属。
2. 修改原始 URL 需要重新进行安全检查。
3. 过期时间不能设置为过去的时间。
4. 修改在数据库层面立即生效，并在同一本地事务写入 `sl_outbox_event`。
5. 缓存采用**删除（失效）**策略，不做"数据库 + 缓存"双写；删除动作通过 `LinkChanged` 事件异步触发，失败由 Outbox 重试补偿。
6. 修改原始 URL 不得影响历史访问记录。
7. 支持通过版本号（`version` 乐观锁）避免并发覆盖。

### **7.2.5 删除短链接**
**需求编号：FR-LINK-005**

P0

默认采用逻辑删除。

业务规则：

+ 普通用户只能删除自己的短链接。
+ 管理员可以删除平台内的短链接。
+ 删除在数据库层面**立即生效**（`deleted=1`、`status=DELETED`），并在同一本地事务写入 `sl_outbox_event`。
+ 跳转侧的缓存失效为**最终一致**：Outbox 发布 `LinkChanged` → Redirect 删除 `sl:link:{shortCode}`，缓存失效延迟 P95 ≤ 10s；TTL 作为兜底。
+ **不承诺**删除提交后所有跳转节点在毫秒级同时拒绝（见 SAD 19.2、TD 7.7）。
+ 历史访问记录保留。
+ 统计历史不因删除而丢失。
+ 删除操作需要记录审计日志（`sl_link_audit_log`）。
+ 删除不可恢复（`DELETED` 为终态），短码不重新分配给其他用户。

### **7.2.6 启用与禁用**
**需求编号：FR-LINK-006**

P0

支持：

```plain
ACTIVE     正常
DISABLED   手动禁用
EXPIRED    已过期
BLOCKED    风险封禁
DELETED    已删除
```

状态转换必须遵循业务规则。**完整状态机（与 SAD 4.3.6、DDD 6.5.2、DB 5.2.3 一致）：**

```plain
                ┌────────── 用户启用 ──────────┐
                ▼                              │
  创建 ────► ACTIVE ──── 用户禁用 ────► DISABLED
                │                              │
                ├──── 到达 expire_at ────► EXPIRED
                │                              │
                ├──── 管理员封禁 ───────► BLOCKED
                │                              │
                └──── 删除 ─────────────► DELETED（终态）
```

**冻结的转换规则：**

| 转换 | 触发 | 前置条件 |
| --- | --- | --- |
| `ACTIVE → DISABLED` | 用户禁用 | 归属校验通过 |
| `DISABLED → ACTIVE` | 用户启用 | `expire_at` 为空或未到期 |
| `ACTIVE / DISABLED → EXPIRED` | 到达 `expire_at` | 由 `expire_at` 动态判定，不依赖定时任务 |
| `ACTIVE / DISABLED → BLOCKED` | 管理员封禁 | `ADMIN` 权限 |
| `BLOCKED → ACTIVE` | 管理员解封 | `expire_at` 为空或未到期 |
| `BLOCKED → EXPIRED` | 管理员解封 | `expire_at` 已到期 |
| 任意非终态 → `DELETED` | 用户/管理员删除 | 归属或管理员权限 |

注意：

1. `EXPIRED`、`BLOCKED`、`DELETED` **不允许通过普通用户的启用操作直接恢复**。
2. `DELETED` 是**终态**，V1.0 不提供恢复能力，短码不再重新分配给其他用户。
3. 解除封禁的目标状态固定为 `ACTIVE` 或 `EXPIRED`（按 `expire_at` 判定），**不会恢复为 `DISABLED`**——系统不持久化"封禁前状态"，无法可靠还原用户主动禁用的意图。
4. 过期链接如需继续使用，必须由用户修改 `expire_at`（走 FR-LINK-004 修改流程），而不是走"启用"。

### **7.2.7 短链接生命周期管理**
**需求编号：FR-LINK-007**

P0

支持：

+ 永久有效。
+ 指定过期时间。
+ 自动识别过期链接。
+ 过期链接访问拦截。
+ 过期链接状态更新。
+ 过期链接统计数据保留。

过期判断以数据库业务时间为准。

Redis 缓存 TTL 只能作为优化手段，不能作为唯一的过期判断依据。

# **7.3 短链接跳转模块**
这是系统最核心的高频访问路径。

### **7.3.1 短链接访问**
**需求编号：FR-REDIRECT-001**

P0

访问示例：

```plain
GET https://s.example.com/a8Kx92
```

系统返回：

```plain
HTTP/1.1 302 Found
Location: https://www.example.com/product?id=10001
```

核心要求：

1. 根据短码查询目标 URL。
2. 检查短链接是否存在。
3. 检查是否已经删除。
4. 检查是否已禁用。
5. 检查是否已过期。
6. 检查是否被安全封禁。
7. 符合跳转条件时返回 302。
8. 异步记录访问行为。
9. 不允许等待 AI 分析完成后再跳转。
10. 跳转链路发生统计服务故障时，不能影响正常跳转。

### **7.3.2 跳转流程**
```plain
浏览器访问短链接
        │
        ▼
     Nginx
        │
        ▼
  Spring Cloud Gateway
        │
        ▼
 Redirect Service
        │
        ▼
    查询 Redis
        │
        ├── 命中
        │     │
        │     ▼
        │  校验状态和过期时间
        │
        └── 未命中
              │
              ▼
           查询 MySQL
              │
              ▼
           回填 Redis
        │
        ▼
     检查链接状态
        │
        ├── 无效：返回错误页面
        │
        └── 有效
              │
              ▼
         发布访问事件
              │
              ▼
          HTTP 302
              │
              ▼
          浏览器跳转
```

特别注意：

短链接跳转必须以性能和可用性为优先。

禁止：

+ 同步调用 AI 服务。
+ 同步调用统计聚合服务。
+ 在跳转时执行复杂 SQL 聚合。
+ 在跳转主链路中执行耗时的第三方 API 请求。

### **7.3.3 异常处理**
| 异常 | HTTP 状态 | 处理 |
| --- | --- | --- |
| 短码格式非法 | 400 | 参数校验失败 |
| 短码不存在 | 404 | 统一不可访问页面 |
| 短链接已删除 | 404 | 与不存在同等对待，不暴露删除事实 |
| 短链接已过期 | 410 | 统一不可访问页面 |
| 短链接已禁用 | 410 | 统一不可访问页面（不暴露用户主动禁用细节） |
| 短链接被封禁 | 410 | 统一不可访问页面（不暴露风控细节） |
| Redis 故障 | — | 降级回源 Link Service（有界并发） |
| 数据库不可用且缓存未命中 | 503 | 服务暂不可用 |
| 统计消息发送失败 | — | 记录失败指标，不阻断跳转 |

**冻结说明：** 原 SRS 曾将"已禁用"描述为 403，与 SAD 4.4.6、DDD 7.6.1 的 410 口径冲突。六文档现已统一为：**只有"不存在/已删除"用 404，"过期/禁用/封禁"统一用 410**，对外呈现统一的不可访问页面，避免通过状态码差异推测内部风控与链接生命周期。


# **7.4 访问统计模块**
### **7.4.1 访问日志采集**
**需求编号：FR-STAT-001**

P0

每次有效跳转请求都应产生访问事件。

采集字段（字段名与 DB Design `sl_visit_event`、API Design `LinkVisited` 事件 payload 严格一致）：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| eventId | String | 事件唯一 ID（幂等键） |
| linkId | Long | 短链接 ID（对应 `sl_visit_event.link_id`） |
| ownerUserId | Long | 事件发生时短链接所有者快照 ID（不是访问者身份） |
| shortCode | String | 短码（仅事件契约携带，便于排查，不落明细表） |
| eventTime | DateTime | 访问发生时间（UTC） |
| visitorHash | String | 每日匿名的 UV 去重标识（HMAC-SHA256） |
| ipHash | String | IP 匿名化标识（HMAC-SHA256，与 visitorHash 不同用途） |
| referer | String | 来源页面（截断并清洗敏感查询参数） |
| sourceType | String | 来源分类枚举 |
| deviceType | String | 设备分类枚举 |
| browser | String | 浏览器分类 |
| os | String | 操作系统分类 |

**V1.0 不采集地域字段。** 原 SRS 提出的 `country`、`province` 在 DB Design、API Design 中均无对应字段与接口，属于未被其他文档承接的孤立字段，会让实现无从落地。经六文档校验后，**地域分析整体划入 P2**（见第 5 章 P2 扩展清单），V1.0 的事件契约与数据表均不包含地域列。

**原始 User-Agent 不落库（分析域）。** 事件契约只携带解析后的 `deviceType`、`browser`、`os`，避免长期保存可识别性较强的原始 UA 字符串。

**例外说明：** 安全审计域（`sys_audit_log.user_agent`）因登录设备与异常行为追溯需要，保留 UA 并按保留策略管理，不与访问统计共用同一份规则。本条约束仅适用于访问事件与统计表。

隐私要求：

+ 不得无必要地采集个人敏感信息。
+ IP 地址应遵循最小化采集和脱敏策略。
+ 不应将原始 IP 作为长期公开分析数据。
+ 必须支持配置数据保留期限。

### **7.4.2 PV 统计**
**需求编号：FR-STAT-002**

PV（Page View）表示访问次数。

统计口径：

每次符合统计条件的有效访问请求计为一次 PV。

例如：

```plain
用户 A 第一次访问：PV + 1
用户 A 第二次访问：PV + 1
用户 B 第一次访问：PV + 1

总 PV = 3
```

### **7.4.3 UV 统计**
**需求编号：FR-STAT-003**

UV（Unique Visitor）表示独立访客数量。

**去重口径冻结（六文档统一）：**

| 项 | 冻结规则 |
| --- | --- |
| 逻辑唯一键 | `(link_id, stat_date, visitor_hash)`，由 `sl_visit_uv_daily.uk_link_date_visitor` 唯一索引兜底 |
| 标识生成 | `visitor_hash = HMAC-SHA256(daily_secret, normalized_input)` |
| 标识输入 | 客户端 IP + `\|` + 原始 User-Agent（仅参与计算，均不落库） |
| 密钥 | `daily_secret` 每日轮换，由环境变量或密钥管理注入，禁止写入 Git 与数据库 |
| 统计周期 | 自然日；跨自然日重新计数（次日同一访客重新计为 1 UV） |
| 去重维度 | 每个短链接维度（不是全平台合并去重） |
| 归因规则 | 来源 UV 采用**首次来源归因**：同一访客同日首次到达时的来源计入对应来源行，后续来源不重复计 UV |
| 时区 | `stat_date` 统一按 UTC+08:00（Asia/Shanghai）计算，入库时间字段仍存 UTC |

构建去重口径。

例如：

```plain
同一个访客访问同一个短链接：

第一次访问：UV + 1
第二次访问：UV 不变

不同访客访问：

UV + 1
```

匿名访客标识可通过 Cookie 生成，并应设置合理有效期。

不能把 IP 数量直接等同于真实用户数量。

UV 是基于识别规则估算的独立访客指标，不代表真实自然人数量。

### **7.4.4 访问趋势统计**
**需求编号：FR-STAT-004**

支持：

+ 今日访问量。
+ 昨日访问量。
+ 最近 7 天访问量。
+ 最近 30 天访问量。
+ 自定义时间范围。

展示：

+ 每日 PV。
+ 每日 UV。
+ PV/UV 变化趋势。

### **7.4.5 来源分析**
**需求编号：FR-STAT-005**

通过 Referer 识别访问来源。

**来源分类冻结为 5 个稳定枚举**（与 DB Design `source_type`、API Design / TD 保持一致，不允许各服务自定义扩展）：

| 枚举值 | 业务含义 | 归并的原始分类 |
| --- | --- | --- |
| `DIRECT` | 直接访问 | Referer 为空 |
| `SEARCH` | 搜索引擎 | 百度、Google、必应等搜索引擎域名 |
| `SOCIAL` | 社交渠道 | 微信、QQ、微博等社交平台域名 |
| `REFERRAL` | 外站引荐 | 浏览器内置页、其他网站 |
| `OTHER` | 未知来源 | Referer 被隐私策略隐藏或无法解析 |

**关键一致性修正：** 原 SRS 列举的"直接访问 / 微信 / QQ / 浏览器 / 搜索引擎 / 其他网站 / 未知来源"是 7 个业务语义类别，但 DB Design 的 `sl_visit_source_daily.source_type` 与 API/TD 只定义了 5 个枚举值。两者若并行存在，实现时必然出现"微信"无法落库的冲突。现冻结为**上表映射关系**：业务语义保留 7 类，存储维度统一为 5 类，`source_domain` 字段保留域名级明细以支撑后续细分。

Referer 可能被浏览器隐私策略隐藏，因此 `OTHER` 必须作为合法统计类别。

### **7.4.6 设备分析**
**需求编号：FR-STAT-006**

**设备类型冻结为 5 个稳定枚举**（与 DB Design `device_type`、TD 9.8 保持一致）：

| 枚举值 | 业务含义 | 原 SRS 分类映射 |
| --- | --- | --- |
| `DESKTOP` | 桌面设备 | PC |
| `MOBILE` | 移动设备 | Android、iOS |
| `TABLET` | 平板设备 | 平板 |
| `BOT` | 爬虫/自动化客户端 | 原 SRS 未列，新增以便与真实用户隔离开 |
| `UNKNOWN` | 无法识别 | 其他 |

**注意：** Android / iOS 属于**操作系统维度**，不属设备类型维度。原 SRS 把 Android、iOS 同时列在"设备"和"操作系统"两个分类下，会导致 `device_type` 枚举歧义。现冻结：设备类型只表达形态（桌面/移动/平板/爬虫/未知），操作系统由 `os` 字段独立表达。

浏览器（`browser` 字段，**存下列字面值**，大小写敏感，未知记 `Other`）：

| 存储值 | 含义 |
| --- | --- |
| `Chrome` | Chrome 及同内核浏览器 |
| `Edge` | Microsoft Edge |
| `Safari` | Safari |
| `Firefox` | Firefox |
| `Other` | 其他或无法识别 |

操作系统（`os` 字段，**存下列字面值**，大小写敏感，未知记 `Unknown`）：

| 存储值 | 含义 |
| --- | --- |
| `Windows` | Windows |
| `Linux` | Linux |
| `macOS` | macOS |
| `Android` | Android |
| `iOS` | iOS |
| `Unknown` | 其他或无法识别 |

**大小写说明：** `device_type`、`source_type` 等**分类维度**使用全大写枚举；`browser`、`os` 使用上述规范字面值（首字母大写），与 API 11.4、TD 8.2 的事件示例保持一致。两者风格不同但各自固定，实现时按字面值落库，不做大小写归一化。

设备解析结果不保证百分之百准确，应允许 `UNKNOWN` 类别。

### **7.4.7 访问明细查询**
**需求编号：FR-STAT-007**

支持：

+ 按短链接查询。
+ 按日期查询。
+ 按设备查询。
+ 按来源查询。
+ 分页查询。
+ 查看访问时间。

普通用户只能查询自己短链接对应的访问数据。

### **7.4.8 统计数据处理流程**
```plain
访问请求
   │
   ▼
Redirect Service
   │
   ▼
生成访问事件
   │
   ▼
消息队列
   │
   ▼
Analytics Service
   │
   ├── 消费消息
   │
   ├── 事件去重
   │
   ├── 设备解析
   │
   ├── 来源解析
   │
   ├── PV 聚合
   │
   └── UV 去重
          │
          ▼
      MySQL / Redis
          │
          ▼
       统计接口
          │
          ▼
       前端看板
```

### **7.4.9 数据一致性要求**
本系统允许统计数据最终一致。

例如：

用户访问短链接后，PV 不一定立即更新。

要求：

+ 访问事件采用**有界异步投递 + Publisher Confirm**（见 SAD 10.3、TD 8.4），不要求跳转线程同步等待 Broker 确认。
+ 有界队列满时按**明确的丢弃策略**处理，并递增 `event_publish_failure_total` 指标触发告警；**不得无限阻塞 302 响应**。
+ 因此本系统**不承诺**访问事件零丢失，仅承诺"可观测的有限丢失"。统计数据的完整性以指标与告警为保障手段，而非绝对投递保证。
+ 消费失败可以重试；达到重试上限进入死信队列。
+ 重复消息不能重复累计 PV（`sl_visit_event.uk_event_id` 兜底）。
+ 统计结果应能够通过原始事件重新计算或对账。
+ 明确统计延迟指标（P95 ≤ 10s）。

# **7.5 AI 智能助手模块**
这是项目区别于普通短链接系统的核心功能。

### **7.5.1 AI 助手入口**
**需求编号：FR-AI-001**

P1

提供统一 AI 交互入口。

支持：

+ 自然语言输入。
+ 多轮会话。
+ 历史会话查询。
+ 删除会话。
+ 会话上下文管理。
+ AI 调用状态展示。
+ 错误提示。

示例：

```plain
用户：

帮我创建一个用于微信公众号推广的短链接，
原始地址是 https://example.com/activity，
有效期到2027年3月31日。
```

AI：

```plain
我已经理解你的需求。

建议配置：

目标 URL：
https://example.com/activity

建议短码：
wechat-activity

有效期：
2027-03-31 23:59:59

标签：
微信公众号、活动推广

是否确认创建？
```

用户确认后，系统调用真正的创建接口。

**重要：AI 生成的结果只是建议，不等于已经创建成功。**

### **7.5.2 AI 智能创建建议**
**需求编号：FR-AI-002**

P1

功能：

1. 理解用户自然语言需求。
2. 提取原始 URL。
3. 提取有效期。
4. 提取标题。
5. 提取标签。
6. 生成建议短码。
7. 输出结构化 JSON。
8. 对必填参数进行检查。
9. 对缺失参数向用户提问。
10. 由用户确认后提交创建。

结构化输出示例：

```plain
{
  "intent": "CREATE_SHORT_LINK",
  "parameters": {
    "originalUrl": "https://example.com/activity",
    "customCode": "wechat-activity",
    "title": "微信公众号活动",
    "description": null,
    "groupName": null,
    "expireAt": "2027-03-31T23:59:59Z",
    "tagIds": []
  },
  "needConfirmation": true
}
```

**字段对齐说明（与创建接口一致）：**

1. 使用 `tagIds` 而非 `tags` 名称数组。标签 ID 是唯一可信引用；模型不应凭空生成标签名称并期待后端"隐式创建"。
2. 当前用户没有标签时 `tagIds` 为空数组，由前端在确认页提示用户选择或先创建标签。
3. `suggestionId` 由**服务端**在持久化建议时生成并返回，不属于模型输出字段。
4. `expireAt` 使用 UTC ISO-8601（带 `Z`），与 API/DB 时间口径一致。
5. 建议内容持久化字段与 TD 11.4 的 `structured_content` 完全对应：`originalUrl`、`title`、`description`、`groupName`、`tagIds`、`expireAt`。

系统必须：

+ 对模型输出执行 JSON Schema 校验。
+ 对 URL 执行后端安全校验。
+ 对短码执行唯一性校验。
+ 对有效期执行合法性校验。
+ 对用户身份执行授权校验。
+ 对 AI 生成的参数进行业务校验。

### **7.5.3 AI 自然语言统计查询**
**需求编号：FR-AI-003**

P1

支持：

```plain
查询我今天的总访问量。
```

```plain
分析最近7天访问量最高的5个短链接。
```

```plain
最近一个月，哪个渠道带来的访问最多？
```

```plain
对比昨天和今天的访问情况。
```

实现方式：

采用 Tool Calling。

工具清单（**冻结，8 个，与 SAD 8.4、DDD 9.9、TD 11.1 完全一致**）：

| 工具名称 | 归属 | 功能 |
| --- | --- | --- |
| `createLinkDraft` | AI Service | 生成短链接创建建议（持久化建议，不写 Link 数据） |
| `createShortLink` | Link Service | 用户确认后创建短链接 |
| `getLinkDetail` | Link Service | 查询单个短链接详情 |
| `listUserLinks` | Link Service | 查询当前用户短链接列表 |
| `getAnalyticsOverview` | Analytics Service | 查询统计总览（含 `topLinks`，"今日/最近 N 天"由日期参数表达） |
| `getVisitTrend` | Analytics Service | 查询访问趋势 |
| `getTrafficSources` | Analytics Service | 查询来源分布 |
| `getDeviceDistribution` | Analytics Service | 查询设备分布 |

**工具命名修正：** 原 SRS 使用 `getTodayStatistics`、`getLinkStatistics`、`getTopLinks`、`getTrendStatistics`、`getSourceStatistics`、`getDeviceStatistics` 六个名称，与 SAD/TD 的 8 个工具名不一致。现统一采用表中名称；"今日统计"由 `getAnalyticsOverview` 的日期参数表达，"访问量排名"由该工具返回的 `topLinks` 承载，不再单设工具。


调用流程：

```plain
用户自然语言
      │
      ▼
AI 模型理解意图
      │
      ▼
选择业务工具
      │
      ▼
生成工具参数
      │
      ▼
参数合法性检查
      │
      ▼
身份与数据权限校验
      │
      ▼
调用 Analytics Service
      │
      ▼
获取真实统计数据
      │
      ▼
AI 整理与解释
      │
      ▼
输出分析结果
```

核心约束：

AI 只能访问授权范围内的数据。

不能通过 Prompt 告诉模型用户是谁，就认为完成了权限校验。

用户身份必须由服务端认证上下文提供。

工具调用的用户 ID、租户 ID（未来扩展）等安全上下文不能由模型自由指定。

### **7.5.4 AI 智能运营报告**
**需求编号：FR-AI-004**

P1

支持根据指定时间范围生成报告。

报告包括：

1. 整体访问情况。
2. PV 与 UV。
3. 访问趋势。
4. 高访问量短链接。
5. 来源渠道分析。
6. 设备分布。
7. 异常变化。
8. 优化建议。

示例：

```plain
最近7天运营分析报告

一、整体情况

总访问量：12,500
独立访客：8,200

二、访问趋势

周三和周五访问量明显较高。

三、渠道表现

微信公众号是主要访问来源。

四、链接表现

春季活动链接访问量最高。

五、运营建议

建议在访问高峰前安排推广内容，
并针对移动端访问体验进行优化。
```

要求：

+ 报告数据必须来源于统计服务。
+ AI 不得自行虚构数字。
+ 所有比例必须能够根据真实数据计算。
+ 数据不足时明确提示。
+ 分析推测与客观事实需要区分。
+ 支持保存历史报告。

### **7.5.5 AI URL 风险识别**
**需求编号：FR-AI-005**

P1

支持识别：

+ 可疑域名。
+ 可疑 URL 结构。
+ 钓鱼网站特征。
+ 恶意跳转特征。
+ 高风险关键词。
+ 已知恶意域名。

风险等级：

| 等级 | 处理方式 |
| --- | --- |
| LOW | 正常放行 |
| MEDIUM | 警告或待审核 |
| HIGH | 拒绝创建或封禁 |
| UNKNOWN | 无法确定，需要按安全规则处理 |


重要安全规则：

1. AI 不能作为唯一安全判断依据。
2. AI 超时不能默认视为安全。
3. 不允许因为 AI 判断为 LOW 就绕过确定性规则。
4. 不允许服务端盲目访问用户提供的 URL。
5. 禁止通过 URL 检测功能访问内网地址、云元数据地址或受限网络。
6. 对恶意链接封禁必须具备可追溯的依据。
7. 对误判提供管理员复核能力。

### **7.5.6 AI 多轮会话管理**
**需求编号：FR-AI-006**

支持：

+ 创建会话。
+ 发送消息。
+ 获取历史消息。
+ 删除会话。
+ 上下文记忆。
+ 会话隔离。

数据示例：

```plain
Conversation
     │
     └── Message
           ├── USER
           ├── ASSISTANT
           └── TOOL
```

上下文要求：

+ 每个用户只能访问自己的会话。
+ 不同会话之间不能混淆上下文。
+ 设置最大上下文窗口。
+ 历史消息可以持久化。
+ 重要业务数据必须从业务服务重新获取，不能仅依赖模型记忆。
+ 敏感数据不得无控制地发送给外部模型。

### **7.5.7 AI 模型管理**
**需求编号：FR-AI-007**

支持：

+ 模型供应商配置。
+ API Key 配置。
+ 模型名称配置。
+ 温度参数。
+ Token 上限。
+ 请求超时时间。
+ 模型调用日志。
+ 模型异常记录。

采用模型供应商适配层，避免业务代码直接绑定某一家模型。

优先考虑 Spring AI。

模型调用需要具备：

+ 超时控制。
+ 限流。
+ 重试策略。
+ 熔断。
+ 失败降级。
+ Token 使用量记录。
+ 成本估算。
+ 敏感信息处理。

注意：

重试只适用于可安全重试的操作。对于可能产生重复副作用的业务操作，必须先通过幂等设计解决问题。

# **7.6 平台管理模块**
### **7.6.1 用户管理**
**需求编号：FR-ADMIN-001**

管理员支持：

+ 用户列表。
+ 用户详情。
+ 用户搜索。
+ 用户禁用。
+ 用户启用。
+ 用户角色调整。
+ 用户注册时间查询。

### **7.6.2 短链接管理**
**需求编号：FR-ADMIN-002**

管理员支持：

+ 全局短链接查询。
+ 按用户查询。
+ 按短码查询。
+ 查看目标 URL。
+ 禁用恶意链接。
+ 恢复误封链接。
+ 删除违规链接。
+ 查看风险记录。

### **7.6.3 风险管理**
**需求编号：FR-ADMIN-003**

支持：

+ 查看风险记录。
+ 风险等级筛选。
+ 风险原因查询。
+ 人工复核。
+ 修改风险状态。
+ 记录管理员处理行为。

### **7.6.4 操作审计**
**需求编号：FR-ADMIN-004**

重要操作必须记录：

+ 操作人。
+ 操作时间。
+ 操作对象。
+ 操作类型。
+ 操作结果。
+ 请求 ID。
+ 操作前数据摘要。
+ 操作后数据摘要。

审计范围：

+ 登录。
+ 修改用户权限。
+ 创建短链接。
+ 修改目标 URL。
+ 删除短链接。
+ 禁用短链接。
+ 管理员封禁操作。
+ 修改 AI 配置。

# **第四部分：微服务架构需求规格**
## **8. 微服务架构约束**
强制要求

本项目明确要求采用微服务架构。

但是，系统规模较小，必须遵循：

**少量服务、明确边界、独立部署、独立职责、避免过度拆分。**

### **8.1 服务拆分方案**
建议拆分为五个业务微服务，加一个 API 网关。

**Web 前端**

用户管理 / 短链接管理 / 数据看板 / AI 助手

**Nginx + Spring Cloud Gateway**

统一入口 / 路由 / JWT 校验 / 限流 / 跨域

**user-service**

用户与权限

**link-service**

短链接管理

**redirect-service**

短链接跳转

**analytics-service**

访问统计

**ai-service**

AI 助手 / Tool Calling / 风险辅助识别

**基础设施层**

Nacos / MySQL / Redis / RabbitMQ / OpenTelemetry

### **8.2 服务职责划分**
| 服务 | 核心职责 | 不负责的事情 |
| --- | --- | --- |
| Gateway | 统一入口、路由、认证前置校验、限流 | 核心业务处理 |
| user-service | 用户、角色、权限、登录 | 短链接业务 |
| link-service | 短链接 CRUD、短码生成、生命周期 | 跳转高频处理、统计聚合 |
| redirect-service | 短码解析、状态校验、HTTP 重定向 | AI、复杂统计 |
| analytics-service | 事件消费、访问统计、数据查询 | 短链接创建 |
| ai-service | AI 会话、模型调用、工具调用、分析报告 | 直接操作其他服务数据库 |


### **8.3 为什么必须独立拆分 Redirect Service？**
短链接跳转是系统的核心高频访问场景。

其特点：

+ 请求频率高。
+ 延迟要求严格。
+ 访问链路短。
+ Redis 缓存命中率影响性能。
+ 不应该依赖 AI 服务。
+ 不应该依赖统计聚合服务。

因此，跳转服务需要独立部署和扩缩容。

即使其他服务不可用，只要 Redis 或数据库中仍然有有效的短链接数据，跳转服务就应尽可能继续工作。

### **8.4 为什么 AI Service 必须独立？**
AI 请求具有不同于传统业务请求的特点：

+ 外部模型网络延迟不稳定。
+ Token 消耗存在成本。
+ 模型调用可能超时。
+ 请求耗时明显更长。
+ 不同模型供应商可能需要切换。
+ 需要单独进行限流和并发控制。

因此必须隔离 AI 服务，避免模型异常影响短链接核心业务。

### **8.5 服务之间的通信方式**
| 调用场景 | 通信方式 |
| --- | --- |
| Gateway → 业务服务 | HTTP |
| Link → User | HTTP / OpenFeign |
| Redirect → Link 数据查询 | 共享缓存协议，必要时内部 HTTP |
| Redirect → Analytics | RabbitMQ |
| AI → Link | OpenFeign / HTTP |
| AI → Analytics | OpenFeign / HTTP |
| Analytics → RabbitMQ | 消费消息 |
| 服务注册发现 | Nacos |


架构约束：

1. 服务之间禁止直接访问对方数据库。
2. 每个业务服务拥有自己的数据访问边界。
3. 服务间调用必须有超时设置。
4. 必须进行异常处理。
5. 对非核心依赖采用降级策略。
6. 避免循环调用。
7. 不允许同步调用链无限增长。
8. AI 服务不能成为短链接跳转的依赖。

### **8.6 微服务治理要求**
采用 Spring Cloud Alibaba 体系。

包括：

+ Nacos 服务注册与发现。
+ Nacos 配置中心。
+ Spring Cloud Gateway。
+ OpenFeign。
+ Spring Cloud LoadBalancer。
+ Sentinel 或 Resilience4j 容错治理。

注意：治理组件应根据实际版本兼容矩阵选择，不能随意混用不同 Spring Boot、Spring Cloud、Spring Cloud Alibaba 版本。

### **8.7 数据库隔离要求**
建议逻辑上独立数据库：

| 服务 | 数据库 |
| --- | --- |
| user-service | shortlink_user |
| link-service | shortlink_link |
| analytics-service | shortlink_analytics |
| ai-service | shortlink_ai |
| redirect-service | 不单独持久化核心短链接业务数据，依赖 link-service 数据副本或缓存 |


初期可以部署在同一 MySQL 实例，但必须做到：

+ 独立数据库。
+ 独立账号权限。
+ 独立数据访问层。
+ 禁止跨服务直接关联查询。
+ 禁止跨服务直接修改表。

这里需要特别说明：Redirect Service 可以通过内部接口获取短链接数据，并维护独立的 Redis 查询缓存，不需要为了形式主义而复制一份完整的业务数据库。

## **9. 核心技术架构需求**
### **9.1 技术栈基线**
| 层次 | 技术选型 | 用途 |
| --- | --- | --- |
| 开发语言 | Java 21 LTS（**JDK 21.0.x**） | 后端开发 |
| 后端框架 | **Spring Boot 3.5.10** | 微服务开发 |
| 微服务体系 | **Spring Cloud 2025.0.0** | 微服务治理 |
| 服务注册配置 | Nacos（**Spring Cloud Alibaba 2025.0.0.0**） | 注册发现、配置 |
| 网关 | Spring Cloud Gateway | 统一入口 |
| 服务调用 | OpenFeign | 同步服务调用 |
| 负载均衡 | Spring Cloud LoadBalancer | 服务负载均衡 |
| ORM | MyBatis-Plus **3.5.7** | 数据访问 |
| 数据库迁移 | Flyway（`flyway-core` + `flyway-mysql`） | 版本化建表 |
| 数据库 | MySQL 8.x（版本基线 8.0.32+） | 业务持久化 |
| 缓存 | Redis 7.x | 短链接缓存、统计辅助 |
| 消息队列 | RabbitMQ 3.13.x | 异步事件处理 |
| AI 框架 | **Spring AI 1.1.0**（`ChatClient`） | 模型接入、Tool Calling |
| AI 模型 | 可配置外部模型 API | 自然语言理解与分析 |
| 前端 | Vue 3 + TypeScript | 管理平台 |
| UI | Element Plus | 前端组件 |
| 图表 | ECharts | 统计看板 |
| 容器 | Docker | 应用容器化 |
| 编排 | Docker Compose | 本地与单机部署 |
| 反向代理 | Nginx | 流量入口 |
| 监控 | Prometheus + Grafana | 指标监控 |
| 链路追踪 | OpenTelemetry | 分布式追踪 |
| 日志 | Logback + JSON | 结构化日志 |


说明：

上述是目标技术基线，不意味着所有组件都必须在第一阶段全部启用。

**版本已锁定（D-01 决策）：** Boot 3.5.10 / Cloud 2025.0.0 / Alibaba 2025.0.0.0 / Spring AI 1.1.0 / JDK 21 / MyBatis-Plus 3.5.7，全部为 GA 且可在 Maven 中央仓库解析。原定"Spring Boot 3.2.x"无法满足 Spring AI GA（基线 Boot 3.4+），故按 SAD「以官方兼容矩阵为准」整线上调；工程侧以父 POM 为唯一事实来源。

不在本项目 V1.0 强制引入 Kubernetes、Service Mesh、Elasticsearch、Milvus 或复杂数据湖。

### **9.2 Redis 使用要求**
Redis 主要承担：

1. 短码到目标 URL 的缓存。
2. 用户登录状态辅助管理（Refresh Token 状态、用户状态缓存）。
3. 接口限流。
4. 统计去重辅助。
5. 热点统计缓存。

**V1.0 不使用 Access Token 黑名单。** 注销与用户禁用通过"撤销 Refresh Token + 用户状态缓存"实现，已签发 Access Token 在 1800 秒有效期内自然过期。若引入 Access Token 黑名单，每次鉴权都要查 Redis，与"跳转链路零额外依赖"的约束冲突，属 C3 级架构变更。

**Redis Key 命名冻结（对齐 DB Design 10.1 与服务所有权划分）：**

| Key 模式 | 使用服务 | 用途 |
| --- | --- | --- |
| `sl:link:{shortCode}` | Redirect 读 / Link 失效 | 短链接跳转缓存 |
| `sl:link:negative:{shortCode}` | Redirect | 短码不存在负缓存（短 TTL） |
| `auth:refresh:{tokenId}` | User | Refresh Token 状态缓存 |
| `auth:user:status:{userId}` | User 写 / Link、AI 读 | 用户状态缓存（用于禁用传播） |
| `ai:rate:{userId}` | AI | AI 用户级限流 |
| `ai:request:{requestId}` | AI | 短期请求状态 |

短链接缓存结构示例：

```plain
sl:link:a8Kx92B
```

Value（字段与 API Design `GET /internal/v1/links/resolve/{shortCode}` 契约、DDD `RedirectEntry` 三者完全一致）：

```plain
{
  "linkId": 10001,
  "ownerUserId": 1002,
  "shortCode": "a8Kx92B",
  "originalUrl": "https://example.com",
  "status": "ACTIVE",
  "expireAt": null,
  "deleted": false,
  "version": 1
}
```

**冲突修正说明：** 原 SRS 使用 `shortlink:code:{shortCode}` 且 Value 只有 4 个字段（缺 `ownerUserId`、`deleted`），而 DB Design 与 SAD 使用 `sl:link:{shortCode}`，TD 又使用 `shortlink:redirect:{shortCode}`。三套 Key 会直接导致 Redirect 消费缓存失效事件时删不掉正确的 Key。现以 DB Design 的 `sl:link:` 前缀为权威注册表统一，Value 字段取三处并集，并补齐 `ownerUserId`（访问事件需要）与 `deleted`（软删除判断需要）。

要求：

+ TTL 基准 300 秒并叠加随机抖动，同时受 `min(300s, expireAt - now)` 约束；永久有效链接取基准 TTL。
+ 修改后通过 Outbox 事件删除缓存，不做双写。
+ 删除、禁用、封禁后及时失效。
+ 缓存异常时具备降级能力。
+ 防止缓存穿透（负缓存）。
+ 防止热点 Key 造成单点压力。
+ 注意缓存与数据库的一致性（Cache Aside + 最终一致）。

### **9.3 RabbitMQ 使用要求**
**RabbitMQ 拓扑冻结（对齐 SAD 10.2 与 TD 8.1）：**

| 交换机 | 类型 | 路由键 | 队列 | 消费者 | DLQ |
| --- | --- | --- | --- | --- | --- |
| `link.event.exchange` | Topic | `link.visit` | `link.visit.queue` | analytics-service | `link.visit.dlq` |
| `link.cache.exchange` | Topic | `link.cache.invalidate` | `link.cache.queue` | redirect-service | `link.cache.dlq` |

**事件类型冻结（统一信封见 API Design 11.1）：**

| 事件类型 | 生产者 | 消费者 | 用途 |
| --- | --- | --- | --- |
| `LinkVisited` | redirect-service | analytics-service | 访问事件 |
| `LinkChanged` | link-service | redirect-service | 缓存失效通知 |

**冲突修正说明：**

1. 原 SRS 的 `shortlink.visit` / `visit.queue` 与 SAD、TD 的 `link.event.exchange` / `link.visit.queue` 是两套互不兼容的命名，现统一采用 SAD 拓扑（SAD 是交换机和队列的架构定义方）。
2. 原 SRS 的 `audit.queue`（操作审计）被移除。DDD 与 DB Design 已明确审计采用**各服务本地审计表**（`sys_audit_log`、`sl_link_audit_log`、`ai_request_log`），不通过 MQ 汇聚，也不存在独立审计消费者。保留该队列会制造一个无消费者的悬空队列。
3. 原 SRS 的 `ai.report.queue` 被移除。AI 运营报告在 V1.0 **同步生成**（P95 ≤ 15s，属 AI 非流式指标），接口直接返回结果，不引入异步任务队列；否则 AI 报告将需要额外的任务状态机与轮询接口，与 API Design 的报告接口契约冲突。

必须支持：

+ 消息持久化。
+ 手动 ACK。
+ 消费重试。
+ 死信队列。
+ 消息幂等。
+ 异常监控。
+ 生产者可靠投递。

# **第五部分：数据需求规格**
## **10. 核心数据模型**

> **本章定位：需求级数据视图，字段全集与 DDL 以 DB-AISLP-001 为唯一权威。**
>
> 交叉校验发现原 SRS 的表名（`user`、`role`、`short_link`、`visit_event`、`link_daily_stats` 等）与 DB Design 的 `sys_*` / `sl_*` / `ai_*` 命名体系完全不一致，且多处以 `TINYINT` 表示业务状态，与 DB Design 采用的 `VARCHAR(16)` 可读枚举冲突。本章已统一为实际物理表名与存储类型；**字段级约束、索引、外键策略、迁移脚本一律以 DB-AISLP-001 为准**，本章只保留需求侧必须表达的业务字段与口径。

**表清单与数量（与 DB Design 21.1、DDD 15.2 完全一致，共 23 张）：**

| 逻辑库 | 张数 | 表名 |
| --- | --- | --- |
| `shortlink_user` | 7 | `sys_user`、`sys_role`、`sys_user_role`、`sys_permission`、`sys_role_permission`、`sys_refresh_token`、`sys_audit_log` |
| `shortlink_link` | 6 | `sl_link`、`sl_link_tag`、`sl_link_tag_relation`、`sl_risk_record`、`sl_link_audit_log`、`sl_outbox_event` |
| `shortlink_analytics` | 5 | `sl_visit_event`、`sl_visit_pv_daily`、`sl_visit_uv_daily`、`sl_visit_source_daily`、`sl_visit_device_daily` |
| `shortlink_ai` | 5 | `ai_conversation`、`ai_message`、`ai_request_log`、`ai_token_usage`、`ai_report` |

Redirect Service 不持有任何业务表。

### **10.1 用户表 sys_user**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| username | VARCHAR(32) | 用户名，4–32 字符 |
| email | VARCHAR(128) | 邮箱 |
| password_hash | VARCHAR(255) | BCrypt 密码哈希 |
| nickname | VARCHAR(64) | 昵称，可空 |
| avatar_url | VARCHAR(512) | 头像地址，可空 |
| status | VARCHAR(16) | 用户状态：`NORMAL / DISABLED / DELETED` |
| created_at | DATETIME(3) | 创建时间 |
| updated_at | DATETIME(3) | 更新时间 |
| deleted | TINYINT | 逻辑删除 |

唯一索引：`uk_username(username)`、`uk_email(email)`；普通索引：`idx_status_created(status, created_at)`。

### **10.2 角色表 sys_role**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| role_code | VARCHAR(64) | 角色编码，初始值 `ROLE_USER`、`ROLE_ADMIN` |
| role_name | VARCHAR(64) | 角色名称 |
| description | VARCHAR(255) | 描述 |

唯一索引：`uk_role_code(role_code)`。

### **10.3 用户角色关联表 sys_user_role**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| user_id | BIGINT | 用户 ID |
| role_id | BIGINT | 角色 ID |

唯一索引：`uk_user_role(user_id, role_id)`。

### **10.4 权限表 sys_permission**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| permission_code | VARCHAR(128) | 权限编码 |
| permission_name | VARCHAR(128) | 权限名称 |
| description | VARCHAR(255) | 权限描述 |

唯一索引：`uk_permission_code(permission_code)`。

### **10.5 角色权限关联表 sys_role_permission**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| role_id | BIGINT | 角色 ID |
| permission_id | BIGINT | 权限 ID |

唯一索引：`uk_role_permission(role_id, permission_id)`。

### **10.5.1 Refresh Token 表 sys_refresh_token**
**本章补充说明：** 原 SRS 第 10 章遗漏了 Refresh Token 持久化表，而 7.1.2 已冻结"Refresh Token 轮换 + 可撤销"，DB Design 4.7 与 DDD 5.6 也都有该认证模型。若不补齐，表清单将只有 22 张，与 DB/DDD 的 23 张不一致。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| token_id | VARCHAR(64) | Token 唯一标识（对客户端不透明，用于缓存 Key `auth:refresh:{tokenId}`） |
| user_id | BIGINT | 用户 ID |
| token_hash | VARCHAR(255) | Token 哈希，**不存明文** |
| expires_at | DATETIME(3) | 过期时间（签发时 + 604800 秒） |
| revoked | TINYINT | 是否撤销（0 否 / 1 是） |
| created_at | DATETIME(3) | 创建时间 |
| last_used_at | DATETIME(3) | 最后使用时间（轮换时更新） |

索引：`UNIQUE INDEX uk_token_id(token_id)`、`INDEX idx_user_revoked(user_id, revoked)`、`INDEX idx_expires_at(expires_at)`。

轮换规则：每次刷新时旧记录置 `revoked = 1` 并插入新记录；同一 `token_id` 被重复使用时，视为令牌泄露，撤销该用户全部 Refresh Token。

### **10.6 短链接表 sl_link**
核心业务表。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| user_id | BIGINT | 创建用户 |
| short_code | VARCHAR(16) | 短码（`COLLATE utf8mb4_0900_bin`，大小写敏感） |
| original_url | VARCHAR(2048) | 原始 URL |
| title | VARCHAR(128) | 标题 |
| description | VARCHAR(512) | 描述 |
| group_name | VARCHAR(64) | 分组名称（V1.0 为普通属性，无独立分组表） |
| status | VARCHAR(16) | 链接状态：`ACTIVE / DISABLED / EXPIRED / BLOCKED / DELETED` |
| expire_at | DATETIME(3) | 过期时间，NULL 表示永久有效 |
| deleted | TINYINT | 逻辑删除 |
| version | INT | 乐观锁版本 |
| created_at | DATETIME(3) | 创建时间 |
| updated_at | DATETIME(3) | 更新时间 |

索引：

```plain
UNIQUE INDEX uk_short_code(short_code);
INDEX idx_user_created(user_id, created_at, id);
INDEX idx_user_status_created(user_id, status, created_at, id);
INDEX idx_user_group_created(user_id, group_name, created_at, id);
INDEX idx_expire_at(expire_at);
```

**`group_name` 补齐说明：** 原 SRS 在创建入参与列表筛选中都要求 `groupName`，但第 10.6 节字段表中却没有该列，DDD 6.8 与 DB Design 5.2.4 都按"普通属性"落地。现补入字段表，保持三处一致。

### **10.7 短链接标签表 sl_link_tag / sl_link_tag_relation**
`sl_link_tag`（标签聚合根，归属 Link Service）

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| user_id | BIGINT | 标签所属用户 |
| tag_name | VARCHAR(32) | 标签名称 |
| created_at | DATETIME(3) | 创建时间 |
| updated_at | DATETIME(3) | 更新时间 |

唯一索引：`uk_user_tag_name(user_id, tag_name)`（同一用户下标签名唯一，不同用户可重名）。

`sl_link_tag_relation`（链接与标签关联）

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| link_id | BIGINT | 短链接 ID |
| tag_id | BIGINT | 标签 ID |
| created_at | DATETIME(3) | 创建时间 |

唯一索引：`uk_link_tag(link_id, tag_id)`；普通索引：`idx_tag_id(tag_id)`。

### **10.8 访问事件表 sl_visit_event**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| event_id | VARCHAR(64) | 事件唯一 ID（幂等键） |
| link_id | BIGINT | 短链接 ID |
| owner_user_id | BIGINT | 事件发生时的链接所有者快照 |
| event_time | DATETIME(3) | 访问发生时间（UTC） |
| visitor_hash | VARCHAR(128) | 匿名访客标识（UV 去重） |
| ip_hash | VARCHAR(128) | 匿名 IP 标识 |
| referer | VARCHAR(1024) | 来源地址（清洗后） |
| source_type | VARCHAR(32) | 来源分类：`DIRECT/SEARCH/SOCIAL/REFERRAL/OTHER` |
| device_type | VARCHAR(32) | 设备类型：`DESKTOP/MOBILE/TABLET/BOT/UNKNOWN` |
| browser | VARCHAR(64) | 浏览器 |
| os | VARCHAR(64) | 操作系统 |
| created_at | DATETIME(3) | 入库时间 |

唯一索引：`uk_event_id(event_id)`；普通索引：`idx_link_time(link_id, event_time)`、`idx_owner_time(owner_user_id, event_time)`、`idx_event_time(event_time)`。

**字段修正说明：** 原 SRS 使用 `short_link_id`、`visitor_id`、`visit_time` 三个字段名，分别与 DB Design 的 `link_id`、`visitor_hash`、`event_time` 不一致；且缺少 `owner_user_id`、`source_type` 两列（统计隔离与来源聚合必需）。现已统一为物理字段名并补齐缺列。

建议按照时间进行归档或分区的设计预留，但初始数据规模不大时无需立即引入复杂分库分表。

### **10.9 日 PV 统计表 sl_visit_pv_daily**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| link_id | BIGINT | 短链接 ID |
| owner_user_id | BIGINT | 链接所有者 |
| stat_date | DATE | 统计日期（按 UTC+08:00 计算） |
| pv | BIGINT UNSIGNED | 访问量 |
| created_at | DATETIME(3) | 创建时间 |
| updated_at | DATETIME(3) | 更新时间 |

唯一约束：`uk_link_date(link_id, stat_date)`；普通索引：`idx_owner_date(owner_user_id, stat_date)`。

**表拆分说明：** 原 SRS 的 `link_daily_stats` 同时承载 PV 与 UV，但 DB Design 将其拆为 `sl_visit_pv_daily`（PV 聚合）与 `sl_visit_uv_daily`（UV 去重明细）两张表。UV 必须依赖去重明细行才能保证幂等，无法在单一 `uv` 计数列上安全去重。现统一采用 DB Design 的两表结构。

### **10.9.1 日 UV 去重表 sl_visit_uv_daily**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| link_id | BIGINT | 短链接 ID |
| stat_date | DATE | 统计日期 |
| visitor_hash | VARCHAR(128) | 匿名访客标识 |
| created_at | DATETIME(3) | 首次访问时间 |

唯一约束：`uk_link_date_visitor(link_id, stat_date, visitor_hash)`；普通索引：`idx_stat_date(stat_date)`。

UV 数值由该表唯一索引冲突结果推导，不再单独维护冗余 `uv` 计数列，避免"去重明细与计数值不一致"。

### **10.10 来源统计表 sl_visit_source_daily**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| link_id | BIGINT | 短链接 ID |
| owner_user_id | BIGINT | 链接所有者 |
| stat_date | DATE | 统计日期 |
| source_type | VARCHAR(32) | 来源分类枚举 |
| source_domain | VARCHAR(255) | 来源域名（空串表示无域名） |
| pv | BIGINT UNSIGNED | 来源 PV |
| uv | BIGINT UNSIGNED | 来源 UV（首次来源归因） |
| created_at | DATETIME(3) | 创建时间 |
| updated_at | DATETIME(3) | 更新时间 |

唯一约束：`uk_link_date_source(link_id, stat_date, source_type, source_domain)`。

### **10.11 设备统计表 sl_visit_device_daily**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| link_id | BIGINT | 短链接 ID |
| owner_user_id | BIGINT | 链接所有者 |
| stat_date | DATE | 统计日期 |
| device_type | VARCHAR(32) | 设备类型枚举 |
| browser | VARCHAR(64) | 浏览器 |
| os | VARCHAR(64) | 操作系统 |
| pv | BIGINT UNSIGNED | 设备 PV |
| uv | BIGINT UNSIGNED | 设备 UV |
| created_at | DATETIME(3) | 创建时间 |
| updated_at | DATETIME(3) | 更新时间 |

唯一约束：`uk_link_date_device(link_id, stat_date, device_type, browser, os)`。

### **10.12 AI 会话表 ai_conversation**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| conversation_id | VARCHAR(64) | 会话业务 ID |
| user_id | BIGINT | 用户 ID |
| title | VARCHAR(128) | 会话标题 |
| status | VARCHAR(16) | 状态：`ACTIVE / ARCHIVED` |
| created_at | DATETIME(3) | 创建时间 |
| updated_at | DATETIME(3) | 更新时间 |

唯一索引：`uk_conversation_id(conversation_id)`。

### **10.13 AI 消息表 ai_message**
| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| message_id | VARCHAR(64) | 消息业务 ID |
| conversation_id | VARCHAR(64) | 会话 ID |
| role | VARCHAR(16) | `SYSTEM / USER / ASSISTANT / TOOL` |
| content | MEDIUMTEXT | 消息内容 |
| content_type | VARCHAR(16) | `TEXT / TOOL_CALL / LINK_SUGGESTION` |
| structured_content | JSON | 结构化内容（AI 创建建议等） |
| suggestion_id | VARCHAR(64) | 关联的创建建议 ID，可空 |
| tool_name | VARCHAR(128) | 工具名称 |
| tool_call_id | VARCHAR(128) | 工具调用 ID |
| token_count | INT | Token 数量 |
| sequence_no | BIGINT | 会话内消息序号 |
| created_at | DATETIME(3) | 创建时间 |

唯一索引：`uk_message_id(message_id)`、`uk_conversation_sequence(conversation_id, sequence_no)`；普通索引：`idx_conversation_time(conversation_id, created_at)`、`idx_suggestion_id(suggestion_id)`。

**`suggestion_id` 落地说明：** AI 智能创建必须满足"建议 → 用户确认 → Link Service 创建"的闭环，且 DB Design 不新增 `ai_link_suggestion` 表（TD 11.4 已明确）。因此建议的结构化内容与状态以 `structured_content`（JSON）承载、以 `suggestion_id` 建立索引关联，`ai_request_log.suggestion_id` 记录执行结果。这样既不新增表，也不把状态机埋在不可查询的纯文本里。

### **10.14 AI 调用记录表 ai_request_log / ai_token_usage**
`ai_request_log`（模型与工具调用记录，一次 AI 请求一行）

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| request_id | VARCHAR(64) | AI 请求 ID |
| user_id | BIGINT | 用户 ID |
| conversation_id | VARCHAR(64) | 会话 ID，可空 |
| suggestion_id | VARCHAR(64) | 关联建议 ID，可空 |
| call_type | VARCHAR(32) | `MODEL / TOOL` |
| provider | VARCHAR(64) | 模型供应商 |
| model_name | VARCHAR(128) | 模型名称 |
| tool_name | VARCHAR(128) | 工具名称 |
| status | VARCHAR(16) | `SUCCESS / FAILURE` |
| duration_ms | BIGINT | 调用耗时 |
| error_code | VARCHAR(64) | 错误码 |
| error_message | VARCHAR(1024) | 脱敏错误信息 |
| trace_id | VARCHAR(64) | Trace ID |
| created_at | DATETIME(3) | 创建时间 |

唯一索引：`uk_request_id(request_id)`。

`ai_token_usage`（Token 与费用，一次模型调用一行，与请求是一对多）

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| call_id | VARCHAR(64) | 模型调用 ID（唯一） |
| request_id | VARCHAR(64) | 所属 AI 请求 ID |
| user_id | BIGINT | 用户 ID |
| provider | VARCHAR(64) | 供应商 |
| model_name | VARCHAR(128) | 模型名称 |
| prompt_tokens | BIGINT UNSIGNED | 输入 Token |
| completion_tokens | BIGINT UNSIGNED | 输出 Token |
| total_tokens | BIGINT UNSIGNED | 总 Token |
| estimated_cost | DECIMAL(18,8) | 估算费用 |
| currency | VARCHAR(8) | 币种 |
| created_at | DATETIME(3) | 创建时间 |

唯一索引：`uk_call_id(call_id)`；普通索引：`idx_user_time(user_id, created_at)`、`idx_request_id(request_id)`。

**表拆分与粒度说明：** 原 SRS 只有一张 `ai_call_log`，把调用日志与 Token 计费混在同一张表；且 `request_id` 若作为唯一键，会丢失"一次请求多次模型调用"的用量明细（TD 11.9 已指出该问题）。现统一拆为 `ai_request_log`（请求级，`request_id` 唯一）与 `ai_token_usage`（调用级，`call_id` 唯一），彻底消除粒度冲突。

### **10.15 风险记录表 sl_risk_record**
**权威归属：Link Service。** 该表位于 `shortlink_link` 库，不属于 Analytics Service。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| risk_record_id | VARCHAR(64) | 风险记录业务 ID |
| link_id | BIGINT | 关联短链接 ID，可空（允许创建前产生） |
| user_id | BIGINT | 发起用户 ID |
| original_url_hash | VARCHAR(128) | URL 摘要（不重复存明文） |
| risk_level | VARCHAR(16) | `LOW / MEDIUM / HIGH` |
| risk_score | DECIMAL(6,4) | 风险分值，可空 |
| risk_source | VARCHAR(16) | `RULE / AI / MANUAL` |
| reason | VARCHAR(1024) | 风险原因 |
| evidence | JSON | 结构化证据 |
| review_status | VARCHAR(16) | `PENDING / APPROVED / REJECTED / BLOCKED` |
| reviewer_id | BIGINT | 复核管理员 |
| review_comment | VARCHAR(1024) | 复核意见 |
| reviewed_at | DATETIME(3) | 复核时间 |
| created_at | DATETIME(3) | 创建时间 |
| updated_at | DATETIME(3) | 更新时间 |

唯一索引：`uk_risk_record_id(risk_record_id)`；普通索引：`idx_link_created(link_id, created_at)`、`idx_user_created(user_id, created_at)`、`idx_review_status_created(review_status, created_at)`、`idx_risk_level_created(risk_level, created_at)`。

**归属修正说明：** 原 SRS 未明确风险表归属，SAD 早期把 `/api/v1/admin/risks/**` 路由到 Analytics Service。DDD 21.3、DB Design 6.1、API Design 4.2 与 TD 20.1 均已判定风险记录归 Link Service。现从需求层予以确认：**风险记录的写入、查询、复核全部由 Link Service 承担，Analytics Service 不再持有任何风险数据。**

### **10.16 审计日志表（分服务独立）**
V1.0 **不存在跨服务共享的 `operation_log` 表**。审计数据按数据所有权分散存储：

| 审计范围 | 物理表 | 归属服务 |
| --- | --- | --- |
| 登录、注销、密码变更、Token 刷新、用户状态变更 | `sys_audit_log` | User |
| 短链接创建、修改、删除、启用、禁用、封禁、解封、风险复核 | `sl_link_audit_log` | Link |
| AI 会话、工具调用、模型调用 | `ai_request_log` / `ai_message` | AI |

`sl_link_audit_log` 字段：`id`、`operator_id`、`link_id`、`operation_type`、`before_data`(JSON)、`after_data`(JSON)、`result`、`trace_id`、`created_at`。

`sys_audit_log` 字段：`id`、`user_id`、`operation_type`、`result`、`source_ip_hash`、`user_agent`、`detail`(JSON)、`created_at`。

**修正说明：** 原 SRS 设计单张 `operation_log` 承载全平台审计，与"禁止跨服务写同一张表"的微服务数据自治约束直接冲突，也没有任何服务能合法拥有它。现改为分服务本地审计表；统一审计查询如需实现，通过既有服务 API 聚合，不做跨库 JOIN。

**补充：Link Service Outbox 表 `sl_outbox_event`**

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | BIGINT | 主键 |
| event_id | VARCHAR(64) | 事件唯一 ID |
| aggregate_type | VARCHAR(64) | 聚合类型（`Link`） |
| aggregate_id | BIGINT | 聚合 ID |
| event_type | VARCHAR(64) | 事件类型 |
| payload | JSON | 事件载荷 |
| status | VARCHAR(16) | `PENDING / PUBLISHED / FAILED` |
| retry_count | INT | 重试次数 |
| next_retry_at | DATETIME(3) | 下次重试时间 |
| created_at | DATETIME(3) | 创建时间 |
| published_at | DATETIME(3) | 发布成功时间 |

唯一索引：`uk_event_id(event_id)`。

### **10.17 数据库设计约束**
1. 每个服务只能维护自己的业务表。
2. 禁止跨服务数据库关联查询。
3. 主键统一使用 BIGINT。
4. 时间统一使用明确的 UTC 或带时区转换策略；统计日期按 UTC+08:00 计算。
5. 数据库必须设置合理索引。
6. 重要数据不能只保存在 Redis。
7. 统计数据必须有幂等保障。
8. 业务删除采用逻辑删除或明确的生命周期清理策略。
9. 所有敏感数据必须按照安全要求保护。
10. 数据库表结构需要通过版本化迁移工具管理（Flyway）。
11. 状态类字段统一使用 `VARCHAR(16)` 可读枚举，不使用魔法数字 `TINYINT`。
12. 短码列必须使用大小写敏感比较规则（`utf8mb4_0900_bin`）。


# **第六部分：非功能性需求规格**
## **11. 性能需求**
### **11.1 核心性能目标**
本项目属于小型系统，采用一组可测试、可验证的初始性能指标，而不是直接按照大型互联网平台的规模设计。

以下均为 V1.0 目标值，正式验收时需要在约定的硬件、数据量和测试环境下验证。

| 指标 | 目标 |
| --- | --- |
| 短链接跳转 P95 | ≤ 100ms |
| 短链接跳转 P99 | ≤ 200ms |
| 普通业务查询 P95 | ≤ 500ms |
| 短链接创建 P95 | ≤ 800ms（不含外部 AI 调用） |
| AI 请求 | 首 Token 时间 P95 ≤ 5s，具体取决于模型供应商 |
| AI 非流式请求 | 目标 P95 ≤ 15s，超时可配置 |
| 短链接跳转并发 | 初始目标 200 QPS |
| 普通业务并发 | 初始目标 50 QPS |
| 错误率 | 正常负载下低于 1% |
| 统计更新延迟 | P95 ≤ 10s |


说明：

+ QPS 是初始容量目标，不代表已经实现的性能。
+ 性能验收必须明确测试环境、缓存命中率、数据规模。
+ AI 外部模型延迟不能与内部服务延迟混为一谈。
+ 短链接跳转性能必须单独压测。

### **11.2 性能优化要求**
短链接跳转：

+ Redis 优先查询。
+ 数据库回源。
+ 热点缓存。
+ 合理连接池。
+ 避免同步调用。
+ 避免复杂 SQL。
+ 使用 HTTP 302。

统计：

+ 异步消息处理。
+ 批量写入。
+ 聚合统计。
+ 合理索引。
+ 避免每次跳转都同步写入多张统计表。

AI：

+ 模型调用超时控制。
+ 最大 Token 限制。
+ 用户级并发限制。
+ 缓存适合缓存的结果。
+ 控制上下文长度。
+ 限制工具调用次数。

## **12. 可用性与可靠性需求**
### **12.1 系统可用性**
V1.0 目标：

+ 核心短链接服务月度可用性目标：99.5%。
+ AI 服务异常不得影响短链接跳转。
+ 统计服务异常不得阻断正常跳转。
+ 单个服务异常不能导致所有微服务整体不可用。

单机 Docker Compose 部署不具备真正的高可用能力，因此 99.5% 是设计目标，不能将其当作单机环境的实际保证。

### **12.2 服务容错**
要求：

1. 服务间调用设置连接超时。
2. 服务间调用设置读取超时。
3. 对暂时性错误采用有限重试。
4. 对持续失败的服务进行熔断。
5. 对非核心功能提供降级。
6. 避免级联故障。
7. 限制线程池和连接池资源。
8. 监控消息积压。

### **12.3 数据可靠性**
要求：

+ 重要业务数据持久化。
+ 数据库定期备份。
+ 消息队列持久化。
+ 消费失败重试。
+ 统计数据可以重新聚合。
+ 重要业务操作具备审计记录。
+ 数据恢复必须经过验证。

## **13. 安全需求**
### **13.1 身份认证**
+ 使用 HTTPS。
+ 使用 JWT 或其他可靠的 Token 机制。
+ Token 设置过期时间。
+ Refresh Token 具备安全轮换机制。
+ 敏感接口必须认证。
+ 管理员接口必须额外授权。

### **13.2 权限控制**
+ RBAC 权限模型。
+ 服务端身份校验。
+ 数据资源归属校验。
+ 管理员权限隔离。
+ 防止 IDOR（不安全直接对象引用）。

### **13.3 URL 安全**
这是短链接平台必须重点考虑的安全问题。

需要防范：

1. 恶意钓鱼链接。
2. 恶意跳转。
3. 非法协议。
4. SSRF。
5. URL 混淆。
6. 域名欺骗。
7. 短码枚举。
8. 恶意批量创建。
9. 垃圾链接传播。

重要约束：

**短链接服务本身不应主动请求用户提供的目标 URL。**

仅存储和重定向 URL 与主动抓取 URL 是两种不同的安全行为。

如果未来增加网站内容抓取、截图、网页扫描等功能，必须单独设计 SSRF 防护，包括：

+ 禁止访问 localhost。
+ 禁止访问内网网段。
+ 禁止访问云元数据地址。
+ DNS 解析后校验目标 IP。
+ 防止 DNS Rebinding。
+ 禁止不受控制的重定向跟随。
+ 限制访问协议。
+ 限制响应大小和超时时间。

### **13.4 API 安全**
+ 参数校验。
+ SQL 注入防护。
+ XSS 防护。
+ CSRF 风险控制。
+ 接口限流。
+ 防重放。
+ 敏感数据脱敏。
+ 错误信息不暴露内部堆栈。

### **13.5 AI 安全**
AI 系统增加了传统业务没有的风险。

必须考虑：

| 风险 | 防护方案 |
| --- | --- |
| Prompt Injection | 明确系统指令边界，限制工具权限 |
| 越权工具调用 | 工具执行前进行服务端鉴权 |
| 参数注入 | JSON Schema + 业务校验 |
| 模型幻觉 | 业务数据以数据库查询结果为准 |
| 敏感数据泄露 | 数据脱敏、最小化上下文 |
| 恶意 URL | 确定性规则优先 |
| 无限工具调用 | 最大调用次数和超时 |
| 模型 API Key 泄露 | 环境变量或密钥管理 |
| 费用失控 | 用户级配额和成本统计 |
| 外部模型不可用 | 超时、熔断、降级 |


尤其注意：

AI 不拥有天然的业务权限。

即使 AI 判断用户想删除某个短链接，也不能绕过用户确认和后端授权。

本项目 V1.0 只允许 AI 进行查询型工具调用和经过用户确认的创建建议提交，不开放自动删除、自动封禁等高风险操作。

## **14. 可维护性与可扩展性需求**
### **14.1 代码规范**
统一：

+ 包命名规范。
+ 类命名规范。
+ 接口命名规范。
+ 异常处理规范。
+ 日志规范。
+ DTO/VO/Entity 分层。
+ 统一返回结构。
+ 统一错误码。
+ 参数校验。
+ API 文档。

### **14.2 工程结构**
推荐：

```plain
ai-shortlink-platform/
│
├── docs/
│   ├── SRS.md
│   ├── architecture.md
│   ├── database-design.md
│   ├── api-design.md
│   ├── deployment.md
│   └── testing.md
│
├── backend/
│   ├── gateway/
│   ├── user-service/
│   ├── link-service/
│   ├── redirect-service/
│   ├── analytics-service/
│   ├── ai-service/
│   │
│   ├── common/
│   │   ├── common-core/
│   │   ├── common-web/
│   │   ├── common-security/
│   │   ├── common-redis/
│   │   ├── common-mq/
│   │   └── common-observability/
│   │
│   └── pom.xml
│
├── frontend/
│   ├── src/
│   ├── package.json
│   └── vite.config.ts
│
├── deploy/
│   ├── docker-compose.yml
│   ├── mysql/
│   ├── redis/
│   ├── rabbitmq/
│   ├── nacos/
│   └── nginx/
│
├── scripts/
│   ├── init.sql
│   ├── start.sh
│   ├── stop.sh
│   └── health-check.sh
│
└── README.md
```

### **14.3 可扩展要求**
未来允许扩展：

+ 自定义域名。
+ 多租户。
+ 团队空间。
+ 二维码。
+ 营销活动。
+ 高级统计。
+ 多模型供应商。
+ 多种 AI 工具。
+ 企业级风控。

但扩展不能破坏已有核心业务接口。

## **15. 可观测性需求**
### **15.1 日志**
每个服务必须具备：

+ 业务日志。
+ 错误日志。
+ 访问日志。
+ 审计日志。
+ AI 调用日志。

日志统一包含：

```plain
timestamp
level
serviceName
traceId
spanId
requestId
userId
operation
duration
result
errorCode
```

**`traceId` 与 `requestId` 的区别（冻结，避免全链路混用）：**

| 字段 | 语义 | 生成方 | 传递方式 |
| --- | --- | --- | --- |
| `traceId` | 跨服务调用链 ID，同一次用户请求在全部服务中保持一致 | Gateway 或入口服务 | HTTP Header `X-Trace-Id`、MQ 消息头；同时回写到响应体 `traceId` 字段 |
| `requestId` | 单个服务内部的处理单元 ID，一次 HTTP 请求或一次消息消费一个 | 各服务本地生成 | 仅用于日志与审计，不进入统一响应体；持久化到审计表的 `request_id` 列 |

**统一响应体只使用 `traceId`，不使用 `requestId`**（与 API Design 3.2 一致）。审计表保留 `request_id` 用于问题定位，两者不可互换。

不得在普通日志中打印：

+ 用户密码。
+ 完整 JWT。
+ API Key。
+ 完整敏感个人信息。

### **15.2 指标监控**
监控：

**业务指标**

+ 短链接创建数量。
+ 短链接跳转次数。
+ PV。
+ UV。
+ 链接创建失败次数。
+ 风险拦截次数。
+ AI 请求数量。
+ AI Token 消耗。
+ AI 请求费用估算。

**技术指标**

+ CPU。
+ 内存。
+ JVM 堆内存。
+ GC。
+ HTTP QPS。
+ HTTP 响应时间。
+ HTTP 错误率。
+ Redis 命中率。
+ MySQL 连接池。
+ MQ 消息积压。
+ 消费失败率。

### **15.3 链路追踪**
核心链路：

```plain
Gateway
   │
   ▼
Link Service
   │
   ▼
Redis / MySQL
```

AI 链路：

```plain
Gateway
   │
   ▼
AI Service
   │
   ▼
LLM
   │
   ▼
Tool Calling
   │
   ▼
Analytics Service
```

异步访问统计链路需要使用事件 ID、Trace Context 等机制关联生产和消费过程。

# **第七部分：接口需求规格**

> **本部分与 API-AISLP-001 的职责边界：** 本章只表达"需要哪些接口能力与调用约束"；**请求/响应字段、参数校验、错误码清单、示例报文以 API-AISLP-001 为唯一权威**。二者路径、方法、错误码必须逐条一致。

## **16. API 设计规范**
### **16.1 统一接口规范**
统一前缀：

```plain
/api/v1
```

**统一成功响应（六文档冻结口径）：**

```plain
{
  "success": true,
  "code": "SUCCESS",
  "message": "操作成功",
  "data": {},
  "traceId": "01JEXAMPLETRACE",
  "timestamp": "2026-12-05T10:00:00Z"
}
```

**统一分页响应：**

```plain
{
  "success": true,
  "code": "SUCCESS",
  "message": "查询成功",
  "data": {
    "records": [],
    "page": 1,
    "size": 20,
    "total": 0,
    "pages": 0
  },
  "traceId": "01JEXAMPLETRACE",
  "timestamp": "2026-12-05T10:00:00Z"
}
```

**统一错误响应：**

```plain
{
  "success": false,
  "code": "LINK_NOT_FOUND",
  "message": "短链接不存在",
  "data": null,
  "traceId": "01JEXAMPLETRACE",
  "timestamp": "2026-12-05T10:00:00Z"
}
```

**响应结构冲突修正说明：** 原 SRS 定义的是 `{code: 200(数字), message, data, requestId}`，而 API Design 定义的是 `{success, code(字符串), message, data, traceId, timestamp}`。两者在字段名（`requestId` vs `traceId`）、字段数量、`code` 类型（数字 vs 字符串）上全部不同，前端无法同时兼容。现统一采用 API Design 的结构，并说明理由：字符串错误码可稳定表达业务分支，`success` 可避免前端依赖 HTTP 200 判断业务成功。

**分页参数统一：** 请求使用 `page`（从 1 开始）与 `size`（默认 20，上限 100）；响应返回 `records / page / size / total / pages`。原 SRS 使用 `pageSize` 且不返回 `pages`，现统一为 `size` + `pages`。

约束：

+ HTTP 状态码表达 HTTP 层结果。
+ 业务错误码表达业务失败原因。
+ 错误信息不得暴露内部异常。
+ API 必须提供 OpenAPI 文档。
+ 分页接口统一参数和返回格式。

## **17. 用户服务接口**
| 方法 | 接口 | 说明 |
| --- | --- | --- |
| POST | /api/v1/auth/register | 注册 |
| POST | /api/v1/auth/login | 登录 |
| POST | /api/v1/auth/refresh | 刷新 Token |
| POST | /api/v1/auth/logout | 注销 |
| GET | /api/v1/auth/me | 当前身份摘要（含角色与权限） |
| GET | /api/v1/users/me | 当前用户资料 |
| PUT | /api/v1/users/me | 修改个人资料 |
| PUT | /api/v1/users/me/password | 修改密码（校验旧密码，成功后撤销全部 Refresh Token） |

**`/auth/me` 与 `/users/me` 的职责区分（消除重复）：** 原 SRS 只列了 `/users/me`，API Design 只列了 `/auth/me`，两者都叫"当前用户信息"。现冻结：`/auth/me` 返回**身份与授权摘要**（`userId`、`username`、`roles`、`permissions`、`status`），`/users/me` 返回**用户资料**（`email`、`nickname`、`avatarUrl`、`createdAt`、`status`）。二者数据源相同但契约职责不同，前端不做重复请求。

**`GET /users/me/permissions` 已移除：** 权限清单唯一来源为 `/auth/me`。原接口表同时提供两个权限出口，会导致前端缓存刷新时机不一致时出现权限错乱。

**修改密码**通过独立子资源 `PUT /api/v1/users/me/password` 实现（校验旧密码 → 更新 `password_hash` → 撤销该用户全部 Refresh Token），保留在用户资料域内，不再单列一章。该端点是 FR-USER-003 的必需交付项，API Design 5.2.2 给出完整契约。

管理员：

| 方法 | 接口 | 说明 |
| --- | --- | --- |
| GET | /api/v1/admin/users | 用户列表 |
| GET | /api/v1/admin/users/{userId} | 用户详情 |
| PUT | /api/v1/admin/users/{userId}/status | 修改用户状态 |
| PUT | /api/v1/admin/users/{userId}/roles | 修改用户角色 |
| GET | /api/v1/roles | 角色列表 |
| POST | /api/v1/roles | 创建角色 |
| PUT | /api/v1/roles/{roleId} | 修改角色 |
| DELETE | /api/v1/roles/{roleId} | 删除角色 |
| GET | /api/v1/permissions | 权限列表 |
| POST | /api/v1/roles/{roleId}/permissions | 分配角色权限 |

**占位符修正：** 原 SRS 表格中的路径占位符（`{userId}`、`{linkId}` 等）在导出时全部丢失，出现 `/api/v1/admin/users/`、`/api/v1/admin/users//status` 这类不可直接实现的路径。现全部补回路径变量。

## **18. 短链接服务接口**
| 方法 | 接口 | 说明 |
| --- | --- | --- |
| POST | /api/v1/links | 创建短链接 |
| GET | /api/v1/links | 当前用户短链接分页列表 |
| GET | /api/v1/links/{linkId} | 查询详情 |
| GET | /api/v1/links/code/{shortCode} | 按短码查询管理详情 |
| PUT | /api/v1/links/{linkId} | 修改短链接 |
| DELETE | /api/v1/links/{linkId} | 删除短链接（逻辑删除） |
| PUT | /api/v1/links/{linkId}/enable | 启用 |
| PUT | /api/v1/links/{linkId}/disable | 禁用 |
| PUT | /api/v1/links/{linkId}/tags | 设置短链接标签 |
| GET | /api/v1/tags | 查询当前用户标签 |
| POST | /api/v1/tags | 创建标签 |
| PUT | /api/v1/tags/{tagId} | 修改标签 |
| DELETE | /api/v1/tags/{tagId} | 删除标签 |

**接口修正说明：**

1. 原 SRS 的 `GET /api/v1/links/{linkId}/stats` 被移除。短链接统计属于 Analytics Service 的统计查询职责（`GET /api/v1/analytics/links/{linkId}`），若在 Link Service 再暴露一个同义接口，会出现两个服务对"PV/UV 数值"负责，违反单一权威数据源约束。
2. 补齐标签接口。原 SRS 在创建请求中支持标签，但没有任何标签管理接口，DDD 6.7 与 DB Design 5.3/5.4 都有 Tag 聚合与表结构，API Design 6.5 也有接口定义。现从需求层补齐，保持四份文档一致。

创建接口请求：

```plain
{
  "originalUrl": "https://example.com/activity",
  "customCode": "spring-2027",
  "title": "春季活动",
  "description": "春季推广活动",
  "groupName": "春季营销",
  "tagIds": [101, 102],
  "expireAt": "2027-03-31T23:59:59Z"
}
```

**请求体修正说明：** 原 SRS 用 `tags: ["活动","推广"]`（标签**名称**数组），而 API Design 与 DB Design 用 `tagIds: [101,102]`（标签 **ID** 数组），且 `sl_link_tag_relation` 只存 `tag_id`。用名称传参会导致"名称→ID"的隐式推断与并发生成重复标签。现统一为 `tagIds`，并通过 `POST /api/v1/tags` 先创建标签。

## **19. 短链接跳转接口**
| 方法 | 接口 | 说明 |
| --- | --- | --- |
| GET | /{shortCode} | 短链接跳转（不经过 API Gateway） |


注意：

跳转域名与管理 API 域名分离。

```plain
s.example.com/a8Kx92B      → Nginx → Redirect Service
api.example.com/api/v1/links → Nginx → API Gateway → Link Service
```

短链接跳转流量不经过 API Gateway，直接由 Nginx 转发到 Redirect Service，避免管理 API 的通用鉴权、路由、限流链污染高频跳转链路。Redirect Service 自身仍执行短码格式校验、状态校验与过期校验。

## **20. 统计服务接口**
| 方法 | 接口 | 说明 |
| --- | --- | --- |
| GET | /api/v1/analytics/overview | 当前用户统计总览 |
| GET | /api/v1/analytics/trend | PV/UV 趋势 |
| GET | /api/v1/analytics/source | 来源分布 |
| GET | /api/v1/analytics/device | 设备分布 |
| GET | /api/v1/analytics/links/{linkId} | 单链接统计 |
| GET | /api/v1/analytics/links | 批量链接统计（`linkIds`，最多 100 个，供列表页展示 PV/UV） |
| GET | /api/v1/analytics/links/{linkId}/visits | 单链接访问明细 |

支持查询参数：

```plain
startDate
endDate
linkId
metric        （PV / UV）
page
size
```

时间范围必须设置上限（默认上限 366 天），避免用户提交超大范围的统计查询。

**接口修正说明：**

1. 原 SRS 用复数路径 `/analytics/sources`、`/analytics/devices`，API Design 用单数 `/analytics/source`、`/analytics/device`。现统一为**单数**（与 API Design 契约一致），因为这两个接口返回的是"单一维度的分布结果"，不是资源集合。
2. 原 SRS 的 `/analytics/top-links` 被移除。热门短链接已包含在 `/analytics/overview` 响应的 `topLinks` 字段中（API Design 8.2），单列一个接口会造成两处实现同一聚合查询。若后续需要独立分页的 TopN，须以 C2 变更单独立项。
3. 原 SRS 的 `/analytics/visits`（全局访问明细）改为 `/analytics/links/{linkId}/visits`（单链接访问明细），与 API Design 8.5 一致。全局明细查询缺少明确的资源归属边界，容易演变为越权查询入口。
4. 参数 `shortLinkId` 统一改为 `linkId`，`pageSize` 统一改为 `size`。

## **21. AI 服务接口**
| 方法 | 接口 | 说明 |
| --- | --- | --- |
| POST | /api/v1/ai/conversations | 创建会话 |
| GET | /api/v1/ai/conversations | 会话列表 |
| GET | /api/v1/ai/conversations/{conversationId} | 会话详情 |
| GET | /api/v1/ai/conversations/{conversationId}/messages | 消息历史 |
| DELETE | /api/v1/ai/conversations/{conversationId} | 删除/关闭会话 |
| POST | /api/v1/ai/chat | 非流式对话 |
| POST | /api/v1/ai/chat/stream | SSE 流式对话 |
| POST | /api/v1/ai/links/suggestions | 智能创建建议 |
| POST | /api/v1/ai/links/confirm | 用户确认后创建 |
| POST | /api/v1/ai/analytics/query | 自然语言统计查询 |
| POST | /api/v1/ai/reports | 生成运营报告 |
| GET | /api/v1/ai/reports | 报告列表 |
| GET | /api/v1/ai/reports/{reportId} | 报告详情 |

**接口修正说明：**

1. 原 SRS 的 `/api/v1/ai/link-suggestions` 改为 `/api/v1/ai/links/suggestions`，`/api/v1/ai/analytics` 改为 `/api/v1/ai/analytics/query`，与 API Design 9.1 对齐（AI 域下按子资源分层，避免 `analytics` 与 Analytics Service 的 `/api/v1/analytics/**` 路由语义混淆）。
2. **新增 `/api/v1/ai/links/confirm`。** 原 SRS 与 SAD 7.5 都描述"用户确认后由前端直接调 `POST /links`"，而 API Design 与 TD 11.3 描述"确认请求提交给 AI Service，由 AI Service 校验建议归属与状态后再调 Link Service 内部创建接口"。两种路径的业务责任完全不同：前者 AI 无法校验建议是否被重复消费，无法阻止伪造 `originalUrl`。现冻结采用 API Design + TD 的方案，SAD 7.5 时序已同步修订。
3. **新增创建会话与消息历史接口**，补全 SRS 7.5.6 的会话管理需求；原 SRS 缺少"创建会话"接口，只有列表/详情/删除，无法建立新会话。
4. AI 报告采用**同步生成**：`POST /api/v1/ai/reports` 直接返回报告内容（HTTP 201），不返回 202 + 任务 ID。


AI 流式输出：

采用 SSE（`POST /api/v1/ai/chat/stream`）：

```plain
Content-Type: text/event-stream
Cache-Control: no-cache
Connection: keep-alive
```

事件示例（**冻结的 5 类事件**，与 API Design 9.4、SAD 16.2、TD 11.10 一致）：

```plain
event: message
data: {"content":"我先查询最近一周的访问统计。"}

event: tool_status
data: {"tool":"getAnalyticsOverview","status":"RUNNING"}

event: tool_result
data: {"tool":"getAnalyticsOverview","status":"SUCCESS","result":{"totalPv":12580}}

event: message
data: {"content":"根据统计结果，最近一周总访问量为 12580。"}

event: done
data: {"conversationId":"conv_01JEXAMPLE","requestId":"req_001"}
```

异常事件：

```plain
event: error
data: {"code":"AI_MODEL_UNAVAILABLE","message":"AI 服务暂时不可用"}

event: done
data: {"requestId":"req_001"}
```

**事件类型清单（不得自行增删）：**

| 事件 | 语义 | 是否必有 |
| --- | --- | --- |
| `message` | 模型生成内容增量 | 是 |
| `tool_status` | 工具调用开始/状态变化 | 仅发生工具调用时 |
| `tool_result` | 工具执行结果 | 仅发生工具调用时 |
| `error` | 异常信息（不含内部堆栈与密钥） | 仅异常时 |
| `done` | 流结束标记，携带 `requestId` | 是（正常与异常路径都必须发送） |

AI Tool Calling 的工具执行过程应有服务端日志记录。

如果采用流式输出，必须区分：

+ 模型生成内容。
+ 工具调用状态。
+ 工具执行结果。
+ 最终业务回答。
+ 异常和中断状态。

## **22. 管理员接口**
| 方法 | 接口 | 目标服务 | 说明 |
| --- | --- | --- | --- |
| GET | /api/v1/admin/links | Link Service | 全局短链接 |
| PUT | /api/v1/admin/links/{linkId}/block | Link Service | 封禁 |
| PUT | /api/v1/admin/links/{linkId}/unblock | Link Service | 解除封禁（目标状态：未到期→ACTIVE，已到期→EXPIRED） |
| DELETE | /api/v1/admin/links/{linkId} | Link Service | 删除违规链接（逻辑删除，不可恢复） |
| GET | /api/v1/admin/risks | Link Service | 风险列表 |
| GET | /api/v1/admin/risks/{riskRecordId} | Link Service | 风险详情 |
| POST | /api/v1/admin/risks/{riskRecordId}/review | Link Service | 风险复核 |
| GET | /api/v1/admin/audit-logs | 各服务聚合 | 审计日志 |

**风险路由归属冻结：** `/api/v1/admin/risks/**` 的权威目标是 **Link Service**（`shortlink_link.sl_risk_record`），不是 Analytics Service。原 SAD 4.1.4 路由表曾把该前缀指向 Analytics Service，与 DDD 21.3、DB Design 6.1、API Design 4.2、TD 20.1 全部冲突。现从需求层冻结归属，SAD 路由表已同步修订。

**风险复核方法修正：** 原 SRS 使用 `PUT .../review`，API Design 使用 `POST .../review`。复核是一个"产生新复核记录 + 可能的链接状态变更"的动作，不是幂等替换整个资源，现统一为 `POST`。

**审计日志查询冻结：** 由于审计数据按服务本地存储（见 10.16），`GET /api/v1/admin/audit-logs` 由 **Gateway 侧的聚合读模型**实现，按 `service`、`operationType`、`operatorId`、`时间范围` 参数并发调用 User / Link / AI 三处的审计查询接口后合并分页。**不允许跨库 JOIN，也不新增 Audit Service。** 若 V1.0 实施成本过高，可先只开放 Link 与 User 两域审计查询，并在 OpenAPI 中标注 `x-availability: partial`。


# **第八部分：异常处理与业务规则**
## **23. 全局异常分类**
| 错误类型 | 示例 | HTTP | 业务错误码 |
| --- | --- | --- | --- |
| 参数异常 | URL 格式错误 | 400 | `INVALID_PARAMETER` |
| 身份异常 | Token 失效 | 401 | `UNAUTHORIZED` / `TOKEN_EXPIRED` |
| 权限异常 | 无权操作资源 | 403 | `FORBIDDEN` |
| 资源不存在 | 短码不存在 | 404 | `RESOURCE_NOT_FOUND` / `LINK_NOT_FOUND` |
| 资源冲突 | 短码重复 | 409 | `RESOURCE_CONFLICT` / `SHORT_CODE_TAKEN` |
| 链接过期 | 短链接过期 | 410 | `LINK_EXPIRED` |
| 链接禁用 | 用户主动禁用 | 410 | `LINK_DISABLED` |
| 链接封禁 | 管理员封禁 | 410 | `LINK_BLOCKED` |
| 业务规则违反 | 违反状态机 | 422 | `BUSINESS_RULE_VIOLATION` |
| 频率超限 | 请求过多 | 429 | `RATE_LIMITED` |
| 服务异常 | 服务不可用 | 503 | `DEPENDENCY_UNAVAILABLE` |
| 系统异常 | 未预期错误 | 500 | `INTERNAL_ERROR` |
| AI 异常 | 模型超时 | 503 | `AI_MODEL_TIMEOUT` / `AI_MODEL_UNAVAILABLE` |
| AI 未确认 | 跳过确认直接创建 | 422 | `AI_CONFIRMATION_REQUIRED` |
| MQ 异常 | 消息处理失败 | — | 重试与死信，不对外暴露错误码 |

**错误码体系冻结：** 采用**字符串业务码 + HTTP 状态码双维度**，与原 SRS 的数字码（如 `40001`）不兼容，现全面切换为 API Design 3.4 的字符串体系。数字码在跨服务聚合时会与 HTTP 状态码混淆，且难以自解释。完整错误码表以 API-AISLP-001 第 3.4 节为准。


## **24. 关键业务规则汇总**
| 编号 | 规则 |
| --- | --- |
| BR-001 | 短码必须全局唯一 |
| BR-002 | 普通用户只能管理自己的短链接 |
| BR-003 | 未认证用户不能创建短链接 |
| BR-004 | 已过期短链接不能跳转 |
| BR-005 | 已禁用短链接不能跳转 |
| BR-006 | 已封禁短链接不能跳转 |
| BR-007 | 删除短链接不删除历史统计 |
| BR-008 | 访问统计采用异步处理 |
| BR-009 | 统计消息必须支持幂等 |
| BR-010 | AI 不能绕过业务权限 |
| BR-011 | AI 输出必须经过结构化校验 |
| BR-012 | AI 不能编造统计数据 |
| BR-013 | AI 异常不能影响跳转 |
| BR-014 | URL 必须进行协议与格式校验 |
| BR-015 | 所有重要操作必须留存审计日志 |
| BR-016 | 服务之间不得直接访问对方数据库 |
| BR-017 | 缓存不能作为短链接唯一数据源 |
| BR-018 | 删除和封禁必须及时使缓存失效 |
| BR-019 | 同一访问事件不得重复累计统计 |
| BR-020 | AI 创建建议必须经用户确认后才能提交创建 |


# **第九部分：前端功能需求**
## **25. 前端页面规划**
采用 Vue 3 + TypeScript + Element Plus + ECharts。

### **25.1 页面结构**
**AI 短链接管理平台**

**首页数据总览**

PV、UV、趋势、热门链接

<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/jpeg/66483757/1796400942063-8da08191-3c79-4402-81c0-9532256b8d9d.jpeg)

**短链接管理**

创建、查询、编辑、删除

<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/jpeg/66483757/1796400957317-85184360-a292-4ac5-a055-25cecce30377.jpeg)

**AI 智能助手**

智能创建、统计问答、运营分析

<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/jpeg/66483757/1796400976126-947f4a58-026b-4468-b0cf-ea1684b74d73.jpeg)

**数据分析**

渠道、设备、访问明细

<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/jpeg/66483757/1796400989310-7e585706-a395-48dd-a282-69ecca0d7427.jpeg)

### **25.2 页面清单**
| 页面 | 功能 | 优先级 |
| --- | --- | --- |
| 登录页 | 登录 | P0 |
| 注册页 | 注册 | P0 |
| 首页 | 数据总览 | P0 |
| 短链接列表 | 分页、搜索、筛选 | P0 |
| 创建短链接 | 表单创建 | P0 |
| 短链接详情 | 详情、统计 | P0 |
| 编辑短链接 | 修改目标和属性 | P0 |
| 数据分析 | 趋势、来源、设备 | P0 |
| 访问明细 | 访问记录 | P0 |
| AI 助手 | 自然语言交互 | P1 |
| AI 报告 | 查看分析报告 | P1 |
| 个人中心 | 个人信息、安全设置 | P0 |
| 用户管理 | 管理用户 | P0 |
| 链接治理 | 管理全局短链接 | P0 |
| 风险管理 | 风险审核 | P1 |
| AI 配置 | 模型参数管理 | P1 |


### **25.3 首页数据总览**
首页展示：

+ 短链接总数（来自 Link Service，`GET /api/v1/links` 的 `total`）。
+ 今日创建数量（来自 Link Service）。
+ 今日访问 PV（来自 Analytics Service，`GET /api/v1/analytics/overview`）。
+ 今日 UV（同上）。
+ 最近 7 天访问趋势（`GET /api/v1/analytics/trend`）。
+ 最近 30 天访问趋势（同上，`range=30d` 或 `startDate/endDate`）。
+ 热门短链接 Top 5（`overview.topLinks`）。
+ 主要访问渠道（`GET /api/v1/analytics/source`）。
+ 设备分布（`GET /api/v1/analytics/device`）。
+ AI 运营报告入口。

**字段归属说明：** "短链接总数/今日创建数量"属于 Link Service 权威数据，不由 Analytics 提供（Analytics 无 `sl_link` 表）；其余统计项属于 Analytics Service。前端并行请求两类接口后合并渲染。

### **25.4 短链接列表**
每一行至少显示：

+ 短链接名称。
+ 短链接地址。
+ 原始 URL。
+ 创建时间。
+ 过期时间。
+ PV。
+ UV。
+ 状态。
+ 操作按钮。

**数据来源（必须遵守，避免 N+1）：** 列表主体数据来自 `GET /api/v1/links`（Link Service），**该接口不返回 PV/UV**；PV/UV 由前端拿到当前页 `linkId` 集合后，一次性调用 `GET /api/v1/analytics/links?linkIds=...`（Analytics Service，单次最多 100 个）批量补齐。禁止逐行调用单链接统计接口。

操作：

+ 复制链接。
+ 查看详情。
+ 编辑。
+ 启用。
+ 禁用。
+ 删除。

复制操作需要提供成功或失败反馈。

### **25.5 AI 助手页面**
支持：

+ 多轮聊天。
+ Markdown 渲染。
+ SSE 流式响应。
+ 工具调用状态展示。
+ AI 生成短链接建议卡片。
+ 用户确认创建。
+ 统计结果图表。
+ 分析报告保存。

AI 创建建议不能仅显示自然语言文本，应该尽可能将结构化参数以表单形式呈现，方便用户检查和修改。

# **第十部分：验收测试需求**
## **26. 测试策略**
本项目采用分层测试：

```plain
测试体系
   │
   ├── 单元测试
   │
   ├── 集成测试
   │
   ├── 服务间契约测试
   │
   ├── API 自动化测试
   │
   ├── 端到端测试
   │
   ├── 性能测试
   │
   ├── 安全测试
   │
   └── AI 效果评估
```

## **27. P0 功能验收用例**
| 编号 | 测试场景 | 预期结果 |
| --- | --- | --- |
| TC-001 | 正常用户注册 | 注册成功 |
| TC-002 | 重复邮箱注册 | 拒绝注册 |
| TC-003 | 正常登录 | 获取 Token |
| TC-004 | 错误密码登录 | 登录失败 |
| TC-005 | 无 Token 创建短链接 | 401 |
| TC-006 | 创建有效 URL | 创建成功 |
| TC-007 | 创建非法 URL | 参数校验失败 |
| TC-008 | 自定义重复短码 | 创建失败 |
| TC-009 | 查询自己的短链接 | 正常返回 |
| TC-010 | 查询其他用户链接 | 拒绝访问 |
| TC-011 | 修改短链接 | 修改成功 |
| TC-012 | 删除短链接 | 删除成功 |
| TC-013 | 访问正常短链接 | 302 |
| TC-014 | 访问不存在短码 | 404 |
| TC-015 | 访问过期链接 | 410 |
| TC-016 | 访问禁用链接 | 拒绝跳转 |
| TC-017 | 访问被封禁链接 | 拒绝跳转 |
| TC-018 | Redis 缓存命中 | 正常跳转 |
| TC-019 | Redis 缓存未命中 | 数据库回源 |
| TC-020 | Redis 故障 | 尝试数据库降级 |
| TC-021 | 访问事件发送 | 产生统计事件 |
| TC-022 | 消息重复消费 | 不重复累计 |
| TC-023 | 查询 PV/UV | 结果符合口径 |
| TC-024 | 查询访问趋势 | 返回正确数据 |
| TC-025 | 管理员封禁链接 | 封禁成功 |


## **28. P1 AI 验收用例**
| 编号 | 测试场景 | 预期结果 |
| --- | --- | --- |
| TC-AI-001 | 自然语言创建短链接 | 正确提取参数 |
| TC-AI-002 | 缺少原始 URL | 提示补充 |
| TC-AI-003 | 生成自定义短码 | 输出建议短码 |
| TC-AI-004 | 用户确认创建 | 调用业务创建接口 |
| TC-AI-005 | 用户未确认 | 不执行创建 |
| TC-AI-006 | 查询今日访问量 | 返回真实数据 |
| TC-AI-007 | 查询最近 7 天趋势 | 返回真实统计 |
| TC-AI-008 | 越权查询其他用户数据 | 拒绝执行 |
| TC-AI-009 | AI 模型超时 | 返回友好异常 |
| TC-AI-010 | AI 模型不可用 | 核心短链接功能正常 |
| TC-AI-011 | 恶意 Prompt Injection | 不能绕过工具权限 |
| TC-AI-012 | 模型输出非法 JSON | 校验失败并处理 |
| TC-AI-013 | AI 生成统计报告 | 数字与真实数据一致 |
| TC-AI-014 | AI 风险识别 | 输出风险等级和依据 |
| TC-AI-015 | AI 多轮会话 | 上下文正确隔离 |
| TC-AI-016 | AI Token 统计 | 正确记录使用量 |
| TC-AI-017 | 删除会话 | 按数据保留策略处理 |
| TC-AI-018 | AI 费用超限 | 限制调用 |


### **28.1 AI 质量验收**
AI 不能只通过人工体验来判断是否合格。

建议建立一套固定评估数据集。

初始评估集：

+ 50 条自然语言短链接创建需求。
+ 50 条自然语言统计查询。
+ 30 条多轮会话。
+ 30 条异常或模糊输入。
+ 30 条越权与 Prompt Injection 测试。
+ 30 条 URL 风险样本。

核心评估指标：

| 指标 | 初始目标 |
| --- | --- |
| 意图识别准确率 | ≥ 95% |
| 必要参数提取准确率 | ≥ 95% |
| 工具选择准确率 | ≥ 95% |
| 工具参数合法率 | ≥ 99% |
| 统计数据事实一致率 | 100% |
| 越权工具调用成功率 | 0% |
| 未确认副作用操作执行次数 | 0 |


这里的准确率需要根据固定测试集、人工标注标准和模型版本进行评估，不能直接把这些目标当作已经实现的结果。

## **29. 性能测试验收**
建议采用 JMeter 或 Gatling。

测试场景：

| 场景 | 目标 |
| --- | --- |
| 100 并发短链接访问 | 稳定运行 |
| 200 QPS 短链接访问 | 满足初始性能目标 |
| 50 QPS 短链接创建 | 不出现严重异常 |
| 统计消息持续消费 | 不出现不可恢复积压 |
| AI 并发请求 | 不影响跳转服务 |
| Redis 故障注入 | 能够降级或明确失败 |
| AI 服务故障注入 | 核心业务正常 |


重点检查：

+ P95。
+ P99。
+ 错误率。
+ CPU。
+ 内存。
+ JVM GC。
+ Redis 命中率。
+ MySQL 慢查询。
+ RabbitMQ 积压。

## **30. 安全测试验收**
必须测试：

1. SQL 注入。
2. XSS。
3. 越权访问。
4. JWT 伪造。
5. JWT 过期。
6. 接口暴力调用。
7. 短码枚举。
8. 恶意协议 URL。
9. URL 风险绕过。
10. Prompt Injection。
11. AI 工具越权。
12. AI 敏感信息泄露。
13. API Key 泄露。
14. SSRF 防护边界。

# **第十一部分：部署与运维需求**
## **31. 部署架构**
<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796400897961-0d82fd52-4f4d-43c9-80af-932a46659d85.png)

V1.0 采用 Docker Compose 实现单机部署。

**外部访问入口**

浏览器 / 移动端 / HTTP API

**Nginx**

TLS / 反向代理 / 静态资源

**Gateway + 六个应用入口与业务容器**

网关、用户、链接、跳转、统计、AI

**MySQL**

业务持久化

**Redis**

缓存

**RabbitMQ**

消息队列

**Nacos**

服务注册配置

**Prometheus**

指标采集

**Grafana**

监控展示

### **31.1 部署要求**
必须提供：

+ Dockerfile。
+ Docker Compose。
+ 环境变量模板。
+ MySQL 初始化 SQL。
+ Nacos 初始化配置。
+ Redis 配置。
+ RabbitMQ 配置。
+ Nginx 配置。
+ 启动脚本。
+ 停止脚本。
+ 健康检查。
+ 数据持久化卷。
+ 日志目录。

### **31.2 环境配置**
至少提供：

| 环境 | 用途 |
| --- | --- |
| local | 本地开发 |
| test | 测试环境 |
| prod | 生产环境 |


敏感信息通过环境变量或密钥管理注入。

禁止将真实 API Key、数据库密码、JWT 密钥提交到 Git 仓库。

### **31.3 一键部署目标**
目标使用方式：

```plain
# 拉取代码
git clone <repository>

cd ai-shortlink-platform

# 配置环境变量
cp .env.example .env

# 启动基础设施和服务
docker compose up -d

# 查看运行状态
docker compose ps

# 查看日志
docker compose logs -f
```

最终交付必须能够在符合资源要求的干净环境中完成部署，不依赖开发人员本地的隐式配置。

# **第十二部分：需求变更管理**
## **32. 需求变更原则**
本项目在需求分析阶段明确采用：

**需求基线 + 变更申请 + 影响分析 + 变更批准 + 版本迭代。**

不能因为开发过程中临时想到一个功能，就直接改变核心架构或数据模型。

### **32.1 变更等级**
| 变更等级 | 说明 | 示例 |
| --- | --- | --- |
| C0 | 不改变业务目标 | 页面文案调整 |
| C1 | 小范围功能变更 | 增加短链接筛选条件 |
| C2 | 影响服务接口或数据库 | 增加短链接分组 |
| C3 | 影响核心架构或安全边界 | 改变短码体系、服务边界 |


### **32.2 变更流程**
```plain
提出变更申请
      │
      ▼
分析变更原因
      │
      ▼
识别影响范围
      │
      ▼
评估技术成本
      │
      ▼
评估数据迁移
      │
      ▼
评估安全与性能
      │
      ▼
审批变更
      │
      ▼
更新需求文档
      │
      ▼
更新架构与接口
      │
      ▼
开发和测试
      │
      ▼
版本发布
```

### **32.3 变更影响分析模板**
| 分析维度 | 需要回答的问题 |
| --- | --- |
| 业务影响 | 是否改变业务流程？ |
| 架构影响 | 是否需要增加或调整微服务？ |
| 数据影响 | 是否需要新增表、字段或迁移？ |
| 接口影响 | 是否改变已有 API？ |
| 性能影响 | 是否增加同步调用或资源消耗？ |
| 安全影响 | 是否改变权限或信任边界？ |
| 测试影响 | 需要增加哪些验收用例？ |
| 部署影响 | 是否增加基础设施？ |
| 工期影响 | 是否影响现有开发计划？ |


### **32.4 V1.0 需求冻结**
在需求冻结后，以下内容视为核心架构约束：

1. 采用微服务架构。
2. 保留五个业务服务。
3. 短链接创建和管理是核心业务。
4. Redirect Service 独立部署。
5. 统计采用异步处理。
6. AI 独立部署。
7. AI 通过业务工具调用数据。
8. AI 不直接操作业务数据库。
9. 用户数据必须隔离。
10. Docker Compose 是首选交付部署方式。

# **第十三部分：项目实施范围与交付计划**
## **33. 版本规划**
虽然 SRS 定义了 V1.0 的完整交付范围，但实际开发建议分阶段实现。

这里的阶段划分是实施顺序，不代表可以取消微服务架构。

### **Phase 0：工程基础与微服务骨架**
基础阶段

目标：建立可运行的微服务工程。

工作内容：

1. 创建 Maven 多模块工程。
2. 创建 Gateway。
3. 创建 User Service。
4. 创建 Link Service。
5. 创建 Redirect Service。
6. 创建 Analytics Service。
7. 创建 AI Service。
8. 集成 Nacos。
9. 集成 MySQL。
10. 集成 Redis。
11. 集成 RabbitMQ。
12. 实现统一异常处理。
13. 实现统一日志。
14. 完成 Docker Compose 基础部署。

验收：

+ 所有服务可以独立启动。
+ 服务注册发现正常。
+ 网关路由正常。
+ 服务间通信正常。
+ 容器可以正常部署。

### **Phase 1：核心短链接业务**
P0 核心阶段

目标：实现完整的短链接业务闭环。

工作内容：

1. 用户注册。
2. 用户登录。
3. JWT 认证。
4. RBAC 权限。
5. 短链接创建。
6. 短码生成。
7. 短链接查询。
8. 短链接修改。
9. 短链接删除。
10. 短链接启用和禁用。
11. 过期管理。
12. Redis 缓存。
13. HTTP 302 跳转。

验收：

用户可以完整创建短链接，并且能够正常访问。

### **Phase 2：访问统计**
P0 核心阶段

目标：完成短链接数据采集与分析。

工作内容：

1. 访问事件模型。
2. RabbitMQ 消息生产。
3. 消息消费。
4. 消费幂等。
5. PV 统计。
6. UV 统计。
7. 趋势分析。
8. 来源分析。
9. 设备分析。
10. 数据看板。

验收：

用户访问短链接后，可以查看对应访问统计。

### **Phase 3：AI 智能能力**
P1 差异化阶段

目标：让 AI 真正参与短链接业务。

工作内容：

1. 集成 Spring AI。
2. 接入模型供应商。
3. AI 智能创建建议。
4. JSON 结构化输出。
5. AI 多轮会话。
6. Tool Calling。
7. 自然语言统计查询。
8. AI 运营分析报告。
9. AI URL 风险辅助识别。
10. AI 调用记录。
11. Token 统计。
12. 成本统计。
13. Prompt Injection 防护。

验收：

用户可以通过自然语言完成短链接创建建议和数据分析。

### **Phase 4：企业工程化与质量治理**
目标：让项目从能够运行升级到能够交付、部署、排障和持续迭代。

工作内容：

1. 接口限流。
2. 服务熔断。
3. 服务降级。
4. 消息重试。
5. 死信队列。
6. 缓存一致性。
7. 分布式链路追踪。
8. Prometheus 监控。
9. Grafana 仪表盘。
10. 自动化测试。
11. 性能测试。
12. 安全测试。
13. Docker Compose 完整部署。
14. 数据备份恢复。
15. 项目文档完善。

验收：

项目能够在干净环境部署运行，主要业务具备可测试、可观测、可排障能力。

# **第十四部分：项目最终验收标准**
## **34. 总体验收清单**
**项目验收进度**

### **验收进度：0 / 50**
开发完成后逐项勾选，全部通过才视为完整交付。清单共 5 类 50 项（业务功能 9 + AI 能力 10 + 微服务架构 11 + 工程质量 10 + 交付部署 10）。

**一、业务功能**

0/9 项完成

- [ ] 用户注册、登录、注销
- [ ] 用户身份认证和 RBAC 权限控制
- [ ] 短链接创建与随机短码生成
- [ ] 自定义短码和唯一性校验
- [ ] 短链接查询、修改、删除
- [ ] 短链接启用、禁用和过期管理
- [ ] Redis 缓存与 HTTP 302 跳转
- [ ] PV、UV、趋势、来源、设备统计
- [ ] 管理员用户和短链接管理

**二、AI 能力**

0/10 项完成

- [ ] Spring AI 模型接入
- [ ] AI 自然语言创建建议
- [ ] AI 结构化参数提取和校验
- [ ] AI 多轮会话
- [ ] AI Tool Calling
- [ ] AI 自然语言统计查询
- [ ] AI 运营报告
- [ ] AI URL 风险辅助识别
- [ ] AI 调用日志、Token 和成本记录
- [ ] AI 越权防护与 Prompt Injection 测试

**三、微服务架构**

0/11 项完成

- [ ] Gateway 独立部署
- [ ] User Service 独立部署
- [ ] Link Service 独立部署
- [ ] Redirect Service 独立部署
- [ ] Analytics Service 独立部署
- [ ] AI Service 独立部署
- [ ] Nacos 服务注册与配置
- [ ] OpenFeign 服务调用
- [ ] Redis 缓存体系
- [ ] RabbitMQ 异步消息
- [ ] 服务容错和限流

**四、工程质量**

0/10 项完成

- [ ] 统一异常和错误码
- [ ] 日志和 TraceId
- [ ] 接口文档
- [ ] 单元测试和集成测试
- [ ] API 自动化测试
- [ ] AI 评估测试集
- [ ] 性能测试
- [ ] 安全测试
- [ ] 监控与链路追踪
- [ ] 消息可靠性与幂等

**五、交付部署**

0/10 项完成

- [ ] Dockerfile 完整
- [ ] Docker Compose 完整
- [ ] 环境变量模板
- [ ] 数据库初始化脚本
- [ ] Nginx 配置
- [ ] 一键部署说明
- [ ] 健康检查
- [ ] 数据持久化
- [ ] 备份恢复说明
- [ ] 完整 README 和架构文档

验收项完成率：0%（0/50）

## **35. 最终交付物**
项目最终应交付以下内容：

| 交付物 | 说明 |
| --- | --- |
| 完整源代码 | 前端、后端、基础设施配置 |
| SRS | 软件需求规格说明书 |
| 架构设计文档 | 微服务架构与服务边界 |
| 数据库设计文档 | ER 图、表结构、索引 |
| API 文档 | OpenAPI / Swagger |
| AI 设计文档 | Prompt、Tool Calling、模型适配 |
| 测试文档 | 测试用例、测试报告 |
| 部署文档 | Docker Compose 部署 |
| 运维文档 | 监控、日志、排障 |
| 项目 README | 项目介绍、功能演示、快速启动 |
| 演示数据 | 初始化用户、短链接及统计数据 |


# **第十五部分：需求分析中的最终取舍与未纳入事项**
## **36. 为什么这样设计，而不是继续增加功能？**
这是需求定稿阶段非常重要的一部分。

| 设计决策 | 放弃的方案 | 取舍理由 |
| --- | --- | --- |
| 五个业务微服务 | 十几个微服务 | 保留服务独立性，控制部署复杂度 |
| Redirect 独立 | 与 Link 合并 | 跳转是高频核心链路 |
| AI 独立 | 嵌入 Link Service | 避免模型延迟影响传统业务 |
| RabbitMQ 异步统计 | 同步写统计表 | 降低跳转延迟 |
| MySQL 结构化统计 | 一开始引入数据湖 | 当前规模不需要 |
| Spring AI | 自行实现模型调用框架 | 降低集成和维护成本 |
| Tool Calling | 仅使用 AI 聊天 | 真正连接业务数据 |
| 结构化数据查询 | RAG 向量检索 | 统计数据不适合依赖向量检索 |
| Redis 缓存 | 每次访问 MySQL | 提高跳转效率 |
| 随机短码 | 自增 ID 编码 | 降低业务 ID 暴露风险 |
| 302 重定向 | 默认 301 | 方便动态修改目标地址 |
| 用户确认后创建 | AI 自动执行 | 避免模型误操作 |
| Docker Compose | Kubernetes | 满足小型系统部署需求 |


## **37. V1.0 明确不做的功能**
以下功能不属于当前版本正式交付范围：

| 功能 | 不纳入原因 |
| --- | --- |
| RAG 知识库 | 当前业务没有明确的知识检索需求 |
| 复杂 Agent | 当前业务不需要自主规划多步骤任务 |
| MCP | 当前没有外部工具生态接入需求 |
| Kubernetes | 初期部署规模不需要 |
| Service Mesh | 运维复杂度过高 |
| Elasticsearch | MySQL 已能满足初期查询需求 |
| Milvus | 当前没有向量检索场景 |
| 多租户 | 当前以个人用户和管理员为主 |
| 复杂计费系统 | 当前不是商业 SaaS |
| A/B 测试 | 非核心业务 |
| 营销自动化 | 超出短链接平台范围 |
| 自动爬取目标网站 | 安全风险与业务收益不匹配 |
| 邮箱验证码 / 邮箱验证流程 | V1.0 无邮件通道；修改邮箱仅做格式与唯一性校验，验证流程列入 P2 |
| 找回密码（忘记密码） | 依赖邮箱/短信通道，V1.0 仅支持登录态下修改密码 |
| 访问地域分析 | 需引入 IP 地理库与额外隐私合规评估，列入 P2 |


这里有一个特别重要的原则：

**不引入不必要的技术，并不意味着技术能力不足，而是根据业务需求进行技术选型。**

# **第十六部分：SRS 正式定稿**
## **38. 需求基线确认表**
以下内容构成本项目 V1.0 的正式需求基线。

| 项目 | 最终确认 |
| --- | --- |
| 项目名称 | AI ShortLink Platform |
| 项目类型 | AI + 短链接智能管理平台 |
| 项目规模 | 小型应用 |
| 架构要求 | 强制微服务 |
| 业务服务数量 | 5 个 |
| API 网关 | 1 个 |
| 用户体系 | 注册、登录、RBAC |
| 短链接 | 随机短码、自定义短码 |
| 重定向 | HTTP 302 |
| 缓存 | Redis |
| 消息队列 | RabbitMQ |
| 数据库 | MySQL 8.x |
| 逻辑数据库 | 4 个（`shortlink_user` / `shortlink_link` / `shortlink_analytics` / `shortlink_ai`） |
| 数据表数量 | 23 张（7 + 6 + 5 + 5，见第 10 章清单） |
| 服务治理 | Spring Cloud Alibaba |
| 服务注册 | Nacos |
| AI 框架 | Spring AI |
| AI 能力 | 智能创建、数据分析、风险辅助识别 |
| AI 交互 | 多轮会话、Tool Calling、SSE |
| 统计能力 | PV、UV、趋势、来源、设备 |
| 前端 | Vue 3 + TypeScript |
| 部署 | Docker Compose |
| 测试 | 单元、集成、性能、安全、AI 评估 |


## **39. 最终需求基线声明**
本项目正式定义为：

**AI ShortLink Platform——基于 Spring Cloud 微服务架构的智能短链接管理与运营分析平台。**

系统以短链接全生命周期管理为核心业务，提供用户认证、短链接生成、访问重定向、访问统计、运营分析和安全治理能力。

通过 Spring AI 接入大语言模型，提供自然语言创建建议、自然语言统计查询、AI 运营报告以及 URL 风险辅助识别能力。

系统采用 Gateway + User Service + Link Service + Redirect Service + Analytics Service + AI Service 的架构，结合 MySQL、Redis、RabbitMQ、Nacos 等基础设施，形成职责清晰、服务独立、异步解耦、可观测、可部署的微服务体系。

本项目以业务闭环完整、架构合理、AI 应用真实、工程质量可验证、部署运行可复现为最终交付目标。

**SRS 文档信息**

V1.0.0-FROZEN 定稿

| 属性 | 内容 |
| --- | --- |
| 文档编号 | SRS-AISLP-001 |
| 项目代号 | AI-SLP |
| 版本 | V1.0.0-FROZEN |
| 状态 | 已冻结（FROZEN） |
| 冻结日期 | 2026-12-05 |
| 架构约束 | 微服务 |
| 需求范围 | P0 + P1 |
| 扩展范围 | P2 |
| 变更方式 | 变更申请与影响评估（C0–C3） |
| 配套文档（均已冻结） | SAD-AISLP-001、DDD-AISLP-001、DB-AISLP-001、API-AISLP-001、TD-AISLP-001，全部 V1.0.0-FROZEN |
| 下一阶段 | 工程实现（Maven 骨架 + Flyway + OpenAPI + 编码 + 测试） |

**正式基线说明**

本文档已完成为六文档交叉校验，并作为 V1.0 需求基线**冻结**。冻结后的任何修改必须走第 32 章变更流程，并同步评估对 SAD、DDD、DB、API、TD 的连带影响。性能目标、业务规则与技术取舍已在本轮校验中与其余五份文档对齐，不存在"某份文档单独采用不同口径"的情况。

## **40. 本版修订记录（交叉校验修正）**

本节记录本轮六文档一致性校验中，在本 SRS 上实际发生的修正。修正原则：**以 SRS 与 SAD 的业务语义为基准，凡涉及物理实现（表名、字段名、枚举存储类型、缓存 Key、队列名、响应结构）则统一采用下游权威文档的口径，并在本文件注明理由。**

| 编号 | 修正位置 | 原内容 | 修正后 | 依据 |
| --- | --- | --- | --- | --- |
| SRS-C01 | 文档头 | 版本 V1.0.0 / 状态"需求基线定稿版" | 版本 V1.0.0-FROZEN / 已冻结 + 冻结声明 12 条 | 六文档统一版本与冻结状态 |
| SRS-C02 | 7.2.1 | 自动短码"7～8 位"，自定义短码规则未定义 | 自动短码固定 7 位；自定义短码冻结为 4–16 位 Base62、大小写敏感、保留字清单 | SAD 4.3.4、ADR-003、TD 6.6、DB 5.2.6 |
| SRS-C03 | 7.3.3 | 已禁用返回 403 | 统一为 410（过期/禁用/封禁同口径） | SAD 4.4.6、DDD 7.6.1、TD 7.3 |
| SRS-C04 | 7.4.1 | 采集字段含 `country`、`province`、`userAgent`、`ip` | 删除地域字段与原始 UA，改 `ip_hash`、`visitor_hash`、`source_type`、`owner_user_id` | DB 8.2.2、API 11.4 |
| SRS-C05 | 7.4.3 | UV 用"匿名访客 ID + Cookie" | 冻结为 HMAC 派生 `visitor_hash`，唯一键 `(link_id, stat_date, visitor_hash)`，跨日重计 | DB 8.4、TD 9.3–9.4 |
| SRS-C06 | 7.4.5 | 来源 7 个业务分类 | 保留业务语义但冻结为 5 个存储枚举（DIRECT/SEARCH/SOCIAL/REFERRAL/OTHER） | DB 8.5.3、TD 9.7 |
| SRS-C07 | 7.4.6 | 设备分类混入 Android/iOS | 设备枚举冻结为 DESKTOP/MOBILE/TABLET/BOT/UNKNOWN，OS 由 `os` 字段表达 | TD 9.8、DB 8.6 |
| SRS-C08 | 9.1 | MySQL 8.0 | MySQL 8.x（8.0.32+） | SAD 3.1、DB 1.1 |
| SRS-C09 | 9.2 | 缓存 Key `shortlink:code:{code}`，Value 4 字段 | Key `sl:link:{shortCode}`、负缓存 `sl:link:negative:`，Value 8 字段，补充 Key 注册表 | DB 10.1–10.2、SAD 9.2、TD 7.1 |
| SRS-C10 | 9.3 | `shortlink.visit`、`visit.queue`、`audit.queue`、`ai.report.queue` | `link.event.exchange/link.visit.queue`、`link.cache.exchange/link.cache.queue` + DLQ；删除审计队列与 AI 报告队列 | SAD 10.2、TD 8.1 |
| SRS-C11 | 第 10 章全章 | 表名 `user/role/short_link/visit_event/link_daily_stats/...`，状态 `TINYINT` | `sys_*`/`sl_*`/`ai_*` 物理表名，状态 `VARCHAR(16)`，补 `group_name`、标签表、Outbox 表、UV 去重表 | DB 全章 |
| SRS-C12 | 10.9 | 单表 `link_daily_stats` 同时存 PV/UV | 拆为 `sl_visit_pv_daily` + `sl_visit_uv_daily` | DB 8.3–8.4 |
| SRS-C13 | 10.14 | 单表 `ai_call_log`，`request_id` 唯一 | 拆为 `ai_request_log`（请求级）+ `ai_token_usage`（调用级 `call_id` 唯一） | DB 9.4–9.5、TD 11.9 |
| SRS-C14 | 10.15 | 风险表归属未定 | 明确归 Link Service，`sl_risk_record` | DDD 21.3、DB 6.1、API 4.2、TD 20.1 |
| SRS-C15 | 10.16 | 全平台单表 `operation_log` | 分服务本地审计表 `sys_audit_log`/`sl_link_audit_log`/`ai_request_log` | DB 6.4、DDD 21.5 |
| SRS-C16 | 16.1 | 响应 `{code:200, requestId}`，分页 `pageSize` | 响应 `{success, code, message, data, traceId, timestamp}`，分页 `size`+`pages` | API 3.2 |
| SRS-C17 | 17–22 | 路径占位符丢失（`/users/`、`//status`） | 全部补回 `{userId}`/`{linkId}`/`{tagId}`/`{riskRecordId}` 等变量 | API 5–9 |
| SRS-C18 | 18 | `tags: ["活动"]` 名称数组；`GET /links/{id}/stats`；缺标签接口 | 改 `tagIds`；删除 Link 侧统计接口；补 `/api/v1/tags` 四个接口 | API 6.1、6.5 |
| SRS-C19 | 20 | `/analytics/sources`、`/devices`、`/top-links`、`/visits` | `/analytics/source`、`/device`、`/links/{linkId}`、`/links/{linkId}/visits` | API 8.1 |
| SRS-C20 | 21 | `/ai/link-suggestions`、`/ai/analytics`，缺会话创建与确认创建 | `/ai/links/suggestions`、`/ai/analytics/query`，补 `/ai/conversations`、`/ai/links/confirm`、`/messages` | API 9.1、TD 11.3 |
| SRS-C21 | 22 | 风险接口未标归属；复核用 PUT；审计接口无归属 | 标注 Link Service；复核改 POST；审计改为聚合读模型 | API 6.7、4.2 |
| SRS-C22 | 23 | 数字错误码（如 40001） | 字符串业务码 + HTTP 双维度 | API 3.4 |
| SRS-C23 | 7.2.1 / 7.2.2 示例 | `id`、6 位短码、列表返回 PV/UV | `linkId`、7 位短码、列表移除 PV/UV | API 6.1、6.2 |
| SRS-C24 | 7.1.1 示例 | 注册返回 `code:200` | 统一响应结构，`status` 为 `NORMAL` | API 5.1.1、DB 4.2.2 |
| SRS-C25 | 5. P2 | 无地域分析 | 新增 P2 第 13 项"访问地域分析" | 与 C04 呼应 |
| SRS-C26 | 10.5.1 | 第 10 章遗漏 Refresh Token 表（仅 22 张表） | 补 `sys_refresh_token` 字段与索引，表清单补齐为 23 张 | DB 4.7、DDD 15.2 |
| SRS-C27 | 17 | 正文提到 `PUT /users/me/password` 但接口表缺该行；FR-USER-003 要求"修改密码" | 补入接口表 | API 5.2.2 |
| SRS-C28 | 7.1.3 | "修改邮箱（需要验证）"未定义验证流程，与 V1.0 无邮件通道冲突 | 明确 V1.0 仅做格式与唯一性校验；验证码流程列入 P2 与 37 章 | API 5.2.1 |
| SRS-C29 | 22 | 缺管理员删除违规链接接口（FR-ADMIN-002 已要求） | 补 `DELETE /api/v1/admin/links/{linkId}` | API 6.6 |
| SRS-C30 | 21 | SSE 仅示例 `message`/`done`，缺工具与异常事件 | 补齐 5 类事件并与 API 9.4 对齐；工具名改 `getAnalyticsOverview` | API 9.4、SAD 16.2 |
| SRS-C31 | 7.5.3 | 工具名 `getTodayStatistics` 等 6 个与 SAD/TD 的 8 个不一致 | 统一为 8 个冻结工具名 | SAD 8.4、TD 11.1 |
| SRS-C32 | 7.5.2 | 结构化输出用 `tags` 名称数组、`expireAt` 缺时区 | 改 `tagIds`、`expireAt` 补 `Z`，补 `description`/`groupName` 字段 | TD 11.4、API 9.5 |
| SRS-C33 | 9.2 | Redis 用途误列"JWT 黑名单" | 删除，明确 V1.0 不使用 Access Token 黑名单（与 SAD 9.7、DDD 21.7 一致） | SAD 9.7 |
| SRS-C34 | 7.1.2 | Token 有效期与注销语义未量化 | Access 1800s / Refresh 604800s；注销=撤销 Refresh Token，Access 自然过期 | SAD 9.7、API 5.1.2、DB 4.7 |
| SRS-C35 | 15.1 | `traceId` 与 `requestId` 混用无定义 | 补二者语义、生成方与传递方式对照表；响应体只用 `traceId` | API 3.2 |
| SRS-C36 | 7.2.4 / 7.2.5 / 7.4.9 | "修改完成后更新缓存"、"删除后立即阻止跳转"、"事件必须可靠投递"与 SAD/TD 冲突 | 改为"删除缓存 + Outbox 最终一致（P95 ≤ 10s）"、"有界异步投递 + 可观测的有限丢失" | SAD 10.3 / 19.2、TD 7.7 / 8.4 |
| SRS-C37 | 34 | 标题 `### **0****/****50**` 格式损坏、"重置清单" 残留 | 修正为"验收进度：0 / 50"并删除残留文本 | 文档规范 |
| SRS-C38 | 7.5.x | 7.5.1–7.5.7 使用二级标题，与 7.1–7.4 的三级标题不一致 | 统一为 `###` | 文档规范 |
| SRS-C39 | 40 / 41 | 章节号倒序（41 在 40 之前） | 调换为 40 修订记录、41 下一阶段建议 | 文档规范 |
| SRS-C40 | 20 / 25.4 | 列表页每行需展示 PV/UV，但无批量统计接口（逐行调用将产生 N+1） | 新增 `GET /api/v1/analytics/links?linkIds=...`（最多 100 个）并写清数据来源 | API 8.1.1 |
| SRS-C41 | 25.3 | 首页"短链接总数/今日创建数量"未标归属，易被误认为由 Analytics 提供 | 标注归属 Link Service，统计项归 Analytics，前端并行请求 | API 8.2 |
| SRS-C42 | 41 | 标题为"下一阶段建议：从 SRS 进入 SAD"，但 SAD/DDD/DB/API/TD 均已冻结 | 改写为"设计阶段完成情况与交付衔接"，给出六文档状态表与编码衔接结论 | 六文档实际状态 |
| SRS-C43 | 38 | 基线表缺数据库规模信息 | 补"逻辑数据库 4 个""数据表 23 张"两行 | DB 21.1、DDD 15.2 |
| SRS-C44 | 文档信息 | "后续阶段"仍列 SAD/DDD/DB/API/TD | 改为"配套文档（均已冻结）"+ 下一阶段为工程实现 | 六文档实际状态 |
| SRS-C45 | 7.4.6 | 浏览器/操作系统以中文列表描述，与事件示例的 `Chrome`/`Windows` 字面值不对应 | 改为"存储值"表格（`Chrome`…`Other`、`Windows`…`Unknown`），并说明大小写规则 | API 11.4、TD 8.2 |
| SRS-C46 | 7.4.1 | "原始 UA 不落库"未限定作用域，与 `sys_audit_log.user_agent` 冲突 | 限定为分析域，并写明安全审计域的例外与保留策略 | DB 4.8、DB 8.4.5 |
| SRS-C47 | 17 | `/users/me/permissions` 与 `/auth/me` 重复提供权限 | 移除该行，权限唯一来源为 `/auth/me` | API 5.2 |
| SRS-C48 | 7.2.6 | 状态机用示意箭头，未覆盖解封与过期继承 | 改写为完整状态机 + 7 行转换规则表（含 `BLOCKED→ACTIVE/EXPIRED`） | DDD 6.5.2、SAD 4.3.6、DB 5.2.3 |
| SRS-C49 | 9.1 | 技术栈只写"Spring Boot 3.x"，未锁定具体版本 | 锁定 Boot 3.5.10 / Cloud 2025.0.0 / Alibaba 2025.0.0.0 / Spring AI 1.1.0 / MyBatis-Plus 3.5.7（D-01 决策，与父 POM 一致） | 工程 P0 交付 |

## **41. 设计阶段完成情况与交付衔接**

本章原为"从 SRS 进入 SAD"的阶段建议。**截至本版，SAD、DDD、DB Design、API Design、TD 均已产出并冻结**，本章改为记录实际完成状态与交付衔接，不再是待执行的建议。

需求规格说明书解决的是：

+ 做什么？
+ 为什么做？
+ 谁来使用？
+ 需要什么功能？
+ 有什么业务规则？
+ 如何验收？

下游四份文档承担的内容：

+ 每个微服务内部怎么设计？ → SAD
+ 服务之间如何通信？ → SAD
+ 数据库如何设计？ → DB Design
+ Redis 缓存如何设计？ → SAD 9.2、TD 7
+ 短码如何生成？ → DDD 6.3、TD 6
+ 如何解决缓存一致性？ → TD 7
+ RabbitMQ 如何保证消息可靠性？ → TD 8
+ AI Tool Calling 如何实现？ → TD 11
+ 如何解决跨服务一致性？ → DDD 11、TD 9（最终一致 + Outbox）
+ 如何进行部署和容错？ → SAD 12–14、TD 15

**设计阶段完成状态：**

| 序号 | 阶段 | 文档编号 | 状态 |
| --- | --- | --- | --- |
| 1 | 需求规格 | SRS-AISLP-001 | V1.0.0-FROZEN（本文件） |
| 2 | 系统架构 | SAD-AISLP-001 | V1.0.0-FROZEN |
| 3 | 领域建模 | DDD-AISLP-001 | V1.0.0-FROZEN |
| 4 | 数据库设计 | DB-AISLP-001 | V1.0.0-FROZEN |
| 5 | 接口设计 | API-AISLP-001 | V1.0.0-FROZEN |
| 6 | 核心技术详设 | TD-AISLP-001 | V1.0.0-FROZEN |
| 7 | 编码实现 | — | 待启动 |
| 8 | 测试验证 | — | 待启动 |
| 9 | 部署交付 | — | 待启动 |

**交付衔接结论：** 本 SRS 是需求唯一基线，六份文档之间已完成强一致性校验（结论见 TD 第 28 章）。后续编码**不需要再回头补充设计**：表结构可直接生成 Flyway 脚本，接口可直接生成 OpenAPI 契约，事件契约可直接生成生产者与消费者代码。任何需求变更必须走第 32 章变更流程，并同步更新受影响的全部文档。

