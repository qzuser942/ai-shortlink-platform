# **AI ShortLink Platform 接口详细设计说明书（API Design）**

| 文档属性 | 内容 |
| --- | --- |
| 项目名称 | AI ShortLink Platform |
| 项目代号 | AI-SLP |
| 文档编号 | API-AISLP-001 |
| 文档版本 | V1.0.0-FROZEN |
| 文档状态 | 已冻结（FROZEN）· 冻结日期 2026-12-05 |
| 上游依赖 | SRS / SAD / DDD / DB Design（均 V1.0.0-FROZEN） |
| 下游承接 | TD-AISLP-001 V1.0.0-FROZEN |

按照已经确定的实施顺序，DB Design 之后进入 **API Design（接口详细设计）**，再进入核心技术详细设计、工程骨架、编码实现和测试部署。

本阶段不重新设计业务，也不增加微服务，而是把现有 SRS、SAD、DDD、DB Design 转换为前后端、微服务之间可以共同遵循的接口契约。

> **冻结声明：** 本文档已完成与 SRS、SAD、DDD、DB Design、TD 的交叉校验，状态为**已冻结（FROZEN）**，冻结日期 2026-12-05。**本文件是外部接口路径、请求/响应字段、错误码、事件契约的唯一权威来源**。第 16 章"待冻结事项"已全部关闭。其余文档中的接口描述若与本文件冲突，以本文件为准（已在各文档同步修正）。

# **一、实施基线与边界**
本阶段沿用以下文档版本：

| 文档 | 版本 | 本阶段约束 |
| --- | --- | --- |
| SRS-AISLP-001 | V1.0.0-FROZEN | 业务需求唯一来源 |
| SAD-AISLP-001 | V1.0.0-FROZEN | 1 个 Gateway + 5 个业务微服务 |
| DDD-AISLP-001 | V1.0.0-FROZEN | 五个限界上下文及领域模型 |
| DB-AISLP-001 | V1.0.0-FROZEN | 四个逻辑数据库及数据所有权 |
| API Design | V1.0.0-FROZEN | 本阶段输出 |
| TD-AISLP-001 | V1.0.0-FROZEN | 继承本文件的事件契约与内部接口 |


**固定服务边界：**

+ Gateway：统一入口、路由、认证前置校验、限流、TraceId。
+ User Service：用户身份、认证、Token、RBAC。
+ Link Service：短链接、短码、标签、风险记录、短链接审计、Outbox。
+ Redirect Service：短码解析、缓存、302 跳转、访问事件投递。
+ Analytics Service：访问事件消费、PV/UV、趋势、来源、设备统计。
+ AI Service：AI 会话、智能创建建议、统计问答、运营报告、风险辅助分析、Token 用量。

**数据所有权不变：** User、Link、Analytics、AI 各自只访问自己的数据库；Redirect 不持有短链接权威数据库；AI 不直接访问其他服务数据库。

# **二、接口设计中的重要约束**
1. 外部业务 API 统一经过 Gateway；短链接跳转域名/路径由 Nginx 路由到 Redirect Service。
2. 内部服务调用使用 SAD 规定的 HTTP/OpenFeign；异步事件使用 RabbitMQ。
3. 所有用户资源操作必须由所属业务服务进行资源归属校验，不能只依赖 Gateway 的 JWT 校验。
4. AI Tool Calling 只能调用白名单业务接口，不能绕过 Link、Analytics 的授权逻辑。
5. AI 智能创建必须先生成建议，用户明确确认后才能调用创建接口。
6. 短链接创建、修改、删除、封禁等改变跳转行为的操作必须通过 Link Service 的本地事务和 Outbox 机制传播缓存变更。
7. 跳转接口不得同步等待 Analytics 落库，也不得同步调用 AI。
8. 接口字段不能擅自扩大 DB Design 的业务模型；UV 口径、自定义短码规则、来源/设备枚举等已在本版全部冻结，不再保留"待确认"标记。

# **三、统一 API 规范**
## **3.1 外部 API 基础约定**
| 项目 | 规范 |
| --- | --- |
| API 前缀 | `/api/v1` |
| 数据格式 | JSON |
| 字符编码 | UTF-8 |
| 时间格式 | ISO-8601，统一 UTC |
| 认证方式 | `Authorization: Bearer <access_token>` |
| 请求追踪 | `X-Trace-Id`，由 Gateway 生成或透传 |
| 幂等请求 | 对需要防重复提交的写操作使用 `Idempotency-Key` |
| 分页方式 | `page`、`size`，默认排序规则由接口定义 |
| 成功响应 | 统一响应结构 |
| 错误响应 | 统一错误结构 |
| API 版本 | 路径版本化 `/v1` |


请求头约定：

```plain
Authorization: Bearer eyJ...
Content-Type: application/json
X-Trace-Id: 01JEXAMPLETRACE
Idempotency-Key: 01JEXAMPLEIDEMPOTENCY
```

`Idempotency-Key` 不是所有接口都必须传递。它主要用于可能因客户端重试而产生重复业务结果的写操作，例如创建短链接、提交 AI 确认创建请求。具体幂等记录应由业务服务负责，不能只在 Gateway 内存中保存。

## **3.2 统一响应结构**
普通 JSON 接口统一采用：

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

分页响应：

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

统一错误结构：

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

约束：

+ `success` 表示接口处理结果，不代替 HTTP 状态码。
+ `code` 是稳定的业务错误码，前端不应根据中文 `message` 判断业务分支。
+ `message` 可以面向用户，但不能泄漏 SQL、堆栈、内部地址、密钥等信息。
+ `traceId` 用于串联 Gateway、服务日志和异步消息。
+ SSE 接口不套用普通 JSON 响应包装；流式事件遵循单独协议。

## **3.3 HTTP 状态码规范**
| HTTP 状态码 | 使用场景 |
| --- | --- |
| 200 | 查询、修改、一般操作成功 |
| 201 | 创建资源成功 |
| 202 | 异步任务已受理，尚未完成 |
| 204 | 成功且无响应体 |
| 400 | 请求格式错误、参数校验失败 |
| 401 | 未认证、Token 无效或过期 |
| 403 | 已认证但无权限 |
| 404 | 资源不存在，或按安全策略隐藏资源 |
| 409 | 唯一性冲突、状态冲突、幂等键冲突 |
| 410 | 资源曾经存在但已不可访问（过期 / 禁用 / 封禁，见 3.4） |
| 422 | 请求格式正确但违反业务规则 |
| 429 | 请求限流 |
| 500 | 服务内部错误 |
| 502 | 下游服务调用失败 |
| 503 | 服务暂不可用 |
| 504 | 下游调用超时 |


不要把所有业务失败都返回 HTTP 200。HTTP 状态码和业务错误码应共同表达结果。

## **3.4 通用错误码**
| 错误码 | HTTP | 含义 |
| --- | --- | --- |
| `SUCCESS` | 200 | 成功 |
| `INVALID_PARAMETER` | 400 | 参数错误 |
| `UNAUTHORIZED` | 401 | 未认证 |
| `TOKEN_EXPIRED` | 401 | Token 过期 |
| `FORBIDDEN` | 403 | 无权限 |
| `RESOURCE_NOT_FOUND` | 404 | 资源不存在 |
| `RESOURCE_CONFLICT` | 409 | 资源冲突 |
| `BUSINESS_RULE_VIOLATION` | 422 | 违反业务规则 |
| `RATE_LIMITED` | 429 | 请求过于频繁 |
| `DEPENDENCY_UNAVAILABLE` | 503 | 下游依赖不可用 |
| `INTERNAL_ERROR` | 500 | 系统内部异常 |


**领域专属错误码（冻结清单，不得自行新增同义码）：**

| 错误码 | HTTP | 归属 | 含义 |
| --- | --- | --- | --- |
| `SHORT_CODE_TAKEN` | 409 | Link | 自定义短码已被占用 |
| `LINK_NOT_FOUND` | 404 | Link | 短链接不存在或无权限可见 |
| `LINK_EXPIRED` | 410 | Redirect | 短链接已过期 |
| `LINK_DISABLED` | 410 | Redirect | 用户已禁用该链接 |
| `LINK_BLOCKED` | 410 | Redirect | 管理员已封禁 |
| `TAG_NOT_FOUND` | 404 | Link | 标签不存在或不属于当前用户 |
| `RISK_NOT_FOUND` | 404 | Link | 风险记录不存在 |
| `INVALID_CREDENTIALS` | 400 | User | 用户名/密码错误，或旧密码校验失败 |
| `USER_DISABLED` | 403 | User | 用户已被禁用 |
| `AI_CONFIRMATION_REQUIRED` | 422 | AI | 未确认建议即尝试创建 |
| `SUGGESTION_NOT_FOUND` | 404 | AI | 创建建议不存在或不属于当前用户 |
| `SUGGESTION_CONSUMED` | 409 | AI | 建议已被消费（重复确认） |
| `AI_MODEL_TIMEOUT` | 503 | AI | 模型调用超时 |
| `AI_MODEL_UNAVAILABLE` | 503 | AI | 模型服务不可用 |

补充约定：**同一语义只允许一个错误码**。禁止出现 `SHORT_CODE_DUPLICATED` / `SHORT_CODE_TAKEN` 这类同义并存（本版已合并为 `SHORT_CODE_TAKEN`）。

# **四、Gateway 路由设计**
## **4.1 外部路由映射**
| 外部路径 | 目标服务 | 认证要求 | 说明 |
| --- | --- | --- | --- |
| `/api/v1/auth/**` | User Service | 注册、登录公开；刷新按 Token 规则 | 认证入口 |
| `/api/v1/users/**` | User Service | 是 | 用户资料 |
| `/api/v1/admin/users/**` | User Service | 管理员 | 用户管理 |
| `/api/v1/roles/**` | User Service | 管理员 | 角色管理 |
| `/api/v1/permissions/**` | User Service | 管理员 | 权限管理 |
| `/api/v1/links/**` | Link Service | 是 | 短链接管理 |
| `/api/v1/tags/**` | Link Service | 是 | 标签管理 |
| `/api/v1/admin/links/**` | Link Service | 管理员 | 链接治理 |
| `/api/v1/admin/risks/**` | Link Service | 管理员 | 风险记录与复核 |
| `/api/v1/admin/audit-logs` | Gateway（聚合 User/Link/AI） | 管理员 | 审计日志统一查询，见 4.4 |
| `/api/v1/analytics/**` | Analytics Service | 是 | 统计查询 |
| `/api/v1/ai/**` | AI Service | 是 | AI 能力 |
| `/{shortCode}` | Redirect Service | 否 | 公共短链接跳转 |


## **4.2 路由一致性修正**
需要特别处理一个上游文档遗留问题：

DB Design 和 DDD 已经将 `RiskRecord` 的权威归属明确为 Link Service，但较早版本 SAD 的路由描述中出现过风险管理路由指向 Analytics Service 的不一致。

本 API Design 采用以下统一规则：

```plain
/api/v1/admin/risks/**
          |
          v
       Gateway
          |
          v
     Link Service
          |
          v
   shortlink_link
```

**该修订已完成：** SAD 4.1.4 Gateway 路由表、4.3.8 数据所有权表、21.1 需求追踪矩阵均已改为 Link Service。不能让 Analytics Service 修改 Link Service 的风险权威数据。

**已删除的悬空路由：** 原路由表的 `/api/v1/admin/analytics/**` 在 SRS、DDD、DB、TD 中均无对应需求与端点定义（SRS 22 章管理员接口不含统计），属于不可实现的悬空条目，现予移除。V1.0 管理员查看统计数据仍通过 `/api/v1/analytics/**`，由 Analytics Service 按 `ADMIN` 权限放宽数据范围（`scope` 由服务端依据角色判定，不接受客户端传参）。若后续需要独立的管理员统计接口，须走 SRS 第 32 章变更流程。

## **4.3 跳转域名与普通 API 分离**
```plain
普通业务请求：
Browser
   |
   v
Nginx
   |
   v
API Gateway
   |
   +---- User Service
   +---- Link Service
   +---- Analytics Service
   +---- AI Service

短链接访问：
Browser
   |
   v
Nginx
   |
   v
Redirect Service
   |
   +---- Redis
   |
   +---- Link Service（缓存未命中回源）
   |
   +---- RabbitMQ（异步访问事件）
```

跳转请求不经过普通 API Gateway 业务链路。Nginx 可以依据独立域名或路径将短链接请求路由到 Redirect Service。

## **4.4 管理员审计日志聚合查询**
`GET /api/v1/admin/audit-logs`

**归属：Gateway 聚合读模型。** 审计数据按服务本地存储（`sys_audit_log` / `sl_link_audit_log` / `ai_request_log`），**不存在跨库可查的统一审计表**，也不新增 Audit Service。该接口由 Gateway 并发调用三处内部查询接口后合并分页返回。

请求参数：

| 参数 | 必填 | 说明 |
| --- | --- | --- |
| `service` | 否 | `USER` / `LINK` / `AI`，不传表示全部 |
| `operationType` | 否 | 精确匹配，取值见下方冻结清单 |
| `operatorId` | 否 | 操作人 ID |
| `startTime` / `endTime` | 是 | ISO-8601 UTC，跨度上限 31 天 |
| `page` / `size` | 否 | 默认 1 / 20；受 `page × size ≤ 1000` 限制 |

**`operationType` 冻结取值（三域审计表 `operation_type` 列同值写入）：**

| 域 | 取值 |
| --- | --- |
| USER | `REGISTER`、`LOGIN`、`LOGOUT`、`TOKEN_REFRESH`、`PASSWORD_CHANGE`、`PROFILE_UPDATE`、`USER_STATUS_CHANGE`、`ROLE_CHANGE`、`AUDIT_QUERY` |
| LINK | `LINK_CREATE`、`LINK_UPDATE`、`LINK_DELETE`、`LINK_ENABLE`、`LINK_DISABLE`、`LINK_BLOCK`、`LINK_UNBLOCK`、`RISK_REVIEW` |
| AI | `AI_CHAT`、`AI_SUGGEST`、`AI_CONFIRM`、`AI_REPORT` |

命名规则：全大写 `SCREAMING_SNAKE_CASE`，`域名_动作`。新增取值必须同步本节与 DB 4.8 / DB 6.3，不允许各服务自造同义值（如 `DELETE_LINK` 与 `LINK_DELETE` 并存）。

响应：

```plain
{
  "success": true,
  "code": "SUCCESS",
  "message": "查询成功",
  "data": {
    "records": [
      {
        "service": "LINK",
        "operatorId": 10001,
        "operationType": "LINK_DELETE",
        "resourceType": "LINK",
        "resourceId": "10001",
        "result": "SUCCESS",
        "traceId": "trace-501",
        "createdAt": "2026-12-05T10:00:00Z"
      }
    ],
    "page": 1,
    "size": 20,
    "total": 1,
    "pages": 1,
    "partial": false,
    "failedServices": []
  },
  "traceId": "trace-500",
  "timestamp": "2026-12-05T10:00:00Z"
}
```

实现约束（冻结）：

1. **并发扇出 + 归并**：Gateway 向三个服务各取前 `page × size` 条，本地按 `createdAt DESC` 归并后截取当前页；`total` 为三域计数之和。
2. **禁止跨库 JOIN**，禁止让任一服务读取其他服务的审计表。
3. **部分失败可降级**：某域不可用时返回其余域结果，`partial = true` 并在 `failedServices` 列出失败服务；不得整体 500，也不得静默返回不完整数据而不标记。
4. **必须审计该查询本身**：管理员查看审计日志属于敏感操作，Gateway 需在 `sys_audit_log` 记录一条 `AUDIT_QUERY`。
5. **时间跨度与分页上限**用于保护三域数据库，超限返回 400 `INVALID_PARAMETER`。

# **五、User Service API 详细设计**
User Service 是用户身份、认证和 RBAC 权限的唯一权威服务。

## **5.1 认证接口**
| 方法 | 路径 | 认证 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/v1/auth/register` | 否 | 用户注册 |
| POST | `/api/v1/auth/login` | 否 | 用户登录 |
| POST | `/api/v1/auth/refresh` | Refresh Token | 刷新 Token |
| POST | `/api/v1/auth/logout` | 是 | 注销当前会话 |
| GET | `/api/v1/auth/me` | 是 | 获取当前身份信息 |


### **5.1.1 用户注册**
`POST /api/v1/auth/register`

请求：

```plain
{
  "username": "developer01",
  "email": "developer@example.com",
  "password": "UserProvidedPassword"
}
```

校验要求：

+ 用户名、邮箱必须满足 SRS 的合法性规则。
+ 用户名和邮箱唯一性由 User Service 校验，数据库唯一索引最终兜底。
+ 密码只能以安全哈希形式持久化。
+ 不返回密码哈希。
+ 不允许客户端自行提交角色或管理员标识。

响应示例：

```plain
{
  "success": true,
  "code": "SUCCESS",
  "message": "注册成功",
  "data": {
    "userId": 10001,
    "username": "developer01",
    "status": "NORMAL"
  },
  "traceId": "trace-001",
  "timestamp": "2026-12-05T10:00:00Z"
}
```

**状态枚举修正：** 原示例返回 `"status": "ACTIVE"`，与 DB Design 4.2.2 的用户状态枚举 `NORMAL / DISABLED / DELETED` 冲突（`ACTIVE` 属于短链接状态，不是用户状态）。用户状态统一使用 `NORMAL`。

### **5.1.2 用户登录**
`POST /api/v1/auth/login`

请求：

```plain
{
  "account": "developer01",
  "password": "UserProvidedPassword"
}
```

响应：

```plain
{
  "success": true,
  "code": "SUCCESS",
  "message": "登录成功",
  "data": {
    "accessToken": "ACCESS_TOKEN",
    "tokenType": "Bearer",
    "expiresIn": 1800,
    "refreshToken": "REFRESH_TOKEN",
    "refreshExpiresIn": 604800,
    "user": {
      "userId": 10001,
      "username": "developer01",
      "roles": ["ROLE_USER"],
      "permissions": []
    }
  },
  "traceId": "trace-002",
  "timestamp": "2026-12-05T10:00:00Z"
}
```

**角色编码修正：** 原示例返回 `"roles": ["USER"]`，与 DB Design 4.3 的 `role_code`（`ROLE_USER` / `ROLE_ADMIN`）、SRS 7.1.4 的初始角色、SAD 4.2.5 的角色表全部不一致。统一返回带 `ROLE_` 前缀的完整编码，避免 Gateway 权限比对时再做字符串拼接。

`expiresIn` 与 `refreshExpiresIn` 为**配置默认值**：Access Token 1800 秒、Refresh Token 604800 秒（冻结见 SRS 7.1.2、API-003）。实际生效值由 `app.security.jwt.*` 配置注入，接口返回的是"本次签发实际使用的值"，客户端不得硬编码。

### **5.1.3 Token 刷新**
`POST /api/v1/auth/refresh`

请求：

```plain
{
  "refreshToken": "REFRESH_TOKEN"
}
```

设计要求：

1. 校验 Refresh Token 是否存在、有效、未撤销。
2. 校验对应用户是否仍处于允许登录的状态。
3. 如果采用 Refresh Token 轮换，旧 Token 应撤销，新 Token 应重新签发。
4. 轮换操作必须具备并发安全性，避免同一个旧 Token 被并发重复刷新。
5. 数据库不得保存可直接用于认证的明文 Refresh Token；必须只保存 `token_id` 与 SHA-256 摘要（`sys_refresh_token.token_hash`，DB 4.7）。
6. 返回新 Access Token 和新 Refresh Token。

### **5.1.4 注销**
`POST /api/v1/auth/logout`

请求：

```plain
{
  "refreshToken": "REFRESH_TOKEN"
}
```

设计要求：

+ 撤销当前会话对应的 Refresh Token。
+ 不得误撤销其他设备或其他会话的 Token，除非 SRS 明确要求全端注销。
+ Access Token 的立即失效机制不能仅凭 Refresh Token 撤销就默认实现；其策略需要结合 SAD 的 JWT 校验机制确定。

## **5.2 用户资料接口**
| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/v1/users/me` | 查询当前用户资料 |
| PUT | `/api/v1/users/me` | 修改当前用户资料 |
| PUT | `/api/v1/users/me/password` | 修改当前用户密码 |

**已移除 `GET /api/v1/users/me/permissions`：** 权限摘要统一由 `GET /api/v1/auth/me` 返回。保留两个"能拿到权限"的接口会让前端在刷新时机不一致时出现权限错乱，也违反"同一事实单一来源"。

### **5.2.1 查询与修改资料**
查询资料响应：

```plain
{
  "success": true,
  "code": "SUCCESS",
  "message": "查询成功",
  "data": {
    "userId": 10001,
    "username": "developer01",
    "email": "developer@example.com",
    "nickname": "开发者一号",
    "avatarUrl": null,
    "status": "NORMAL",
    "createdAt": "2026-12-05T10:00:00Z"
  },
  "traceId": "trace-003",
  "timestamp": "2026-12-05T10:00:00Z"
}
```

**职责边界修正：** `GET /api/v1/users/me` 返回**用户资料**（`email`、`nickname`、`avatarUrl`、`status`、`createdAt`），不再返回 `roles`。角色与权限摘要由 `GET /api/v1/auth/me` 返回，避免两个接口输出同一份授权数据、前端出现"两处都能拿权限但可能不一致"的问题。

用户只能修改允许修改的个人资料字段。`userId`、角色、权限、状态等敏感字段不接受普通用户通过资料更新接口修改。

### **5.2.2 修改密码**
`PUT /api/v1/users/me/password`

**本接口为本次校验补齐的缺口：** SRS 7.1.3（FR-USER-003）明确要求"修改密码"，DDD 4.4 有 `ChangePasswordService`、User 聚合有 `changePassword()` 方法，但 API Design 与 SRS 的接口表均未列出该端点。若不补齐，该需求在接口层无法交付。

请求：

```plain
{
  "oldPassword": "UserProvidedPassword",
  "newPassword": "NewProvidedPassword"
}
```

校验与副作用（冻结）：

| 项 | 规则 |
| --- | --- |
| 旧密码校验 | 必填且必须匹配当前 `password_hash`，失败返回 400 `INVALID_CREDENTIALS` |
| 新密码复杂度 | 8–64 字符，需包含字母与数字；不得与旧密码相同 |
| 持久化 | 仅更新 `sys_user.password_hash`（BCrypt），永不返回、不记录明文 |
| 会话处理 | 成功后**撤销该用户全部 Refresh Token**；当前 Access Token 不即时吊销，自然过期 |
| 审计 | 写入 `sys_audit_log`（`operation_type = PASSWORD_CHANGE`，与 4.4 冻结枚举一致），不记录密码内容 |
| 邮箱修改 | V1.0 **不实现邮箱验证码流程**：登录态下 `PUT /users/me` 修改邮箱仅做格式与唯一性校验，验证码流程列入 P2（见 SRS 37 章） |

响应：`200`，`data` 为 `{"passwordChanged": true}`。

## **5.3 管理员用户接口**
| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/v1/admin/users` | 分页查询用户 |
| GET | `/api/v1/admin/users/{userId}` | 查询用户详情 |
| PUT | `/api/v1/admin/users/{userId}/status` | 启用或禁用用户 |
| PUT | `/api/v1/admin/users/{userId}/roles` | 修改用户角色 |


禁用用户请求：

```plain
{
  "status": "DISABLED",
  "reason": "违反平台使用规则"
}
```

**用户禁用传播机制（已冻结，见 SAD 9.7）：**

| 环节 | 冻结行为 |
| --- | --- |
| 接口成功后 | User Service 在事务提交后**同步写** `auth:user:status:{userId} = DISABLED`，并撤销该用户全部 Refresh Token |
| Access Token | **不做即时吊销**，自然过期（30 分钟） |
| Link / AI 感知 | 读 `auth:user:status:{userId}`；未命中调 `GET /internal/v1/users/{userId}/status` 回源，回源结果缓存 60 秒 |
| 敏感写操作 | 状态为 `DISABLED` 立即拒绝（403）；User 接口不可用时 **fail-closed 返回 503** |
| 已有短链接 | 不禁用、不删除，历史统计保留；跳转链路不校验用户状态 |

**接口语义边界（必须写进 OpenAPI 描述）：** 接口返回成功表示"用户状态已持久化且禁用标记已写入状态缓存"，**不等于**所有已签发 Token 立即失效。`Access Token` 在自然过期前仍可访问只读接口。

## **5.4 RBAC 管理接口**
| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/v1/roles` | 角色列表 |
| POST | `/api/v1/roles` | 创建角色 |
| PUT | `/api/v1/roles/{roleId}` | 修改角色 |
| DELETE | `/api/v1/roles/{roleId}` | 删除角色 |
| GET | `/api/v1/permissions` | 权限列表 |
| POST | `/api/v1/roles/{roleId}/permissions` | 分配角色权限 |


RBAC 的角色和权限维护由 User Service 负责。其他服务只消费可信身份与权限上下文，不得直接查询 User Service 的数据库。

# **六、Link Service API 详细设计**
Link Service 是短链接业务的唯一权威服务。

## **6.1 短链接创建**
`POST /api/v1/links`

认证：必须。

请求：

```plain
{
  "originalUrl": "https://example.com/article/1001",
  "customCode": null,
  "title": "示例文章",
  "description": "文章短链接",
  "groupName": "技术文章",
  "tagIds": [101, 102],
  "expireAt": "2027-01-05T10:00:00Z"
}
```

字段说明：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| originalUrl | String | 是 | 原始目标 URL |
| customCode | String | 否 | 用户自定义短码 |
| title | String | 否 | 标题 |
| description | String | 否 | 描述 |
| groupName | String | 否 | 分组属性 |
| tagIds | Long[] | 否 | 标签 ID 集合 |
| expireAt | DateTime | 否 | 过期时间 |


关键约束：

+ URL 仅允许 HTTP/HTTPS。
+ URL 长度上限 **2048**（与 SRS 7.2.1、SAD 4.3.4、DDD 6.3、DB 5.2.2、TD 6.1 一致）。
+ 自动短码采用 SAD 规定的 `SecureRandom + Base62`，长度固定 **7 位**。
+ 自定义短码规则**已冻结**：4–16 位 Base62（`A-Z a-z 0-9`），首字符必须是字母或数字，大小写敏感，不得为系统保留字（`api`、`admin`、`login`、`static` 等）。
+ 短码唯一性由数据库唯一索引兜底，冲突时自动短码最多重试 5 次，自定义短码直接返回 `SHORT_CODE_TAKEN`（409）。
+ 标签必须属于当前用户。
+ 不能信任请求体传入的 `userId`；用户 ID 从经过认证的可信身份上下文获取。
+ 过期时间必须符合业务规则。
+ 创建、Outbox 记录和必要审计应处于 Link Service 的本地事务边界。

响应：

```plain
{
  "success": true,
  "code": "SUCCESS",
  "message": "创建成功",
  "data": {
    "linkId": 10001,
    "shortCode": "a8Kx92B",
    "shortUrl": "https://s.example.com/a8Kx92B",
    "originalUrl": "https://example.com/article/1001",
    "status": "ACTIVE",
    "expireAt": "2027-01-05T10:00:00Z",
    "createdAt": "2026-12-05T10:00:00Z"
  },
  "traceId": "trace-101",
  "timestamp": "2026-12-05T10:00:00Z"
}
```

短链接域名应由环境配置提供，不能硬编码在领域模型中。

## **6.2 短链接查询**
| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/v1/links` | 当前用户短链接分页列表 |
| GET | `/api/v1/links/{linkId}` | 查询短链接详情 |
| GET | `/api/v1/links/code/{shortCode}` | 根据短码查询管理详情 |


列表查询参数：

```plain
GET /api/v1/links?page=1&size=20&status=ACTIVE&groupName=技术文章&keyword=Java
```

响应：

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
        "originalUrl": "https://example.com/article/1001",
        "title": "示例文章",
        "groupName": "技术文章",
        "status": "ACTIVE",
        "expireAt": "2027-01-05T10:00:00Z",
        "createdAt": "2026-12-05T10:00:00Z"
      }
    ],
    "page": 1,
    "size": 20,
    "total": 1,
    "pages": 1
  },
  "traceId": "trace-102",
  "timestamp": "2026-12-05T10:00:00Z"
}
```

**资源归属规则：** 查询 `linkId` 时，Link Service 必须验证该短链接属于当前用户，或者当前用户具备相应管理权限。不能通过前端传入其他用户 ID 绕过隔离。

## **6.3 修改短链接**
`PUT /api/v1/links/{linkId}`

请求：

```plain
{
  "originalUrl": "https://example.com/article/updated",
  "title": "更新后的标题",
  "description": "更新后的描述",
  "groupName": "技术文章",
  "expireAt": "2027-02-05T10:00:00Z",
  "version": 3
}
```

设计要求：

1. 校验资源归属。
2. 加载 Link 聚合。
3. **乐观锁校验**：`version` 必填且必须等于库中当前值，否则返回 409 `RESOURCE_CONFLICT`（`message` 指明版本冲突）。`version` 来自 `GET /links/{linkId}` 的响应；可额外携带 `If-Match: "3"` 请求头，**若同时提供则必须与 `version` 一致**，否则返回 400 `INVALID_PARAMETER`（不接受只给 `If-Match` 而不给 `version`）。
4. 执行领域规则。
5. 更新数据库并将 `version + 1`。
6. 在同一个本地事务写入 Outbox 事件（payload 携带新的 `version`）。
7. Outbox 发布后，Redirect Service 删除对应缓存（不重建）。
8. **不允许**前端修改 `deleted`、`status`、`shortCode` 等受领域规则控制的字段；传入将被忽略（不报错，不生效）。

**为什么必须由客户端回传 `version`：** DB 与 DDD 都用 `version` 做乐观锁，若接口不接收 `version`，两个并发编辑请求都会成功，后写覆盖先写，SRS 7.2.4 第 7 条"避免并发覆盖"将无法兑现。

## **6.4 删除、启用、禁用**
| 方法 | 路径 | 说明 |
| --- | --- | --- |
| DELETE | `/api/v1/links/{linkId}` | 删除短链接 |
| PUT | `/api/v1/links/{linkId}/enable` | 启用短链接 |
| PUT | `/api/v1/links/{linkId}/disable` | 禁用短链接 |


删除采用 DB Design 规定的逻辑删除方式（`deleted=1` + `status=DELETED` + 同一事务写 Outbox），不直接物理删除业务记录。删除为终态，无恢复接口。

禁用请求：

```plain
{
  "reason": "用户主动暂停"
}
```

**`reason` 的落库位置：** 写入 `sl_link_audit_log` 的 `after_data` JSON（形如 `{"status":"DISABLED","reason":"用户主动暂停"}`），**不落 `sl_link` 表**（该表无 `reason` 列，DB 6.3.1 也未定义 `operation_detail` 列）。不要把这条信息设计成 `sl_link` 的新字段。

状态转换必须遵循 DDD 6.5.2 的 Link 聚合状态机：

| 操作 | 允许的起始状态 | 结果状态 |
| --- | --- | --- |
| `DELETE` | `ACTIVE` / `DISABLED` / `EXPIRED` / `BLOCKED` | `DELETED` |
| `enable` | `DISABLED` 且未到期 | `ACTIVE` |
| `disable` | `ACTIVE` | `DISABLED` |

不允许：已删除链接启用、已过期链接通过"启用"绕过过期规则（须改 `expireAt`）、普通用户通过 `enable` 解除管理员封禁（`BLOCKED` 只能用 `/admin/links/{linkId}/unblock`）。

## **6.5 标签接口**
| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/v1/tags` | 查询当前用户标签 |
| POST | `/api/v1/tags` | 创建标签 |
| PUT | `/api/v1/tags/{tagId}` | 修改标签 |
| DELETE | `/api/v1/tags/{tagId}` | 删除标签 |
| PUT | `/api/v1/links/{linkId}/tags` | 设置短链接标签 |


设置标签请求：

```plain
{
  "tagIds": [101, 102]
}
```

Link Service 必须校验标签归属。Link 和 Tag 的关系由 Link Service 自己的数据库维护，不跨服务访问数据库。

## **6.6 管理员链接治理**
| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/v1/admin/links` | 管理员查询链接 |
| PUT | `/api/v1/admin/links/{linkId}/block` | 管理员封禁 |
| PUT | `/api/v1/admin/links/{linkId}/unblock` | 管理员解除封禁 |
| DELETE | `/api/v1/admin/links/{linkId}` | 管理员删除违规链接（逻辑删除） |

**补齐说明：** SRS 7.6.2（FR-ADMIN-002）明确要求"删除违规链接"，但原接口表只有查询、封禁、解封三个端点，该需求无对应接口。现补 `DELETE /api/v1/admin/links/{linkId}`，语义与用户侧 `DELETE /api/v1/links/{linkId}` 相同（`deleted=1` + `status=DELETED` + Outbox + 审计），差异仅在权限校验（`ADMIN`）与审计中的 `operator` 为管理员。


封禁请求：

```plain
{
  "reason": "管理员审核后确认违规"
}
```

管理员封禁必须经过权限校验、Link 聚合状态转换、本地事务、Outbox 和审计记录。

## **6.7 风险记录与复核**
| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/v1/admin/risks` | 风险记录分页查询 |
| GET | `/api/v1/admin/risks/{riskRecordId}` | 风险记录详情 |
| POST | `/api/v1/admin/risks/{riskRecordId}/review` | 管理员复核 |


复核请求：

```plain
{
  "reviewStatus": "APPROVED",
  "reviewComment": "复核后允许使用"
}
```

风险等级、复核状态和来源采用 DB Design 已定义的枚举体系。风险记录的复核不应直接通过 SQL 修改 Link 状态；需要由 Link Service 的应用服务协调 Link 聚合状态转换。

# **七、Redirect Service 接口设计**
Redirect Service 的外部职责是低延迟解析和 HTTP 302 跳转。

## **7.1 公共跳转接口**
`GET /{shortCode}`

认证：否。

请求示例：

```plain
GET /a8Kx92B HTTP/1.1
Host: s.example.com
User-Agent: Mozilla/5.0
Referer: https://example.com/
```

成功响应：

```plain
HTTP/1.1 302 Found
Location: https://example.com/article/1001
Cache-Control: no-store
```

跳转流程（冻结）：

```plain
接收短码请求
      |
      v
短码格式校验
      |
      v
查询 Redis
      |
      +---- 命中 ----> 检查状态与过期时间
      |                       |
      |                       v
      |                    302 跳转
      |
      +---- 未命中 ---> 调用 Link Service
                              |
                              v
                        获取权威数据
                              |
                              v
                         写入 Redis
                              |
                              v
                        检查状态与过期
                              |
                              v
                           302 跳转
                              |
                              v
                        异步投递访问事件
```

注意：

+ 不存在、已删除、已禁用、已封禁、已过期的短链接不得跳转。
+ Redirect Service 不直接访问 `shortlink_link` 数据库。
+ 缓存未命中时回源 Link Service。
+ 跳转事件异步投递，不等待 Analytics 完成。
+ Redis 故障时进行有界回源，避免数据库雪崩。
+ 缓存中的状态不能无限期使用；TTL 和 Outbox 缓存失效共同控制数据陈旧风险。

## **7.2 Redirect 内部查询接口**
Redirect Service 需要调用 Link Service 的内部解析接口：

`GET /internal/v1/links/resolve/{shortCode}`

响应：

```plain
{
  "linkId": 10001,
  "ownerUserId": 1002,
  "shortCode": "a8Kx92B",
  "originalUrl": "https://example.com/article/1001",
  "status": "ACTIVE",
  "expireAt": "2027-01-05T10:00:00Z",
  "deleted": false,
  "version": 3
}
```

这是服务间接口，不是前端公开接口。

内部接口也需要服务身份认证、网络访问限制和超时控制，不能因为路径以 `/internal` 开头就默认安全。

## **7.3 缓存失效事件**
Link Service 在本地事务中写入 Outbox，发布缓存变更事件。Redirect Service 消费事件后删除对应短码缓存。

**事件结构不在此重复定义**：`LinkChanged` 必须使用第 11.1 节的统一信封，payload 见 11.3。原本文此处给出的扁平结构（无信封、无 `producer`/`traceId`）与 11.1 的"所有跨服务事件必须采用统一信封"直接冲突，已删除。

消费者必须幂等：重复投递只导致重复删除（幂等操作），不得造成错误状态回退。事件乱序时以删除为准，不使用事件内字段重建缓存。

# **八、Analytics Service API 详细设计**
Analytics Service 负责访问事件持久化、统计聚合和统计查询。

## **8.1 统计总览**
| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/v1/analytics/overview` | 当前用户统计总览 |
| GET | `/api/v1/analytics/trend` | PV/UV 趋势 |
| GET | `/api/v1/analytics/source` | 来源分析 |
| GET | `/api/v1/analytics/device` | 设备分析 |
| GET | `/api/v1/analytics/links/{linkId}` | 单链接统计 |
| GET | `/api/v1/analytics/links` | **批量链接统计**（按 `linkIds` 一次返回多个链接的 PV/UV） |
| GET | `/api/v1/analytics/links/{linkId}/visits` | 单链接访问明细 |


所有用户维度统计必须由服务端从可信认证上下文获得 `ownerUserId`，不能信任前端随意提交的所有者 ID。

### **8.1.1 批量链接统计**
`GET /api/v1/analytics/links?linkIds=10001,10002,10003&startDate=2026-12-01&endDate=2026-12-05`

**为什么必须有这个接口：** SRS 25.4 要求短链接列表每行展示 PV/UV，但 `GET /api/v1/links` 属于 Link Service、按数据自治不能返回统计值。若前端逐行调用 `/analytics/links/{linkId}`，一页 20 条会产生 20 次请求（N+1），必然拖垮列表页。批量接口把 N 次调用压缩为 1 次。

约束：

| 项 | 规则 |
| --- | --- |
| `linkIds` | 必填，最多 100 个；超出返回 400 `INVALID_PARAMETER` |
| 归属校验 | 逐个校验 `owner_user_id = 当前用户`，不属于的 ID 直接忽略（不报错、不泄露存在性） |
| 缺失数据 | 无访问记录的链接返回 `pv=0, uv=0`，不省略条目 |
| 响应 | `data.items[]`，每项 `{linkId, pv, uv}` |

响应示例：

```plain
{
  "success": true,
  "code": "SUCCESS",
  "message": "查询成功",
  "data": {
    "items": [
      { "linkId": 10001, "pv": 3200, "uv": 2100 },
      { "linkId": 10002, "pv": 0, "uv": 0 }
    ]
  },
  "traceId": "trace-205",
  "timestamp": "2026-12-05T10:00:00Z"
}
```

## **8.2 总览查询**
`GET /api/v1/analytics/overview?startDate=2026-12-01&endDate=2026-12-05`

响应：

```plain
{
  "success": true,
  "code": "SUCCESS",
  "message": "查询成功",
  "data": {
    "totalPv": 12580,
    "totalUv": 8300,
    "topLinks": [
      {
        "linkId": 10001,
        "shortCode": "a8Kx92B",
        "pv": 3200,
        "uv": 2100
      }
    ]
  },
  "traceId": "trace-201",
  "timestamp": "2026-12-05T10:00:00Z"
}
```

**`activeLinks` 已从响应中移除（本版冻结决定）：** 该值属于 Link Service 的权威数据（`sl_link` 中 `status='ACTIVE' AND deleted=0`），Analytics 无法在不跨库查询的前提下给出。若保留该字段，只有两种实现——Analytics 跨库查询 Link 数据库（违反数据自治），或每次统计请求同步调用 Link Service（把首页 P95 绑到两个服务）。两者都不可接受。

**替代方案：** 首页"短链接总数 / 活跃数"由前端调用 `GET /api/v1/links?status=ACTIVE&page=1&size=1` 读取 `data.total`，与统计接口并行请求。该方案零新增接口，且各字段归属清晰。

## **8.3 趋势查询**
`GET /api/v1/analytics/trend?startDate=2026-12-01&endDate=2026-12-05&metric=PV`

响应：

```plain
{
  "success": true,
  "code": "SUCCESS",
  "message": "查询成功",
  "data": {
    "metric": "PV",
    "items": [
      {
        "date": "2026-12-01",
        "value": 120
      },
      {
        "date": "2026-12-02",
        "value": 160
      }
    ]
  },
  "traceId": "trace-202",
  "timestamp": "2026-12-05T10:00:00Z"
}
```

## **8.4 来源和设备分析**
| 方法 | 路径 | 参数 |
| --- | --- | --- |
| GET | `/api/v1/analytics/source` | `startDate`、`endDate`、可选 `linkId` |
| GET | `/api/v1/analytics/device` | `startDate`、`endDate`、可选 `linkId` |


来源分类、设备分类必须由 Analytics 的统一解析策略产生。不能让前端自由提交分类值并直接累计统计。

## **8.5 访问明细**
`GET /api/v1/analytics/links/{linkId}/visits?page=1&size=20`

访问明细可能包含匿名访客标识、来源和设备等信息。默认不向普通用户暴露原始 IP、完整敏感 Referer 或其他不必要的个人信息。

## **8.6 访问事件消费接口边界**
访问事件由 Redirect Service 通过 RabbitMQ 发布，Analytics Service 消费，不通过普通前端 API 写入。

事件的权威持久化和幂等处理流程：

```plain
RabbitMQ
    |
    v
Analytics Consumer
    |
    v
校验事件结构
    |
    v
eventId 幂等检查
    |
    v
写入 sl_visit_event
    |
    v
更新 PV/UV/来源/设备聚合
    |
    v
事务提交
    |
    v
ACK
```

事件消费应将明细落库、幂等记录和聚合更新放在可保证一致性的本地事务中。若同一个事件已处理，则不能再次累计 PV/UV。

# **九、AI Service API 详细设计**
AI Service 负责 AI 能力编排，但不拥有短链接或统计数据的权威事实。

## **9.1 AI 接口清单**
| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/v1/ai/conversations` | 创建会话 |
| GET | `/api/v1/ai/conversations` | 会话列表 |
| GET | `/api/v1/ai/conversations/{conversationId}` | 会话详情 |
| DELETE | `/api/v1/ai/conversations/{conversationId}` | 删除或关闭会话，按 SRS 规则 |
| GET | `/api/v1/ai/conversations/{conversationId}/messages` | 消息历史 |
| POST | `/api/v1/ai/chat` | 非流式对话 |
| POST | `/api/v1/ai/chat/stream` | SSE 流式对话 |
| POST | `/api/v1/ai/links/suggestions` | 智能创建建议 |
| POST | `/api/v1/ai/links/confirm` | 用户确认后创建 |
| POST | `/api/v1/ai/analytics/query` | 自然语言统计查询 |
| POST | `/api/v1/ai/reports` | 生成运营报告 |
| GET | `/api/v1/ai/reports` | 报告列表 |
| GET | `/api/v1/ai/reports/{reportId}` | 报告详情 |


## **9.2 创建会话**
`POST /api/v1/ai/conversations`

请求：

```plain
{
  "title": "短链接运营分析"
}
```

响应：

```plain
{
  "success": true,
  "code": "SUCCESS",
  "message": "创建成功",
  "data": {
    "conversationId": "conv_01JEXAMPLE",
    "title": "短链接运营分析",
    "status": "ACTIVE",
    "createdAt": "2026-12-05T10:00:00Z"
  },
  "traceId": "trace-301",
  "timestamp": "2026-12-05T10:00:00Z"
}
```

## **9.3 AI 非流式对话**
`POST /api/v1/ai/chat`

请求：

```plain
{
  "conversationId": "conv_01JEXAMPLE",
  "message": "分析一下我最近一周的短链接访问情况"
}
```

设计要求：

+ 会话必须属于当前用户。
+ AI 调用 Analytics Tool 查询真实统计数据。
+ AI 不得直接访问 Analytics 数据库。
+ 统计结果必须能追溯到工具返回值。
+ 模型输出不能把推测当成事实。
+ 模型失败、工具失败和参数校验失败应返回可区分的错误码。

## **9.4 AI SSE 流式对话**
`POST /api/v1/ai/chat/stream`

请求：

```plain
{
  "conversationId": "conv_01JEXAMPLE",
  "message": "帮我分析最近一周访问量最高的短链接"
}
```

响应头：

```plain
Content-Type: text/event-stream
Cache-Control: no-cache
Connection: keep-alive
```

事件示例：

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

错误事件：

```plain
event: error
data: {"code":"AI_MODEL_UNAVAILABLE","message":"AI 服务暂时不可用"}

event: done
data: {"requestId":"req_001"}
```

SSE 实施约束：

1. Gateway 和 Nginx 需要关闭该路由不适合流式响应的缓冲行为。
2. 客户端断开后，应取消或释放可取消的模型调用和相关资源。
3. 不能因为连接断开就丢失已经产生的必要审计信息。
4. 流式响应中不得输出内部密钥、系统 Prompt 或未经授权的工具参数。
5. 首 Token 延迟目标沿用 SAD，不把模型服务自身的 SLA 当成平台 SLA。

## **9.5 AI 智能创建建议**
`POST /api/v1/ai/links/suggestions`

请求：

```plain
{
  "conversationId": "conv_01JEXAMPLE",
  "message": "帮我把这个地址生成短链接：https://example.com/article/1001"
}
```

响应：

```plain
{
  "success": true,
  "code": "SUCCESS",
  "message": "已生成创建建议，请确认",
  "data": {
    "suggestionId": "sug_001",
    "originalUrl": "https://example.com/article/1001",
    "customCode": null,
    "title": "示例文章",
    "description": "AI 提取的描述",
    "groupName": "技术文章",
    "tagIds": [],
    "expireAt": null,
    "status": "PENDING_CONFIRMATION"
  },
  "traceId": "trace-302",
  "timestamp": "2026-12-05T10:00:00Z"
}
```

**字段对齐：** 建议响应字段与 `ai_message.structured_content`（DB 9.3）及 TD 11.4 完全一致——`originalUrl`、`customCode`、`title`、`description`、`groupName`、`tagIds`、`expireAt`，外加服务端生成的 `suggestionId` 与 `status`。前端确认页直接使用该结构渲染，**不重新解析模型原文**。标签使用 `tagIds` 而非名称数组，避免"名称→ID"的隐式推断。

该接口只生成建议，不创建短链接。

## **9.6 用户确认创建**
`POST /api/v1/ai/links/confirm`

请求：

```plain
{
  "suggestionId": "sug_001",
  "confirmed": true
}
```

执行逻辑：

```plain
用户提交确认
      |
      v
AI Service 校验建议归属
      |
      v
校验建议状态
      |
      v
读取已确认的结构化建议
      |
      v
调用 Link Service 创建接口
      |
      v
Link Service 再次执行权限与业务校验
      |
      v
创建短链接
      |
      v
保存 AI 调用结果
      |
      v
返回创建结果
```

重要约束：

+ 不接受客户端自行构造一份 `originalUrl` 后声称这是已确认的 AI 建议。
+ `suggestionId` 必须与当前用户、会话及建议状态绑定。
+ 建议不能重复消费。
+ 最终创建必须经过 Link Service 的权限和业务规则。
+ AI 不能直接操作 Link 数据库。
+ 即使用户确认，也不能绕过 URL 校验、短码唯一性和资源规则。

响应（创建成功，HTTP 201）：

```plain
{
  "success": true,
  "code": "SUCCESS",
  "message": "创建成功",
  "data": {
    "suggestionId": "sug_001",
    "suggestionStatus": "COMPLETED",
    "linkId": 10001,
    "shortCode": "a8Kx92B",
    "shortUrl": "https://s.example.com/a8Kx92B"
  },
  "traceId": "trace-303",
  "timestamp": "2026-12-05T10:00:00Z"
}
```

失败语义：

| 场景 | HTTP | 错误码 |
| --- | --- | --- |
| 建议不存在或不属于当前用户 | 404 | `SUGGESTION_NOT_FOUND` |
| 建议已被消费（重复确认） | 409 | `SUGGESTION_CONSUMED` |
| `confirmed=false`（用户拒绝） | 200 | `SUCCESS`，`suggestionStatus = REJECTED` |
| Link Service 创建失败 | 4xx/5xx | 透传 Link 侧错误码，`suggestionStatus = FAILED` |

## **9.7 自然语言统计查询**
`POST /api/v1/ai/analytics/query`

请求：

```plain
{
  "conversationId": "conv_01JEXAMPLE",
  "question": "最近七天访问量最高的五个短链接是什么？"
}
```

AI Service 应将自然语言转换为受控查询参数，再调用 Analytics Service。

不允许模型生成任意 SQL 并直接执行。

工具参数示例：

```plain
{
  "metric": "PV",
  "startDate": "2026-11-29",
  "endDate": "2026-12-05",
  "limit": 5,
  "sort": "DESC"
}
```

服务端还必须对查询范围、排序字段、返回数量和用户资源范围进行校验。

## **9.8 AI 运营报告**
`POST /api/v1/ai/reports`

请求：

```plain
{
  "reportType": "WEEKLY",
  "startDate": "2026-11-29",
  "endDate": "2026-12-05"
}
```

报告生成应当先从 Analytics 获取统计事实，再由 AI 生成自然语言解释和建议。

报告必须区分：

+ 统计事实：由 Analytics 返回。
+ 分析解释：由 AI 生成。
+ 建议：AI 根据事实生成，不等同于已经执行的业务动作。

**已冻结：同步生成。** `POST /api/v1/ai/reports` 在请求内完成统计取数与报告落库，成功返回 HTTP 201 与完整报告（见 API-010 与第十七章对齐表）。V1.0 不使用 202 异步占位，避免前端出现"轮询"或"报告未就绪"的额外状态。

# **十、微服务内部 API 契约**
外部 API 是给前端使用的，内部 API 是服务之间的契约。两者需要分开管理，避免前端接口直接暴露内部领域模型。

## **10.1 User Service 内部接口**
| 方法 | 内部路径 | 调用方 | 用途 |
| --- | --- | --- | --- |
| GET | `/internal/v1/users/{userId}/status` | Link、AI | 查询用户状态（响应：`{"userId":10001,"status":"NORMAL"}`） |
| POST | `/internal/v1/auth/token/validate` | Gateway（按认证架构需要） | Token 校验 |
| GET | `/internal/v1/users/{userId}/permissions` | 需要权限信息的服务 | 获取授权信息 |
| GET | `/internal/v1/audit-logs` | Gateway | 审计日志查询（供 `/admin/audit-logs` 聚合，读 `sys_audit_log`） |

**调用约束（与 SAD 9.7 一致）：**

1. 内部接口不是要求所有服务在每次请求中都同步查询 User Service。JWT 的本地校验、权限变更机制仍按 SAD 的安全架构实施。
2. `/internal/v1/users/{userId}/status` **仅用于** `auth:user:status` 缓存未命中时的回源，回源结果由调用方缓存 60 秒。
3. 该接口不可用时，Link / AI 的敏感写操作必须 **fail-closed**（返回 503），不得默认放行。
4. 跳转链路（Redirect Service）**不调用**该接口，以保证跳转零额外依赖。

## **10.2 Link Service 内部接口**
| 方法 | 内部路径 | 调用方 | 用途 |
| --- | --- | --- | --- |
| GET | `/internal/v1/links/resolve/{shortCode}` | Redirect | 短码解析 |
| POST | `/internal/v1/links` | AI | AI 确认后创建短链接 |
| GET | `/internal/v1/links/{linkId}/summary` | AI（按需求需要） | 获取授权范围内的短链接摘要 |
| GET | `/internal/v1/audit-logs` | Gateway | 审计日志查询（供 `/admin/audit-logs` 聚合，读 `sl_link_audit_log`） |


内部创建接口仍必须校验用户身份、URL、短码、过期时间和幂等键。不能因为调用方是 AI Service 就跳过业务校验。

**必填请求头（已冻结）：** `X-Service-Token`（调用方服务身份）+ `X-User-Id`（本次操作的最终用户，由 AI 从自己已验证的会话上下文注入）+ `Idempotency-Key`（幂等键）。服务端以 `X-User-Id` 作为归属判定的唯一来源，请求体不接受也不回显 `userId`。

## **10.3 Analytics Service 内部接口**
| 方法 | 内部路径 | 调用方 | 用途 |
| --- | --- | --- | --- |
| POST | `/internal/v1/analytics/query` | AI | 受控统计查询 |
| GET | `/internal/v1/analytics/links/{linkId}/summary` | AI | 获取单链接统计摘要 |
| GET | `/internal/v1/analytics/overview` | AI | 获取用户统计概览 |
| GET | `/internal/v1/analytics/links` | AI | 批量链接统计（与外部 8.1.1 同契约，供 AI 工具 `listUserLinks` 组合使用） |


Analytics 必须根据可信调用身份和用户上下文限制查询范围。不能仅凭 AI 传入一个 `userId` 就允许访问该用户数据。

**已冻结的传递方式：** 用户上下文只经请求头 `X-User-Id` 传递，并且必须与 `X-Service-Token` 同时出现；`X-Service-Token` 通过校验是信任 `X-User-Id` 的前提。查询参数与请求体中**不再**接受 `ownerUserId`，接收方以请求头为准，从而消除"客户端自报 userId"的越权面。

## **10.4 AI Service 内部接口**
| 方法 | 内部路径 | 调用方 | 用途 |
| --- | --- | --- | --- |
| GET | `/internal/v1/audit-logs` | Gateway | 审计日志查询（供 `/admin/audit-logs` 聚合，读 `ai_request_log`） |

AI 侧审计不需要新增表：`ai_request_log` 已包含 `user_id`、`call_type`、`status`、`suggestion_id`、`created_at`，按 4.4 的字段映射返回即可。

## **10.5 内部调用认证**
推荐内部调用使用独立服务身份认证，并结合内部网络隔离：

```plain
AI Service
    |
    | 服务身份凭据
    v
Link Service
    |
    | 验证调用服务身份
    v
读取可信用户上下文
    |
    v
执行资源归属校验
    |
    v
执行业务操作
```

需要区分两个身份：

+ **调用服务身份**：证明请求来自 AI Service、Redirect Service 等受信服务。
+ **最终用户身份**：说明本次操作代表哪个用户执行。

不能把 `X-User-Id` 这种普通请求头当成可信身份。用户身份必须由 Gateway 或经过验证的内部调用凭据安全传递，接收方需要验证其可信来源。

**V1.0 冻结规则（消除歧义）：**

1. 外部入口：Gateway 校验 JWT 后**覆盖写入** `X-User-Id`，并删除客户端伪造的该头；业务服务只接受来自内部网络的请求。
2. 服务间调用：调用方必须同时发送 `X-Service-Token` 与 `X-User-Id`。接收方先校验服务令牌，通过后才把 `X-User-Id` 视为可信用户上下文。
3. 缺少 `X-Service-Token` → 401 `UNAUTHORIZED`；令牌有效但缺 `X-User-Id` 且该接口需要用户上下文 → 400 `INVALID_PARAMETER`。
4. 上述两条为**强制**要求（与 7.2 一致），不接受"推荐实现"的解释。

# **十一、消息事件契约**
消息事件属于服务间集成契约，不是 HTTP API，也不能与数据库 Entity 混为一谈。

## **11.1 统一事件信封**
所有跨服务事件**必须**采用统一信封（冻结）：

```plain
{
  "eventId": "evt_01JEXAMPLE",
  "eventType": "LinkChanged",
  "eventVersion": 1,
  "occurredAt": "2026-12-05T10:00:00Z",
  "producer": "link-service",
  "traceId": "trace-001",
  "payload": {}
}
```

字段说明：

| 字段 | 说明 |
| --- | --- |
| eventId | 全局唯一事件 ID |
| eventType | 事件类型 |
| eventVersion | 事件契约版本 |
| occurredAt | 事件产生时间 |
| producer | 生产者服务 |
| traceId | 关联调用链 |
| payload | 业务事件内容 |


事件版本用于兼容演进。消费者不能假设未来所有事件都只有当前字段。

## **11.2 Link 领域事件与集成事件**
DDD 中的领域事件表达领域内发生的事实，例如：

+ `LinkCreated`
+ `LinkUpdated`
+ `LinkDisabled`
+ `LinkDeleted`
+ `LinkBlocked`
+ `LinkUnblocked`

这些事件可以在 Link Service 内部产生。

只有需要跨服务传播的事件才转换为集成事件并通过 Outbox 发布。不能把所有领域事件无差别地发布到 RabbitMQ。

## **11.3 缓存变更事件**
事件类型：`LinkChanged`

```plain
{
  "eventId": "evt-link-changed-001",
  "eventType": "LinkChanged",
  "eventVersion": 1,
  "occurredAt": "2026-12-05T10:00:00Z",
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

Redirect Service 消费后根据短码清除缓存。

**冻结为删除策略**：消费方只按 `shortCode` 删除 `sl:link:{shortCode}`，**不得**用事件中携带的字段直接重建缓存。删除后下一次请求从 Link Service 回源获取权威数据，可消除事件乱序导致"旧值覆盖新值"的风险。`changeType` 取值 `CREATED / UPDATED / DELETED / STATUS_CHANGED`，仅用于日志与指标，不改变消费行为（一律删除）。

## **11.4 访问事件**
事件类型：`LinkVisited`

```plain
{
  "eventId": "evt-visit-001",
  "eventType": "LinkVisited",
  "eventVersion": 1,
  "occurredAt": "2026-12-05T10:00:00Z",
  "producer": "redirect-service",
  "traceId": "trace-002",
  "payload": {
    "linkId": 10001,
    "ownerUserId": 1002,
    "shortCode": "a8Kx92B",
    "eventTime": "2026-12-05T10:00:00Z",
    "visitorHash": "hmac-anonymous-value",
    "ipHash": "anonymous-ip-hash",
    "referer": "https://example.com/",
    "sourceType": "REFERRAL",
    "deviceType": "DESKTOP",
    "browser": "Chrome",
    "os": "Windows"
  }
}
```

这里的 `ownerUserId` 是访问事件发生时短链接所属用户的快照信息。Analytics 不应为了处理一条访问事件而同步查询 User 或 Link 数据库。

隐私要求：

+ 不长期保存原始 IP。
+ 访客标识使用 HMAC 等匿名化方案。
+ Referer 需要过滤敏感查询参数。
+ User-Agent 可解析为设备、浏览器和操作系统分类，避免无限制保存原始数据。
+ HMAC 密钥必须安全管理，并考虑轮换策略。

## **11.5 RabbitMQ 消费可靠性**
| 环节 | 设计要求 |
| --- | --- |
| 生产端 | Publisher Confirm |
| Exchange | Durable |
| Queue | Durable |
| Message | 持久化 |
| 消费端 | 手动 ACK |
| 幂等 | eventId 唯一约束 |
| 重试 | 有限次数 |
| 死信 | DLQ |
| 监控 | 发布失败、积压、消费失败、死信数量 |


特别注意：访问事件消费需要防止“明细插入成功，但聚合统计更新失败”导致数据不一致。应在 Analytics 的本地事务内完成幂等判断、明细写入和统计更新，再 ACK 消息。

# **十二、接口安全与权限矩阵**
## **12.1 角色权限矩阵**
以下是接口授权设计基线，最终权限编码需要与 SRS 中的角色和权限定义保持一致。

| 操作 | 未登录用户 | 普通用户 | 管理员 |
| --- | --- | --- | --- |
| 用户注册 | 允许 | 允许 | 允许 |
| 用户登录 | 允许 | 允许 | 允许 |
| 公共短链接跳转 | 允许 | 允许 | 允许 |
| 查看自己的资料 | 禁止 | 允许 | 允许 |
| 创建短链接 | 禁止 | 允许 | 按权限 |
| 修改自己的短链接 | 禁止 | 允许 | 按权限 |
| 删除自己的短链接 | 禁止 | 允许 | 按权限 |
| 查询自己的统计 | 禁止 | 允许 | 允许 |
| 使用 AI | 禁止 | 允许 | 按权限 |
| 管理用户 | 禁止 | 禁止 | 允许 |
| 管理角色权限 | 禁止 | 禁止 | 允许 |
| 管理员封禁链接 | 禁止 | 禁止 | 允许 |
| 风险复核 | 禁止 | 禁止 | 允许 |


管理员并不意味着可以绕过所有业务规则。管理员操作同样需要审计记录。

## **12.2 资源归属校验**
所有权校验必须在对应业务服务执行。

例如：

```plain
public LinkDetail getLink(Long linkId, Long currentUserId) {

    Link link = linkRepository.findById(linkId)
        .orElseThrow(LinkNotFoundException::new);

    if (!link.getUserId().equals(currentUserId)) {
        throw new ForbiddenException();
    }

    return LinkDetail.from(link);
}
```

这只是表达领域规则的示例。实际代码应将查询、授权和领域对象转换放在正确的应用层与领域层边界内。

## **12.3 幂等性设计**
重点接口：

| 接口 | 幂等策略 |
| --- | --- |
| 用户注册 | 用户名、邮箱唯一索引 |
| 短链接创建 | Idempotency-Key + 唯一短码 |
| AI 确认创建 | suggestionId 状态机 + 幂等键 |
| 管理员封禁 | 状态转换幂等 |
| 管理员解除封禁 | 状态转换幂等 |
| RabbitMQ 消费 | eventId 唯一索引 |
| Token 刷新 | Refresh Token 轮换并发控制 |


幂等键处理逻辑：

```plain
收到请求
   |
   v
读取 Idempotency-Key
   |
   v
查询幂等记录
   |
   +---- 已完成 ----> 返回已保存结果
   |
   +---- 处理中 ----> 返回处理中或冲突
   |
   +---- 不存在 ----> 执行业务
                         |
                         v
                    保存执行结果
                         |
                         v
                    返回响应
```

如果使用数据库持久化幂等记录，必须明确记录的唯一约束、状态、过期策略和并发控制。不能只依赖 Redis 的短暂锁就声称永久幂等。

# **十三、DTO、领域模型和数据库模型隔离**
接口层不能直接暴露数据库 Entity，也不能把前端请求对象直接传入领域聚合。

推荐分层：

```plain
HTTP Request
     |
     v
Request DTO
     |
     v
Controller
     |
     v
Application Command
     |
     v
Application Service
     |
     v
Domain Model
     |
     v
Repository Interface
     |
     v
Infrastructure Repository
     |
     v
MyBatis-Plus Entity
     |
     v
MySQL
```

例如：

| 对象 | 所属层 | 用途 |
| --- | --- | --- |
| `CreateLinkRequest` | Interfaces | 接收 HTTP 请求 |
| `CreateLinkCommand` | Application | 应用层命令 |
| `Link` | Domain | 领域聚合根 |
| `ShortCode` | Domain | 短码值对象 |
| `LinkEntity` | Infrastructure | 数据库映射 |
| `LinkResponse` | Interfaces | 返回 HTTP 响应 |


**严禁将 MyBatis-Plus Entity 直接作为 Controller 返回值。**

原因：

+ 数据库字段不一定等于对外契约。
+ Entity 可能包含敏感字段。
+ 数据库变更不应自动改变外部 API。
+ 聚合行为不应退化为简单 CRUD。
+ 对外接口需要独立版本演进。

# **十四、API 与 DDD、DB Design 的映射关系**
| API 操作 | DDD 对象 | 数据库对象 | 事务边界 |
| --- | --- | --- | --- |
| 用户注册 | User | sys_user | User 本地事务 |
| 用户登录 | User、RefreshToken | sys_user、sys_refresh_token | User 本地事务 |
| Token 刷新 | RefreshToken | sys_refresh_token | User 本地事务 |
| 用户禁用 | User | sys_user | User 本地事务 + 事件传播 |
| 创建短链接 | Link | sl_link | Link 本地事务 |
| 修改短链接 | Link | sl_link、sl_outbox_event | Link 本地事务 |
| 删除短链接 | Link | sl_link、sl_outbox_event | Link 本地事务 |
| 标签管理 | Tag | sl_link_tag、sl_link_tag_relation | Link 本地事务 |
| 风险复核 | RiskRecord、Link | sl_risk_record、sl_link、sl_link_audit_log | Link 本地事务 |
| 短码解析 | RedirectEntry | Redis | 无 MySQL 业务事务 |
| 访问事件消费 | VisitEvent | sl_visit_event | Analytics 本地事务 |
| PV/UV 聚合 | DailyStats | 对应统计表 | Analytics 本地事务 |
| AI 会话 | Conversation | ai_conversation | AI 本地事务 |
| AI 消息 | Message | ai_message | AI 本地事务 |
| AI 调用 | AIRequest | ai_request_log | AI 本地事务 |
| Token 统计 | TokenUsage | ai_token_usage | AI 本地事务 |
| AI 报告 | AIReport | ai_report | AI 本地事务 |


注意：AI 调用 Link 或 Analytics 是跨服务调用，不属于 AI 数据库事务。不能使用一个本地数据库事务假装实现跨服务原子提交。

# **十五、接口契约测试与验收标准**
## **15.1 接口测试分层**
| 测试层 | 测试内容 | 主要工具 |
| --- | --- | --- |
| DTO 测试 | 字段、格式、校验 | JUnit 5、Validator |
| Controller 测试 | HTTP 状态码、响应结构 | Spring Boot Test |
| Application 测试 | 用例流程、权限、事务 | JUnit 5、Mockito |
| Domain 测试 | 状态机、不变量 | JUnit 5 |
| Repository 测试 | SQL、索引、映射 | Testcontainers |
| API 契约测试 | 请求响应兼容 | OpenAPI、契约测试 |
| 服务集成测试 | Feign、RabbitMQ、Redis | Testcontainers |
| 安全测试 | 越权、Token、注入 | 集成测试与安全测试 |
| 性能测试 | QPS、P95、P99 | JMeter 或 Gatling |


## **15.2 P0 核心链路验收**
**P0：短链接创建与跳转**

- [ ] 创建短链接成功。
- [ ] 自动短码符合 7 位 Base62 规则。
- [ ] 数据库唯一索引能处理短码冲突。
- [ ] 不同用户不能查询或修改彼此的链接。
- [ ] 删除、禁用、过期链接不能跳转。
- [ ] 跳转成功返回 HTTP 302。
- [ ] 缓存未命中能回源 Link Service。
- [ ] Link 更新后缓存能够失效。  


**P0：访问统计**

- [ ] Redirect 异步发布访问事件。
- [ ] RabbitMQ 重复投递不会重复累计 PV。
- [ ] UV 去重遵循冻结后的统计口径。
- [ ] 访问统计失败不阻塞 302。
- [ ] 来源、设备统计能够正确查询。  


**P0：AI 安全业务闭环**

- [ ] AI 生成创建建议。
- [ ] 未确认建议不会创建短链接。
- [ ] 确认后由 Link Service 创建。
- [ ] AI 统计问答使用真实 Analytics 数据。
- [ ] 用户不能访问其他用户的会话和报告。
- [ ] AI 不能执行任意 SQL。  


**P0：认证与权限**

- [ ] 注册、登录、Token 刷新、注销。
- [ ] 普通用户不能调用管理员接口。
- [ ] 用户禁用后，创建短链接和使用 AI 的限制生效。
- [ ] 内部服务身份不能被普通外部请求伪造。

## **15.3 性能验收**
继续沿用 SAD 的性能目标：

| 指标 | 目标 |
| --- | --- |
| 短链接跳转 P95 | ≤ 100ms |
| 短链接跳转 P99 | ≤ 200ms |
| 跳转初始吞吐 | 200 QPS |
| 普通查询 P95 | ≤ 500ms |
| 普通业务初始吞吐 | 50 QPS |
| 短链接创建 P95 | ≤ 800ms，不含 AI |
| AI 首 Token P95 | ≤ 5s |
| AI 非流式 P95 | ≤ 15s |
| 统计更新延迟 P95 | ≤ 10s |
| 正常负载错误率 | 低于 1% |


以上均为测试目标，必须在实际部署环境中验证。

# **十六、API Design 待冻结事项（已全部关闭）**

> 本章状态：**已关闭（CLOSED）**。下表 15 项均已在六文档交叉校验中给出冻结结论，进入编码阶段时以"冻结结论"为准。

| 编号 | 事项 | 冻结结论 | 影响 |
| --- | --- | --- | --- |
| API-001 | 自定义短码长度和字符集 | 4–16 位 Base62，首字符字母或数字，大小写敏感，保留字清单 | Link |
| API-002 | 用户名、邮箱、密码格式规则 | 用户名 4–32 字符；邮箱 RFC 5322；密码 8–64 字符且需复杂度 | User |
| API-003 | Access/Refresh Token 有效期 | Access 1800s，Refresh 604800s（配置化，非硬编码） | User |
| API-004 | Refresh Token 轮换规则 | **启用轮换**：旧 Token 原子撤销，新 Token 重新签发 | User |
| API-005 | 用户禁用后 JWT 即时失效机制 | Redis `auth:user:status:{userId}` + 敏感写操作 fail-closed；不承诺全域零延迟吊销 | 全服务 |
| API-006 | 删除后是否支持恢复 | **不支持**，`DELETED` 终态，无恢复接口 | Link |
| API-007 | UV 去重算法与跨日规则 | `HMAC-SHA256(daily_secret, ip+UA)`，`(link_id, stat_date, visitor_hash)` 去重，跨日重计 | Analytics |
| API-008 | 来源 UV 归因方式 | 首次来源归因 | Analytics |
| API-009 | 统计时区 | `stat_date` 按 UTC+08:00 计算；时间字段存 UTC，展示按前端时区 | Analytics |
| API-010 | AI 报告同步或异步 | **同步生成**，`POST /api/v1/ai/reports` 返回 201 + 报告内容 | AI |
| API-011 | AI 会话和消息保留周期 | 配置化 `app.retention.ai-conversation-days` | AI |
| API-012 | AI 调用费用及用户配额 | 用户级限流 + 单次 Token 上限 + 每日额度，按 SAD 成本治理原则 | AI |
| API-013 | 管理员角色和权限编码 | `ROLE_USER` / `ROLE_ADMIN`，权限编码见 SRS 7.1.4 | User |
| API-014 | 风险等级和复核状态 | 等级 `LOW/MEDIUM/HIGH`；复核 `PENDING/APPROVED/REJECTED/BLOCKED`；来源 `RULE/AI/MANUAL` | Link |
| API-015 | 风险路由归属 | `/api/v1/admin/risks/**` → **Link Service**（SAD 已修订） | SAD/Link |

**冻结原则：** 若后续确需调整，必须走 SRS 第 32 章变更流程（C2 及以上），并同步更新 OpenAPI 契约与本表，不得先写死代码再补文档。

# **十七、本版修订记录（交叉校验修正）**

| 编号 | 修正位置 | 原内容 | 修正后 | 依据 |
| --- | --- | --- | --- | --- |
| API-C01 | 文档头 / 一 | 版本 V1.0.0，上游为 V1.0.0 | V1.0.0-FROZEN，上游全部 V1.0.0-FROZEN + 冻结声明 | 六文档统一版本 |
| API-C02 | 5.1.1 注册响应 | `status: "ACTIVE"` | `status: "NORMAL"` | DB 4.2.2 |
| API-C03 | 5.1.2 登录响应 | `roles: ["USER"]` | `roles: ["ROLE_USER"]` | DB 4.3、SAD 4.2.5 |
| API-C04 | 5.2 资料响应 | 含 `roles`，与 `/auth/me` 重复 | 移除 `roles`，补 `nickname`/`avatarUrl`，职责与 `/auth/me` 分离 | SRS 17 |
| API-C05 | 5.3 禁用说明 | "仍需落实 SAD 待冻结传播机制" | 冻结为状态缓存 + fail-closed 的完整表格 | SAD 9.7（关闭 API-005） |
| API-C06 | 10.1 内部接口 | 仅列路径，无响应契约与约束 | 补 `status` 响应结构 + 4 条调用约束 | SAD 9.7 |
| API-C07 | 16 | 15 项"待冻结" | 全部给出冻结结论并标记关闭 | 本轮校验成果 |
| API-C08 | 5.2 | 缺修改密码端点（SRS FR-USER-003 有需求、DDD 有服务） | 新增 `PUT /api/v1/users/me/password` + 5.2.2 完整契约 | SRS 7.1.3、DDD 4.4 |
| API-C09 | 6.6 | 缺管理员删除违规链接（FR-ADMIN-002 已要求） | 新增 `DELETE /api/v1/admin/links/{linkId}` | SRS 7.6.2 |
| API-C10 | 4.1 | `/api/v1/admin/analytics/**` 为悬空路由（四份文档均无对应端点） | 删除该行并说明管理员统计走 `/api/v1/analytics/**` | SRS 20/22 |
| API-C11 | 3.4 | 领域错误码只举例 4 个，且 `SHORT_CODE_DUPLICATED` 与 `SHORT_CODE_TAKEN` 同义并存 | 补完整 14 项领域码表，合并为 `SHORT_CODE_TAKEN` | 文档自洽 |
| API-C12 | 6.1 | "自定义短码规则仍以待确认事项为准" | 冻结为 4–16 位 Base62 + 保留字；URL 上限写明 2048 | SRS 7.2.1 |
| API-C13 | 9.4 / 9.5 | SSE 工具名 `queryAnalytics` 不在白名单；建议响应缺 `customCode`/`tagIds` | 改 `getAnalyticsOverview`；响应字段与 `structured_content` 对齐 | TD 11.1 / 11.4、DB 9.3 |
| API-C14 | 9.6 | 确认创建无响应示例与失败语义 | 补 201 响应、4 类失败错误码与 `suggestionStatus` | DDD 9.5 |
| API-C15 | 51 | "未冻结的 UV 口径、自定义短码规则仍标记待确认" | 改为已冻结表述 | 本版冻结结论 |
| API-C16 | 7.3 | 缓存失效事件示例为扁平结构，与 11.1「必须统一信封」冲突 | 删除重复定义，指向 11.1/11.3，并写明乱序以删除为准 | 本文 11.1 |
| API-C17 | 8.1 / 8.2 | 缺批量统计接口（列表页 N+1）；`activeLinks` 无法在不跨库的前提下由 Analytics 提供 | 新增 8.1.1 批量接口；移除 `activeLinks` 并给出替代方案 | SRS 25.3 / 25.4 |
| API-C18 | 11.1 / 11.3 | "建议采用统一信封""建议采用删除策略" | 改为冻结（必须 / 冻结为） | 本版冻结结论 |
| API-C19 | 一–四 章 | 前四章用 `##`，五章起用 `#`，同级标题层级不一致 | 统一为 `#`，其下 3.x / 4.x 上调为 `##` | 文档规范 |
| API-C20 | 十六附 / 十七 / 十八 | "十六附"非规范编号；末章无编号小节 | 重编为 十七（修订记录）、十八（目录）、十九（阶段成果 + 19.1） | 文档规范 |
| API-C21 | 新增 4.4 / 4.1 / 10.1–10.4 | 缺 `GET /admin/audit-logs`（SRS 22 章要求、DDD 21.5 冻结），且无对应内部接口 | 补 4.4 聚合契约、路由行、三处 `/internal/v1/audit-logs`、Analytics 批量内部接口 | SRS 22 章、DDD 21.5 |
| API-C22 | 6.3 | 修改接口不允许传 `version`，与 DB/DDD 乐观锁及 SRS 7.2.4 第 7 条矛盾 | 请求体补 `version`（或 `If-Match`），冲突返回 409 | SRS 7.2.4、DB 5.2.1 |
| API-C23 | 6.4 | 禁用 `reason` 无落库位置；状态机未列允许起始状态 | 写明写入 `sl_link_audit_log.after_data`，并补 3 行状态转换表 | DB 6.3.1、DDD 6.5.2 |
| API-C24 | 5.2 | `/users/me/permissions` 与 `/auth/me` 重复 | 移除该端点 | SRS 17 章 |
| API-C25 | 4.4 | `operationType` 只举例 3 个，不可枚举校验 | 冻结三域共 21 个取值（USER 9 / LINK 8 / AI 4）+ 命名规则，DB 4.8/6.3 反向引用 | DB 4.8、DB 6.3 |

**本文件与其他文档的对齐确认（二次校验结果）：**

| 对齐项 | 本文件取值 | 与哪些文档一致 |
| --- | --- | --- |
| 外部路径前缀 | `/api/v1` | SRS 16.1、SAD 4.1.4 |
| 响应结构 | `success/code/message/data/traceId/timestamp` | SRS 16.1 |
| 分页 | `page/size/total/pages/records` | SRS 16.1 |
| 错误码体系 | 字符串业务码 | SRS 23 |
| 用户状态 | `NORMAL/DISABLED/DELETED` | DB 4.2.2、DDD 5.2 |
| 短链接状态 | `ACTIVE/DISABLED/EXPIRED/BLOCKED/DELETED` | SRS 7.2.6、SAD 4.3.6、DDD 6.5、DB 5.2.3 |
| 自动短码 | 7 位 Base62 | SRS 7.2.1、SAD 4.3.4、DDD 6.3、DB 5.2.6、TD 6.1 |
| 缓存 Key | `sl:link:{shortCode}` | SRS 9.2、SAD 4.4.4/9.2、DB 10.2、TD 7.1 |
| 事件类型 | `LinkVisited` / `LinkChanged` | SRS 9.3、SAD 4.5.3/10.2、DDD 11.4/11.5、DB 7.3/16.1、TD 8.2 |
| 事件 payload 字段 | `ownerUserId` / `visitorHash` / `sourceType` | 同上 |
| MQ 拓扑 | `link.event.exchange` → `link.visit.queue` 等 | SRS 9.3、SAD 10.2、TD 8.1 |
| 风险路由 | Link Service | SRS 22、SAD 4.1.4、DDD 21.3、DB 6.1、TD 20.1 |
| 表名 | `sys_*` / `sl_*` / `ai_*` | SRS 10、DDD 15.2、DB 全章、TD 13 |
| AI 确认创建 | `POST /ai/links/confirm` → `POST /internal/v1/links` | SAD 7.5、DDD 9.5、TD 11.3 |
| AI 报告 | 同步生成 | SRS 21、TD 11.10 |

# **十八、项目接口文档与代码目录**
在 SAD 已确定的工程目录中，**必须**增加 OpenAPI 描述文件与契约测试文件，不新增微服务。

```plain
ai-shortlink-platform/
│
├── backend/
│   ├── gateway/
│   ├── user-service/
│   ├── link-service/
│   ├── redirect-service/
│   ├── analytics-service/
│   ├── ai-service/
│   └── common/
│
├── docs/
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
│   │   ├── openapi/
│   │   │   ├── user-service.yaml
│   │   │   ├── link-service.yaml
│   │   │   ├── redirect-service.yaml
│   │   │   ├── analytics-service.yaml
│   │   │   ├── ai-service.yaml
│   │   │   └── gateway.yaml      # 审计聚合读模型（API 4.4，由 Gateway 实现）
│   │   │
│   │   └── events/
│   │       ├── link-changed.schema.json
│   │       └── link-visited.schema.json
│   │
│   ├── technical-design/
│   ├── testing/
│   └── deployment/
│
└── deploy/
```

这里的 OpenAPI YAML 和 JSON Schema 是 API Design 的机器可读契约文件，后续应根据本说明书生成并校验，不能与 Controller 代码长期分离。

# **十九、阶段性成果与下一步实施计划**
API Design V1.0.0-FROZEN 已完成设计基线。

当前实施链路与状态：

| 阶段 | 交付物 | 状态 |
| --- | --- | --- |
| 1 | **SRS**：业务范围、功能与非功能需求 | V1.0.0-FROZEN |
| 2 | **SAD**：六个部署单元、服务通信、技术选型、数据所有权 | V1.0.0-FROZEN |
| 3 | **DDD**：五个业务上下文、聚合、实体、值对象、领域事件、事务边界 | V1.0.0-FROZEN |
| 4 | **DB Design**：四个逻辑数据库、23 张表、字段、索引、约束、持久化边界 | V1.0.0-FROZEN |
| 5 | **API Design**：外部 API、内部 API、消息契约、认证、授权、错误码、接口验收 | V1.0.0-FROZEN（本文件） |
| 6 | **TD**：短码生成、缓存一致性、Outbox、MQ 幂等、UV 计算、用户状态传播、Tool Calling、SSE | V1.0.0-FROZEN |
| 7 | **工程骨架与编码**：Maven 多模块、Flyway 脚本、OpenAPI 契约、Docker Compose | 待启动 |
| 8 | **测试与部署**：单元 / 集成 / 契约 / 性能 / 安全测试与部署验收 | 待启动 |

## **19.1 进入编码阶段的执行顺序**
六份设计文档已全部冻结，**不需要再补充设计**。建议按以下顺序直接落地：

| 顺序 | 动作 | 依据 |
| --- | --- | --- |
| 1 | 按 DB Design 生成 4 个服务的 Flyway V1 基线脚本，本地 MySQL 8.x 执行验证 | DB-AISLP-001 全章 |
| 2 | 由 API Design 生成 OpenAPI 3.1 描述文件，与 TD 的 DTO 校验规则对齐 | API 第 5–11 章 |
| 3 | 搭建 Maven 多模块骨架与公共模块（统一响应、异常、TraceId、Feign 契约） | SAD 15 章 |
| 4 | 按 User → Link → Redirect → Analytics → AI 依赖顺序实现 | TD 22 章 |
| 5 | 每个服务完成后立即补齐契约测试与集成测试 | API 15 章、TD 21 章 |

**注意：** 本文件第 16 章的"待冻结事项"已全部关闭，第 4.2 节的风险路由修订也已在 SAD 落地，因此**不再存在需要在编码前解决的设计前置问题**。


**实施结论：** SRS → SAD → DDD → DB Design → API Design → TD 六份文档已全部冻结并交叉校验通过，**设计阶段到此结束**。可直接按上表顺序进入工程实现，无需再补充设计文档。

这样能够确保代码不是孤立的 CRUD，而是严格落实 SRS → SAD → DDD → DB Design → API Design → TD 的完整业务链路。

_一致性说明：本文件已与 SRS、SAD、DDD、DB Design、TD 完成逐项核对。本文档状态为 **V1.0.0-FROZEN**，全部路径、DTO 字段、错误码、事件契约均视为最终规则。后续变更须走 SRS 第 32 章变更流程。_

_API Design V1.0.0-FROZEN · 冻结日期 2026-12-05 · 六文档交叉校验完成_

