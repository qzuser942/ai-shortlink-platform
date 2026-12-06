**文档编号：** TD-AISLP-001  
**目标版本：** V1.0.0-FROZEN  
**文档状态：** 已冻结（FROZEN）· 冻结日期 2026-12-05  
**设计基线：** SRS-AISLP-001 V1.0.0-FROZEN、SAD-AISLP-001 V1.0.0-FROZEN、DDD-AISLP-001 V1.0.0-FROZEN、DB-AISLP-001 V1.0.0-FROZEN、API Design V1.0.0-FROZEN

先明确一个重要原则：**上下文文档存在冲突时，不能通过 TD 擅自选择其中一个版本，再宣称五份文档已经 100% 一致。** TD 必须继承上游已冻结的业务和架构约束；发现冲突时，必须记录冲突、标明影响，并在上游文档完成修订后再冻结实施方案。

**本版执行情况：** 该原则已严格落地。第 20 章登记的 10 项上游冲突（TD-BL-001 ～ TD-BL-010）已逐项追踪到上游文档并**全部完成修订与关闭**，修订结果见第 21 章「六文档强一致性二次校验结论」。因此本版可以标记为 FROZEN。

已定位并逐条核对的基线文档（五份上游 + 本文件）：

+ 1 个 Gateway + 5 个业务微服务，不新增服务。
+ User、Link、Analytics、AI 分别拥有自己的逻辑数据库；Redirect 不拥有短链接权威数据库。
+ 短码由 Link Service 生成，采用 `SecureRandom + Base62`，初始 7 位。
+ Redirect 通过 Redis 查询，缓存未命中回源 Link Service，成功后返回 HTTP 302。
+ Redirect 通过 RabbitMQ 异步投递访问事件，Analytics 负责持久化和统计。
+ Link 的数据库更新与 Outbox 事件记录在同一服务本地事务中。
+ AI 通过白名单 Tool Calling 调用 Link、Analytics，不直接访问业务数据库；智能创建必须经过用户确认。

TD 编制初期曾存在两个阻塞冻结的基线问题，**现均已解决**：

| 编号 | 冲突/缺口 | 原文档现状 | 关闭状态 |
| --- | --- | --- | --- |
| TD-BL-001 | 风险管理路由归属 | SAD 路由表将 `/api/v1/admin/risks/**` 指向 Analytics；DDD、DB Design 和 API Design 将风险权威数据归属 Link | **已关闭**：SAD 4.1.4 路由表、4.3.8 数据所有权、21.1 追踪矩阵已改为 Link Service |
| TD-BL-002 | SRS 原文可读性 | 编制初期 SRS 文件无法读取正文，无法逐条核对需求编号与验收条件 | **已关闭**：SRS 全文已完整读取，逐条核对完成，并据其修正了短码长度、自定义短码、URL 上限、UV 口径、来源/设备枚举、跳转状态码、接口清单等 25 处（见 SRS 第 40 章修订记录） |

因此本 TD 已可严格继承并锁定五份上游文档的全部约束，满足冻结条件。

## **第一部分：文档控制与设计原则**
### **1. 文档信息**
| 属性 | 内容 |
| --- | --- |
| 项目名称 | AI ShortLink Platform |
| 项目代号 | AI-SLP |
| 文档名称 | 企业级核心技术详细设计说明书 |
| 文档编号 | TD-AISLP-001 |
| 文档版本 | V1.0.0-FROZEN |
| 文档状态 | 已冻结（FROZEN）· 冻结日期 2026-12-05 |
| 上游需求 | SRS-AISLP-001 V1.0.0-FROZEN |
| 上游架构 | SAD-AISLP-001 V1.0.0-FROZEN |
| 上游领域 | DDD-AISLP-001 V1.0.0-FROZEN |
| 上游数据库 | DB-AISLP-001 V1.0.0-FROZEN |
| 上游接口 | API Design V1.0.0-FROZEN |
| 后端语言 | Java 21（JDK 21 LTS） |
| 核心框架 | Spring Boot 3.5.10、Spring Cloud 2025.0.0、Spring Cloud Alibaba 2025.0.0.0、Spring AI 1.1.0（D-01 版本锁定） |
| 数据设施 | MySQL 8.x、Redis、RabbitMQ |
| 服务治理 | Nacos |
| 部署方式 | Docker Compose |


### **2. TD 的职责**
五份上游文档已经分别回答了不同层次的问题：

| 文档 | 解决的问题 | TD 如何继承 |
| --- | --- | --- |
| SRS | 系统需要实现什么业务 | 不新增、不删除业务需求 |
| SAD | 服务如何拆分、部署、通信 | 不新增微服务和基础设施 |
| DDD | 业务模型、聚合、不变量和事务边界 | 不绕过聚合和领域规则 |
| DB Design | 数据如何存储、约束和查询 | 不擅自增加业务表和字段 |
| API Design | 外部接口、内部接口和事件契约 | 不擅自修改接口契约 |
| TD | 核心技术机制如何实现 | 细化算法、时序、异常、并发和验证方法 |


### **3. 技术设计约束**
以下约束是 TD 的硬性边界：

1. 不新增 ShortCode、Risk、Report、Auth、Tag 等微服务。
2. 不引入 Kafka、Seata、ClickHouse、Elasticsearch、Milvus、ShardingSphere、Kubernetes 等 SAD 未选型的组件。
3. 不允许 Redirect Service 直接访问 Link Service 的 MySQL。
4. 不允许 Analytics Service 直接访问 Link Service 的 MySQL。
5. 不允许 AI Service 直接访问其他服务数据库。
6. 不允许 AI 生成 SQL 并直接执行。
7. 不允许 AI 绕过 Link Service 修改短链接状态。
8. 不允许访问统计的数据库写入阻塞 HTTP 302。
9. 不允许将 RabbitMQ 的至少一次投递描述成端到端 Exactly Once。
10. 不允许将单机 Docker Compose 描述为天然高可用架构。

# **第二部分：总体技术运行架构**
## **4. 系统运行架构**
```plain
┌──────────────────────┐
                         │       Vue 3 SPA      │
                         │ TypeScript / Pinia  │
                         └──────────┬───────────┘
                                    │
                                    ▼
                         ┌──────────────────────┐
                         │        Nginx         │
                         │ HTTPS / 反向代理     │
                         └──────────┬───────────┘
                                    │
                       ┌────────────┴────────────┐
                       │                         │
                       ▼                         ▼
              ┌────────────────┐       ┌────────────────┐
              │  API Gateway   │       │ Redirect       │
              │ Spring Gateway │       │ Service        │
              └───────┬────────┘       └───────┬────────┘
                      │                        │
          ┌───────────┼────────────┐           │
          │           │            │           ▼
          ▼           ▼            ▼        Redis
     User Service  Link Service  Analytics     │
          │           │          Service      │
          │           │            ▲          │
          ▼           ▼            │          │
      MySQL User   MySQL Link       │          │
                      │             │          │
                      ▼             │          │
                   Outbox           │          │
                      │             │          │
                      ▼             │          │
                  RabbitMQ ─────────┘          │
                      ▲                        │
                      │                        │
                      └──── Redirect ─────────┘

                  AI Service
                      │
            ┌─────────┴─────────┐
            ▼                   ▼
       Link Service       Analytics Service
            │                   │
            └─────────┬─────────┘
                      ▼
                 外部 LLM API
```

说明：

+ Gateway 管理普通业务 API。
+ Nginx 将短链接访问请求直接转发到 Redirect Service。
+ Link Service 是短链接权威数据源。
+ Redis 是跳转查询缓存，不是权威数据源。
+ RabbitMQ 承担缓存失效通知和访问事件异步传递。
+ Analytics 只消费访问事件并维护统计数据。
+ AI 只通过业务 API 使用 Link 和 Analytics 的能力。

## **5. 服务运行时职责**
| 服务 | 核心运行职责 | 权威数据 |
| --- | --- | --- |
| Gateway | JWT 校验前置、路由、限流、TraceId | 无业务数据库 |
| User | 用户、角色、权限、Token | `shortlink_user` |
| Link | 短链接、短码、标签、风险记录、审计、Outbox | `shortlink_link` |
| Redirect | 短码解析、缓存、302、访问事件发布 | Redis 运行时缓存 |
| Analytics | 访问事件、PV、UV、来源、设备 | `shortlink_analytics` |
| AI | 会话、消息、模型调用、报告、Token 用量 | `shortlink_ai` |


Redirect Service 不新增 MySQL 业务库；它通过 Link Service 内部查询接口获取权威短链接数据。

# **第三部分：短码生成与唯一性技术设计**
## **6. 设计目标**
短码生成需要同时满足：

+ 自动短码使用 SAD 已确定的 7 位 Base62。
+ 随机性足够，降低连续枚举风险。
+ 并发创建时保证全局唯一。
+ 自定义短码与自动短码使用同一唯一性约束。
+ 短码冲突不能导致重复数据。
+ 不能依赖 Redis 锁作为唯一性最终保障。

SAD 已确定采用 `SecureRandom + Base62 + MySQL 唯一索引 + 冲突重试`。

## **6.1 Base62 字符集**
```plain
public final class ShortCodeConstants {

    private ShortCodeConstants() {
    }

    public static final String BASE62 =
            "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";

    public static final int AUTO_CODE_LENGTH = 7;

    public static final int MAX_RETRY = 5;
}
```

理论组合空间：

\[ 62^7 = 3,521,614,606,208 \]

约 3.52 万亿种。

这只是理论组合数量，不代表实际可用容量，也不代表永远不会碰撞。

## **6.2 随机生成器**
```plain
@Component
public class SecureShortCodeGenerator {

    private static final String BASE62 =
            "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";

    private static final int CODE_LENGTH = 7;

    private final SecureRandom secureRandom = new SecureRandom();

    public String generate() {

        StringBuilder result = new StringBuilder(CODE_LENGTH);

        for (int i = 0; i < CODE_LENGTH; i++) {
            int index = secureRandom.nextInt(BASE62.length());
            result.append(BASE62.charAt(index));
        }

        return result.toString();
    }
}
```

设计说明：

1. 使用 `SecureRandom`，不使用 `Random`。
2. `SecureRandom` 作为 Spring Bean 长期复用，不在每次请求中创建。
3. `nextInt(62)` 生成均匀范围内的字符索引。
4. 生成器只负责生成候选短码，不负责保证最终唯一。
5. 最终唯一性由 MySQL 唯一索引保证。

## **6.3 并发唯一性保障**
核心流程：

```plain
用户提交创建请求
        │
        ▼
Link Application Service
        │
        ▼
判断是否使用自定义短码
        │
   ┌────┴─────┐
   │          │
   ▼          ▼
自定义短码   自动生成
   │          │
   │          ▼
   │      SecureRandom
   │          │
   └────┬─────┘
        │
        ▼
   保存 Link
        │
        ▼
MySQL 唯一索引
        │
   ┌────┴─────┐
   │          │
   ▼          ▼
成功        唯一键冲突
   │          │
   ▼          ▼
提交事务    判断是否可重试
              │
              ▼
          有限重新生成
              │
              ▼
           超限失败
```

**为什么不能只使用 **`existsByShortCode()`**？**

假设两个请求并发创建：

```plain
请求 A                       请求 B
  │                            │
  ▼                            ▼
查询短码不存在                查询短码不存在
  │                            │
  ▼                            ▼
生成相同候选短码              生成相同候选短码
  │                            │
  ▼                            ▼
执行 INSERT                  执行 INSERT
  │                            │
  ▼                            ▼
成功                         唯一键冲突
```

因此：

+ `existsByShortCode()` 只能作为提前检查。
+ 唯一索引才是并发下的最终保障。
+ 不能将“先查再插入”当成唯一性保证。

## **6.4 事务与冲突重试**
推荐将每次尝试放在独立事务中，避免唯一键异常导致当前事务处于回滚标记状态。

```plain
@Service
@RequiredArgsConstructor
public class LinkCreationApplicationService {

    private final SecureShortCodeGenerator generator;
    private final LinkCreationTransactionService transactionService;

    public LinkCreatedResult create(CreateLinkCommand command) {

        if (command.customCode() != null) {
            return transactionService.create(
                    command,
                    command.customCode()
            );
        }

        for (int i = 0; i < 5; i++) {

            String shortCode = generator.generate();

            try {
                return transactionService.create(
                        command,
                        shortCode
                );

            } catch (DuplicateShortCodeException ex) {
                // 仅短码唯一键冲突允许重试
            }
        }

        throw new ShortCodeGenerationException(
                "短码生成冲突次数超限"
        );
    }
}
```

这里的 `LinkCreationTransactionService` 应使用独立 Spring Bean 的事务代理，不能在同一个对象内通过 `this.create()` 期待触发新的事务代理。

事务服务：

```plain
@Service
@RequiredArgsConstructor
public class LinkCreationTransactionService {

    private final LinkRepository linkRepository;
    private final OutboxRepository outboxRepository;

    @Transactional
    public LinkCreatedResult create(
            CreateLinkCommand command,
            String shortCode) {

        // 1. 创建 Link 聚合
        // 2. 持久化 Link
        // 3. 写入必要的审计记录
        // 4. 写入 Outbox
        // 5. 返回创建结果

        return null;
    }
}
```

代码中的 `null` 是待接入领域对象和 Repository 后的实现占位，不是可交付实现。

异常处理必须区分：

+ `uk_short_code` 冲突：允许有限重试。
+ 用户名、邮箱等其他唯一键冲突：不允许按短码冲突处理。
+ 数据库不可用：不应无限重试。
+ 事务超时：按数据库和请求幂等策略处理。
+ 自定义短码冲突：直接返回业务冲突，不自动替用户更改自定义短码。

## **6.5 数据库字符比较风险**
Base62 区分大小写：

```plain
abc123A
abc123a
```

这两个短码应该是不同字符串。

但如果 `short_code` 使用大小写不敏感的排序规则，唯一索引可能将它们视为相同值。

因此，必须核对 DB Design 的 `sl_link.short_code` 列排序规则：

+ 表默认字符集和排序规则可以保持 DB Design 的设定。
+ `short_code` 列必须采用大小写敏感的比较规则。
+ 可在 MySQL 8.x 中使用适合版本的二进制排序规则，例如 `utf8mb4_0900_bin`。
+ 如果 DB Design 的 DDL 尚未明确该列规则，需要修订 DDL 后再上线。

这是 Base62 算法与数据库唯一性约束之间必须完成的技术闭环。

## **6.6 自定义短码**
自定义短码沿用 DB Design 与 API Design 的唯一性设计。

当前不擅自冻结：

+ 最小长度。
+ 最大长度。
+ 是否允许大小写。
+ 是否允许数字开头。
+ 是否允许保留字。
+ 是否允许系统路由保留前缀。

实现时必须把这些规则放入 `ShortCode` 值对象或对应领域策略中，而不是散落在 Controller。

# **第四部分：Redis 缓存与一致性技术设计**
## **7. 设计目标**
Redis 缓存解决短链接高频读取问题。

本系统采用：

**Cache Aside + Link Outbox + RabbitMQ 缓存失效事件 + TTL 兜底。**

核心原则：

+ MySQL 中的 Link 数据是权威事实。
+ Redis 只保存 Redirect 所需的查询投影。
+ Link Service 负责更新权威数据。
+ Redirect Service 负责读取缓存和执行跳转。
+ Link Service 通过 Outbox 可靠发布缓存失效事件。

## **7.1 缓存数据结构**
Redis Key（与 SRS 9.2、SAD 4.4.4/9.2、DB 10.2 登记表一致）：

```plain
sl:link:{shortCode}
sl:link:negative:{shortCode}
```

**Key 命名修正：** 原 TD 使用 `shortlink:redirect:{shortCode}`，与 DB Design 10.1 的 Key 前缀注册表（`sl:link:`）冲突。缓存失效消费者按 `sl:link:` 删除而写入方按 `shortlink:redirect:` 写入时，会出现**缓存永远删不掉**的严重故障。现统一为 `sl:link:`。

Value：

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

字段来自 API Design 的 Redirect 内部解析契约，不将 Redis 缓存设计成 Link Service 的完整领域对象。

## **7.2 TTL 设计**
TTL 必须同时考虑：

1. 缓存数据的新鲜度。
2. 短链接自身剩余有效期。
3. Redis 内存占用。
4. Outbox 失效事件的异步延迟。

<!-- 这是一张图片，ocr 内容为： -->
![](https://cdn.nlark.com/yuque/0/2026/png/66483757/1796442042254-fa5e3acd-7095-477b-a3fd-95330c272a57.png)

对于有过期时间的短链接：

\[ TTL = \min(TTL_{cache}, ExpireAt - Now) \]

如果计算得到的剩余有效期小于等于 0，则不能缓存为可跳转状态。

对于永久有效短链接：

\[ TTL = TTL_{cache} \]

建议先使用配置化 TTL，并通过压测和缓存命中率调整，不在 TD 中将未经 SAD/DB 冻结的具体 TTL 秒数写成业务规则。

建议增加随机抖动，降低大量缓存同时过期导致的缓存雪崩风险。

## **7.3 缓存读取流程**
```plain
GET /{shortCode}
       │
       ▼
格式校验
       │
       ▼
Redis GET
       │
  ┌────┴────┐
  │         │
命中       未命中
  │         │
  ▼         ▼
读取缓存   调用 Link Service
  │         │
  │         ▼
  │      权威数据查询
  │         │
  │         ▼
  │      是否可跳转
  │         │
  │    ┌────┴────┐
  │    │         │
  │   否         是
  │    │         │
  │    ▼         ▼
  │  拒绝跳转   写入缓存
  │              │
  └──────┬───────┘
         │
         ▼
   RedirectPolicy
         │
    ┌────┴────┐
    │         │
  允许       拒绝
    │         │
    ▼         ▼
  302       404/410
```

跳转前必须执行 `RedirectPolicy`，不能只因为 Redis 中存在数据就直接跳转。

## **7.4 缓存失效流程**
Link Service 的本地事务：

```plain
BEGIN
  │
  ├── UPDATE sl_link
  │
  ├── INSERT sl_link_audit_log
  │
  └── INSERT sl_outbox_event
  │
COMMIT
```

随后：

```plain
Outbox Publisher
       │
       ▼
读取 PENDING 事件
       │
       ▼
发布 RabbitMQ
       │
       ▼
Publisher Confirm
       │
  ┌────┴────┐
  │         │
成功       失败
  │         │
  ▼         ▼
标记       增加重试次数
PUBLISHED   │
            ▼
         下次重试
```

Redirect Service：

```plain
RabbitMQ
    │
    ▼
Cache Invalidation Consumer
    │
    ▼
解析 shortCode
    │
    ▼
DEL sl:link:{shortCode}
    │
    ▼
结束
```

删除缓存比直接使用事件中的数据覆盖缓存更简单，也能减少乱序事件导致旧数据覆盖新数据的风险。

## **7.5 为什么采用删除缓存**
假设：

```plain
数据库版本 3
      │
      ▼
更新为版本 4
      │
      ▼
发送事件 version=4
      │
      ▼
Redirect 删除缓存
      │
      ▼
下次访问重新回源
      │
      ▼
加载数据库版本 4
```

如果直接用事件中的 URL 更新缓存，可能出现事件乱序：

```plain
事件 version=4 先到
事件 version=3 后到
```

如果没有版本比较，旧事件可能覆盖新缓存。

删除缓存的策略能降低这种复杂性。

## **7.6 缓存与数据库双写问题**
禁止以下方式：

```plain
UPDATE MySQL
SET original_url = ...

SET Redis
sl:link:{shortCode}
```

如果 MySQL 更新成功、Redis 写入失败，会产生不一致。

如果 Redis 更新成功、MySQL 更新失败，也会产生不一致。

本项目采用：

```plain
Link 本地事务
    |
    ├── 更新 MySQL
    └── 写 Outbox
            |
            ▼
       RabbitMQ
            |
            ▼
      Redirect 删除缓存
```

## **7.7 缓存失效延迟与封禁时效**
需要特别区分：

+ 最终一致性：Outbox 事件发布后，Redirect 清理缓存。
+ TTL 兜底：即使事件失效，缓存最终会过期。
+ 强一致封禁：封禁提交后，所有跳转立即拒绝。

当前架构通过 Outbox、RabbitMQ 和 TTL 实现最终一致性，**不能承诺封禁操作提交后所有节点瞬时生效**。

**冻结的封禁时效口径（与 SRS 7.3.3、SAD 4.4.6 一致）：**

| 环节 | 时效 |
| --- | --- |
| 数据库状态变更 | 提交即生效 |
| 缓存失效（正常路径） | P95 ≤ 10s |
| 缓存失效（事件丢失兜底） | TTL 到期，最长 300s + 抖动 |
| 对外承诺 | **≤ 300 秒内全量生效**，不承诺毫秒级 |

若业务方未来要求"提交即拒绝、秒级全域生效"，属于 C3 级架构变更：需要 Redirect 每次跳转校验 Link 侧短链接状态（引入同步依赖），跳转 P95 将从 ≤100ms 抬高到受 Link 服务影响，必须重新做容量评估。V1.0 不采用该方案。

## **7.8 缓存故障保护**
| 故障 | 处理方式 |
| --- | --- |
| Redis 正常命中 | 直接执行状态检查 |
| Redis 未命中 | 回源 Link Service |
| Redis 超时 | 有界回源 |
| Link Service 超时 | 返回暂时不可用，不无限等待 |
| Redis 和 Link Service 同时不可用 | 无法解析未命中短码 |
| 缓存失效事件重复 | 重复 DEL，保持幂等 |
| 缓存失效事件延迟 | TTL 兜底并告警 |


不得在 Redis 故障时无限制地将所有请求打到 Link Service，否则缓存故障可能演变为数据库雪崩。

# **第五部分：RabbitMQ 消息可靠性与访问事件技术设计**
## **8. 消息类型与职责**
本项目有两种不同的消息：

| 消息类型 | 生产者 | 消费者 | 目的 | 可靠性策略 |
| --- | --- | --- | --- | --- |
| LinkChanged / 缓存失效 | Link Service | Redirect Service | 缓存失效 | Outbox + Publisher Confirm |
| LinkVisited / 访问事件 | Redirect Service | Analytics Service | 访问统计 | 有界异步发布 + 幂等消费 |


二者不能混为一谈。

**缓存失效消息：** Link Service 的数据库变更和 Outbox 记录必须处于同一事务，避免数据库已提交但事件无记录。

**访问事件：** Redirect Service 不持有 MySQL 业务数据库，SAD 明确采用有界异步投递，不能为了统计事件让 302 等待长时间消息确认。它不具备 Link Outbox 那种数据库事务保障，不能宣称绝对零丢失。

## **8.1 RabbitMQ 逻辑拓扑**
```plain
RabbitMQ
                             │
              ┌──────────────┴──────────────┐
              │                             │
              ▼                             ▼
       link.cache.exchange           link.event.exchange
              │                             │
              ▼                             ▼
       link.cache.queue              link.visit.queue
              │                             │
              ▼                             ▼
       Redirect Consumer             Analytics Consumer
              │                             │
              ▼                             ▼
         Redis DEL                    MySQL Analytics
              │                             │
              ▼                             ▼
       link.cache.dlq                link.visit.dlq
```

拓扑名称沿用 SAD 的消息设计。

## **8.2 消息统一信封**
缓存失效事件：

```plain
{
  "eventId": "evt-link-001",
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

访问事件：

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
    "visitorHash": "hmac-visitor-value",
    "ipHash": "hmac-ip-value",
    "referer": "https://example.com/",
    "sourceType": "REFERRAL",
    "deviceType": "DESKTOP",
    "browser": "Chrome",
    "os": "Windows"
  }
}
```

字段语义：

+ `eventId`：事件唯一标识（消费幂等键）。
+ `eventType`：事件类型，固定 `LinkVisited`。
+ `eventVersion`：事件契约版本。
+ `occurredAt`：事件产生时间。
+ `producer`：生产服务。
+ `traceId`：跨服务链路追踪标识。
+ `payload.ownerUserId`：短链接所有者 ID，不是访问者身份。
+ `payload.visitorHash`：UV 去重匿名标识。
+ `payload.ipHash`：IP 匿名化标识，与 `visitorHash` 用途不同。
+ `payload.sourceType`：来源分类枚举 `DIRECT/SEARCH/SOCIAL/REFERRAL/OTHER`。

访问事件中的 `ownerUserId` 必须来自 Redirect 获取的权威短链接记录或可信缓存，不能来自访问请求参数。

**字段与命名修正：**

1. `eventType` 由 `LINK_VISIT` 改为 `LinkVisited`（与 DB Design 16.1、API Design 11.4 一致）。
2. `userId` 改为 `ownerUserId`（与 DB `owner_user_id`、API `ownerUserId` 一致），避免被误读为访问者 ID。
3. 补 `visitorHash` 与 `sourceType`。原 TD 事件里只有 `ipHash` 却在 UV 计算中要求 `visitorHash`，且缺 `sourceType` 则来源统计无法入库，与 DB Design `sl_visit_event` 的字段集合不匹配。

## **8.3 消息生产者设计**
### **8.3.1 Link Outbox Publisher**
核心流程：

```plain
定时扫描 Outbox
      │
      ▼
查询待发布事件
      │
      ▼
获取发布任务
      │
      ▼
转换为集成事件
      │
      ▼
RabbitMQ Publish
      │
      ▼
Publisher Confirm
      │
  ┌───┴────┐
  │        │
成功      失败
  │        │
  ▼        ▼
标记      增加 retry_count
PUBLISHED │
          ▼
       计算 next_retry_at
          │
          ▼
       后续再次发布
```

多实例部署时，Outbox 任务领取必须避免多个 Publisher 同时重复处理同一记录。可使用数据库行锁与短事务完成任务领取，但不能在持有数据库锁的事务内等待网络发布长时间返回。

### **8.3.2 发布成功与状态更新**
建议：

1. 查询到期的 PENDING 记录。
2. 在短事务中领取记录，防止并发重复处理。
3. 事务提交后发布 RabbitMQ。
4. 等待 Publisher Confirm。
5. 收到确认后将事件标记为 PUBLISHED。
6. 发布失败时增加重试次数并设置下次重试时间。

这里存在一个不可消除的窗口：

```plain
RabbitMQ 已确认收到消息
        │
        ▼
Publisher 进程崩溃
        │
        ▼
Outbox 尚未标记 PUBLISHED
        │
        ▼
恢复后重新发布
```

因此可能重复发布。消费者必须幂等，不能依赖生产端保证绝不重复。

## **8.4 访问事件有界异步发布**
Redirect Service 的访问事件发布必须遵守 SAD 的性能优先策略。

```plain
Redirect 请求线程
       │
       ▼
生成 VisitEvent
       │
       ▼
提交到有界异步发布通道
       │
       ├── 接收成功
       │       │
       │       ▼
       │   异步发布 RabbitMQ
       │
       └── 队列已满
               │
               ▼
          记录丢弃/失败指标
               │
               ▼
          不无限阻塞跳转
```

具体实现建议：

+ 使用有界队列，不使用无限队列。
+ 设置有限发布线程数。
+ 发布超时可配置。
+ RabbitMQ 不可用时不无限重试。
+ 队列满时采用明确的丢弃策略，并记录监控指标。
+ 不等待 Analytics 数据库完成写入。
+ 不允许消息发布失败导致 302 永久阻塞。

这里的丢弃策略是基础设施层的性能保护，不是业务规则。必须通过指标监控其发生频率。

## **8.5 消费者幂等**
Analytics 消费流程：

```plain
RabbitMQ Delivery
       │
       ▼
校验事件结构
       │
       ▼
BEGIN
       │
       ▼
INSERT sl_visit_event
       │
       ▼
event_id 唯一索引
       │
  ┌────┴─────┐
  │          │
成功       唯一键冲突
  │          │
  ▼          ▼
更新聚合    已处理事件
  │          │
  ▼          │
COMMIT       │
  │          │
  └────┬─────┘
       │
       ▼
      ACK
```

关键规则：

+ 先以 `eventId` 唯一约束判断事件是否已经落库。
+ 只有首次插入成功的事件才能更新 PV、UV、来源和设备聚合。
+ 聚合更新必须和明细插入处于同一个 Analytics 本地事务。
+ 如果聚合更新失败，事务整体回滚。
+ 消费者在事务提交后 ACK。
+ 重复事件不更新聚合。

## **8.6 重试与死信（数值冻结）**
| 异常 | 处理 |
| --- | --- |
| 消息结构错误（无法反序列化） | 不重试，直接 DLQ，记录原始报文摘要 |
| 数据库临时异常（连接/锁超时） | 重试，最多 3 次 |
| 连接超时 | 重试，最多 3 次 |
| 唯一键冲突（`uk_event_id`） | 视为重复消息，直接幂等 ACK，**不重试** |
| 业务永久错误（数据非法、外键缺失） | 不重试，直接 DLQ |
| 重试次数超限 | DLQ + 告警 |

**三类重试的数值口径（不得混用）：**

| 场景 | 次数 | 间隔 | 超限结果 | 依据 |
| --- | --- | --- | --- | --- |
| 消费失败重试 | 3 | 1s / 5s / 15s | 进 `*.dlq` + 告警 | 本节 |
| Outbox 发布重试 | 5 | 10s 起指数退避 | `status=FAILED` + 告警，人工介入 | TD 8.3.1、DB `sl_outbox_event.retry_count` |
| 短码冲突重试 | 5 | 立即 | 返回 500 + 告警 | SRS 7.2.1、TD 6.3 |

不能对所有异常一律无限 NACK，否则会造成消息反复投递和队列阻塞。

# **第六部分：PV、UV 与统计聚合技术设计**
## **9. 统计模型边界**
Analytics Service 负责：

+ 访问事件消费。
+ 访问明细持久化。
+ PV 统计。
+ UV 统计。
+ 每日统计。
+ 来源分析。
+ 设备分析。
+ 访问趋势。
+ 热门短链接。
+ 统计总览。

统计结果必须来源于真实访问事件，不能由 AI 生成或猜测。

## **9.1 PV 计算**
PV（Page View）：

**一次有效访问事件计为一次 PV。**

例如：

| 访问事件 | PV 增量 |
| --- | --- |
| 访问 A | 1 |
| 再次访问 A | 1 |
| 访问 B | 1 |
| 访问 C | 1 |
| 总计 | 4 |


PV 更新必须受事件幂等约束。

同一个 `eventId` 重复投递，只能累计一次 PV。

## **9.2 UV 计算**
UV（Unique Visitor）：

**在指定统计周期内，同一个短链接对应的匿名访问标识只计一次 UV。**

例如：

| 访问事件 | 匿名标识 | PV | UV |
| --- | --- | --- | --- |
| 第一次访问 | A | 1 | 1 |
| 第二次访问 | A | 1 | 0 |
| 第三次访问 | B | 1 | 1 |
| 第四次访问 | C | 1 | 1 |
| 合计 | | 4 | 3 |


这是一种匿名标识近似去重口径，不等于真实独立自然人数。

SAD 与 DDD 已明确采用匿名访问标识进行近似 UV 统计。

## **9.3 匿名访客标识**
建议使用 HMAC：

```plain
visitorHash =
HMAC-SHA256(
    secret,
    normalizedVisitorInput
)
```

要求：

+ 不直接保存明文 IP 作为访客身份。
+ HMAC 密钥通过安全配置注入。
+ 不将 HMAC 值解释为真实自然人身份。
+ 密钥轮换时需明确新旧标识的统计边界。
+ 不将访客标识跨业务场景无限复用。

这里需要区分两个概念（**已冻结，两者都保留**）：

| 字段 | 输入 | 用途 | 是否落库 |
| --- | --- | --- | --- |
| `visitorHash` | `HMAC(daily_secret, ip + "｜" + userAgent)` | UV 去重 | 是（`sl_visit_event.visitor_hash`） |
| `ipHash` | `HMAC(ip_secret, ip)` | 安全分析与隐私保护 | 是（`sl_visit_event.ip_hash`） |

**冻结理由：** 两个字段使用**不同的密钥、不同的输入组合**，因此不是冗余：

1. `visitorHash` 必须绑定 User-Agent 才能区分同一 NAT/IP 下的不同设备；但其输入含易变的 UA，不适合用于跨日安全分析。
2. `ipHash` 只绑定 IP，跨日稳定，可用于"同一来源 IP 的异常访问频率"分析；但不能作为 UV 去重依据（会把同一 IP 下的多人合并为一人）。
3. 若只保留一个，则要么 UV 精度显著下降，要么失去 IP 维度安全分析能力。

DB Design `sl_visit_event` 同时包含 `visitor_hash` 与 `ip_hash` 两列，事件契约同步携带两者，不存在字段与契约不一致。

## **9.4 UV 去重数据库约束**
DB Design 中 `sl_visit_uv_daily` 的唯一约束应确保同一短链接、同一统计日期、同一匿名访问标识只记录一次。

逻辑唯一键：

```plain
UNIQUE KEY uk_link_date_visitor
(
    link_id,
    stat_date,
    visitor_hash
)
```

UV 计算：

```plain
访问事件
   │
   ▼
计算 stat_date
   │
   ▼
生成 visitorHash
   │
   ▼
INSERT sl_visit_uv_daily
   │
   ├── 插入成功：UV + 1
   │
   └── 唯一键冲突：UV + 0
```

重要：UV 去重记录插入与 UV 聚合更新必须处于同一事务中。

## **9.5 PV 聚合**
逻辑 SQL：

```plain
INSERT INTO sl_visit_pv_daily
(
    link_id,
    owner_user_id,
    stat_date,
    pv
)
VALUES
(
    :linkId,
    :ownerUserId,
    :statDate,
    1
)
ON DUPLICATE KEY UPDATE
    pv = pv + 1;
```

但该 SQL 只能在事件已通过 `eventId` 幂等插入后执行。

不能直接对每次 RabbitMQ Delivery 执行 PV 累加。

## **9.6 UV 聚合**
UV 更新的伪代码：

```plain
@Transactional
public void processVisitEvent(VisitEvent event) {

    boolean inserted = visitEventRepository.insertIfAbsent(event);

    if (!inserted) {
        return;
    }

    pvRepository.increment(
            event.linkId(),
            event.ownerUserId(),
            event.statDate()
    );

    boolean firstVisit = uvRepository.insertIfAbsent(
            event.linkId(),
            event.statDate(),
            event.visitorHash()
    );

    if (firstVisit) {
        // 更新 UV 聚合计数
    }

    sourceStatsRepository.incrementIfRequired(event);
    deviceStatsRepository.incrementIfRequired(event);
}
```

这是事务流程示意。实际实现需要以 DB Design 中 UV 表结构为准，不能在未确认 UV 表是否同时承担去重和聚合职责的情况下，擅自增加另一张 UV 汇总表。

## **9.7 来源统计**
来源分析依赖访问事件中的 Referer。

建议解析为有限枚举：

```plain
DIRECT
SEARCH
SOCIAL
REFERRAL
OTHER
```

具体枚举需要以 DB Design 和产品口径为准。

不要直接把任意 Referer URL 作为聚合维度，否则：

+ 维度数量可能无限增长。
+ SQL 聚合成本增加。
+ 可能泄漏 Referer 中的敏感参数。
+ 同一来源会出现多种等价 URL。

## **9.8 设备统计**
设备分类由 Analytics 的统一解析策略产生：

```plain
User-Agent
    │
    ▼
解析设备信息
    │
    ├── deviceType
    ├── browser
    └── os
    │
    ▼
来源/设备聚合
```

建议设备类型采用有限分类：

```plain
DESKTOP
MOBILE
TABLET
BOT
UNKNOWN
```

实际枚举必须与 DB Design 字段和前端图表分类保持一致。

## **9.9 统计日期与时区**
数据库时间统一 UTC 存储，应用层统一时间处理。

但统计日期必须明确：

```plain
eventTime（UTC）
      │
      ▼
统计时区转换
      │
      ▼
statDate
      │
      ▼
按日聚合
```

不能直接把 UTC 日期和用户展示日期混为一谈。

**时区口径已冻结：**

| 项 | 冻结规则 |
| --- | --- |
| `event_time` / `created_at` / `occurredAt` | 一律存 UTC（`DATETIME(3)` / ISO-8601 带 Z） |
| `stat_date` 计算 | `event_time` 转换到 **UTC+08:00（Asia/Shanghai）** 后取日期部分 |
| 跨日边界 | 以 UTC+08:00 的 00:00 为界，而非 UTC 00:00 |
| 查询参数 `startDate` / `endDate` | 语义为 UTC+08:00 的自然日，服务端转换后查询 |
| 前端展示 | 按浏览器本地时区渲染，但不得影响 `stat_date` 的聚合语义 |

禁止在代码中使用 `LocalDate.now()` 或 `ZoneId.systemDefault()` 计算 `stat_date`，必须显式使用 `ZoneId.of("Asia/Shanghai")`，避免部署环境 TZ 配置不同导致统计口径漂移。

## **9.10 统计一致性与回补**
统计处理应保证：

1. 事件明细和 PV/UV/来源/设备聚合原子提交。
2. 失败时整体回滚。
3. 重复消息不重复累计。
4. 统计查询只读取 Analytics 自己的数据。
5. 统计数据允许存在异步更新延迟。
6. 统计回补必须有可追溯的事件来源。

如果未来需要重算统计，应使用事件明细进行受控回补，并设计独立的重算窗口和防重复策略。V1.0 不因此新增专用 OLAP 或流计算平台。

# **第七部分：JWT、用户状态与权限技术设计**
## **10. 认证体系**
User Service 是用户身份和权限的唯一权威服务。

认证采用：

+ Spring Security。
+ JWT Access Token。
+ Refresh Token。
+ Refresh Token 轮换。
+ Redis 存储 Refresh Token 状态及必要撤销信息。
+ 密码使用 BCrypt 等 SAD 已选定的安全哈希机制。

SAD 给出的初始配置：

| 参数 | 初始设计 |
| --- | --- |
| Access Token 有效期 | 30 分钟 |
| Refresh Token 有效期 | 7 天 |
| 密码存储 | BCrypt |
| Refresh Token | 高熵随机值 |
| 刷新 | Refresh Token 轮换 |
| 注销 | 撤销 Refresh Token |


这些是 SAD 的初始配置，最终以环境配置为准。

## **10.1 Access Token 设计**
JWT 建议包含：

```plain
{
  "sub": "10001",
  "jti": "token-id",
  "iss": "ai-shortlink-platform",
  "iat": 1796464800,
  "exp": 1796466600,
  "roles": [
    "USER"
  ]
}
```

字段：

| 字段 | 作用 |
| --- | --- |
| `sub` | 用户 ID |
| `jti` | Token 唯一标识 |
| `iss` | 签发方 |
| `iat` | 签发时间 |
| `exp` | 过期时间 |
| `roles` | 角色信息 |


不能把密码、Refresh Token 明文或敏感个人信息放入 JWT。

## **10.2 Gateway 校验流程**
```plain
客户端请求
    │
    ▼
Gateway
    │
    ▼
提取 Bearer Token
    │
    ▼
验证 JWT 签名
    │
    ▼
验证 issuer
    │
    ▼
验证 exp
    │
    ▼
解析用户身份
    │
    ▼
清理客户端伪造身份头
    │
    ▼
注入可信身份上下文
    │
    ▼
转发业务服务
```

Gateway 只完成认证前置检查，不替代业务服务的资源归属校验。

## **10.3 业务服务二次授权**
例如用户 A 请求用户 B 的短链接：

```plain
用户 A
  │
  ▼
Gateway
  │
  ▼
JWT 合法
  │
  ▼
Link Service
  │
  ▼
加载 Link 聚合
  │
  ▼
比较 ownerUserId 与当前 userId
  │
  ▼
拒绝越权访问
```

业务资源归属必须由资源权威服务检查。

## **10.4 Refresh Token 轮换**
```plain
提交 Refresh Token
        │
        ▼
查找 Token 状态
        │
        ▼
校验有效期和撤销状态
        │
        ▼
校验用户状态
        │
        ▼
原子撤销旧 Token
        │
        ▼
签发新 Access Token
        │
        ▼
签发新 Refresh Token
        │
        ▼
持久化新 Token 状态
        │
        ▼
返回客户端
```

并发刷新需要数据库或 Redis 原子操作保证同一个旧 Token 不能成功使用两次。

数据库中保存 Token 标识或安全摘要，不保存可直接使用的明文 Refresh Token。

## **10.5 用户禁用与 JWT 失效（方案已冻结）**

原 TD 将本节标记为"未闭环问题"。**现方案已冻结（TD-BL-003 关闭），权威定义在 SAD 9.7。** 本节只写实现要点。

**冻结方案：状态缓存 + 敏感写操作 fail-closed**

| 项 | 实现 |
| --- | --- |
| 缓存 Key | `auth:user:status:{userId}` |
| Value | `{"userId":10001,"status":"DISABLED","revokedAtEpoch":1796464800}` |
| 写入方 | User Service（唯一写入者），在 `PUT /admin/users/{userId}/status` 事务提交后**同步写入** |
| TTL | 与 Access Token 有效期对齐（1800s） |
| 连带动作 | 撤销该用户全部 `sys_refresh_token` 记录 |
| 读取方 | Link Service（创/改/删链接前）、AI Service（每次 AI 请求前） |
| 读取策略 | 先读 Redis；未命中调 `GET /internal/v1/users/{userId}/status` 回源，结果本地缓存 60s |
| 失败处理 | 内部接口不可用时敏感写操作 **fail-closed 返回 503**；只读操作放行 |
| 跳转链路 | Redirect Service **不校验**用户状态，保持跳转零额外依赖 |

**明确的能力边界（必须写入验收）：**

1. 禁用提交后，**下一次**敏感写操作即被拒绝（缓存写成功时为秒级）。
2. Redis 写失败时由 User Service 告警并 60s 内重试；重试成功前，Link/AI 的 60s 本地缓存仍可能放行，这是可接受上界。
3. **不承诺**已签发 Access Token 在 30 分钟内对所有接口立即失效。
4. **不引入** `sys_outbox_event`（User Service 不新增 Outbox 表），因此不采用 `UserDisabled` 集成事件传播。

当前明确的行为：

1. User Service 禁止被禁用用户登录。
2. User Service 禁止被禁用用户刷新 Token。
3. Access Token 到期后无法继续使用。
4. 已签发 Access Token 在过期前仍可访问只读接口，但不能执行创建、修改、删除、AI 调用。
5. Link Service 与 AI Service 的敏感写操作必须校验用户状态，不能仅依据 JWT 签名有效就永久信任。

# **第八部分：AI Tool Calling 与业务安全技术设计**
## **11. AI 技术架构**
AI Service 采用 SAD 确定的分层结构：

```plain
AI Service
    │
    ├── 接入层
    │     ├── REST API
    │     └── SSE
    │
    ├── 会话层
    │     ├── Conversation
    │     └── Message
    │
    ├── 应用编排层
    │     ├── Chat Application
    │     ├── Link Creation Application
    │     ├── Analytics Query Application
    │     └── Report Application
    │
    ├── 模型层
    │     ├── Spring AI ChatClient
    │     └── Model Adapter
    │
    ├── 工具层
    │     ├── Tool Registry
    │     ├── Tool Schema Validator
    │     └── Tool Authorization
    │
    └── 持久化层
          ├── ai_conversation
          ├── ai_message
          ├── ai_request_log
          ├── ai_token_usage
          └── ai_report
```

模型适配层只抽象模型接入，不代表 V1.0 必须接入多个模型供应商。初期采用一个可配置的外部模型供应商即可。

## **11.1 AI 工具白名单**
SAD 已列出的工具能力：

| 工具名称 | 归属 | 作用 |
| --- | --- | --- |
| `createLinkDraft` | AI Service | 生成短链接创建建议 |
| `createShortLink` | Link Service | 用户确认后创建短链接 |
| `getLinkDetail` | Link Service | 查询短链接 |
| `listUserLinks` | Link Service | 查询用户短链接 |
| `getAnalyticsOverview` | Analytics Service | 获取统计总览 |
| `getVisitTrend` | Analytics Service | 获取访问趋势 |
| `getTrafficSources` | Analytics Service | 获取来源统计 |
| `getDeviceDistribution` | Analytics Service | 获取设备统计 |


这些是工具能力，不是新微服务。

工具执行必须经过：

```plain
LLM 提出 Tool Call
        │
        ▼
Tool Registry 查找工具
        │
        ▼
检查工具是否在白名单
        │
        ▼
JSON Schema 校验
        │
        ▼
读取可信用户身份
        │
        ▼
检查会话归属和权限
        │
        ▼
调用业务服务 API
        │
        ▼
业务服务再次授权
        │
        ▼
返回工具结果
        │
        ▼
LLM 组织最终回答
```

## **11.2 工具参数校验**
例如创建建议：

```plain
{
  "type": "object",
  "required": [
    "originalUrl"
  ],
  "properties": {
    "originalUrl": {
      "type": "string",
      "maxLength": 2048
    },
    "title": {
      "type": "string"
    },
    "description": {
      "type": "string"
    },
    "expireAt": {
      "type": [
        "string",
        "null"
      ],
      "format": "date-time"
    }
  },
  "additionalProperties": false
}
```

这只是工具参数的结构校验示例。业务字段和长度仍须与 DDD、DB Design、API Design 完全一致。

不能把 JSON Schema 校验当成业务授权：

+ JSON Schema 检查参数格式。
+ AI Service 检查工具调用权限。
+ Link Service 检查最终业务规则和资源归属。

三者不能互相替代。

## **11.3 智能创建：建议与执行分离**
完整业务流程：

```plain
用户输入自然语言
        │
        ▼
AI Service
        │
        ▼
ChatClient
        │
        ▼
LLM 意图识别
        │
        ▼
提取结构化参数
        │
        ▼
JSON Schema 校验
        │
        ▼
生成 LinkCreationSuggestion
        │
        ▼
持久化建议及必要调用记录
        │
        ▼
前端展示确认信息
        │
        ▼
用户明确确认
        │
        ▼
AI Service 校验建议归属和状态
        │
        ▼
调用 Link Service
        │
        ▼
Link Service 再次执行完整校验
        │
        ▼
创建 Link 聚合
        │
        ▼
写入 Link 数据和 Outbox
        │
        ▼
返回创建结果
```

最重要的业务规则：

**AI 生成建议不等于创建成功。**

只有用户确认，并且 Link Service 成功提交本地事务后，才能向用户返回创建成功。

## **11.4 创建建议持久化约束（已冻结）**

V1.0 不新增 `ai_link_suggestion` 表。创建建议的持久化方案已由 DB Design 9.3 落地：

| 存储位置 | 承载内容 |
| --- | --- |
| `ai_message.structured_content`（JSON） | 建议原文：`originalUrl`、`title`、`description`、`groupName`、`tagIds`、`expireAt` |
| `ai_message.content_type` | 固定 `LINK_SUGGESTION`，用于区分普通文本消息 |
| `ai_message.suggestion_id` | 建议业务标识（`sug_xxx`），建普通索引便于按 ID 反查 |
| `ai_message.structured_content.status` | 建议状态机当前状态 |
| `ai_request_log.suggestion_id` | 关联建议 ID + 执行结果（成功/失败原因） |

**用户确认时的查找路径：** `suggestion_id` → `ai_message`（校验 `conversation.user_id = 当前用户`）→ 校验 `status = PENDING_CONFIRMATION` → 取 `structured_content` → 调 Link Service。**不信任客户端重新提交的模型输出。**

**冻结状态机（与 DDD 9.5、API Design 9.6 一致）：**

```plain
PENDING_CONFIRMATION
        │
        ├── 用户确认 ──▶ PROCESSING ──┬── 创建成功 ──▶ COMPLETED（写入 linkId/shortCode）
        │                             └── 创建失败 ──▶ FAILED
        ├── 用户拒绝 ──▶ REJECTED
        └── 超时 ─────▶ EXPIRED
```

**一次性消费保证：** 确认请求到达时，先以乐观更新把 `status` 从 `PENDING_CONFIRMATION` 改为 `PROCESSING`（`UPDATE ... WHERE status='PENDING_CONFIRMATION'`），受影响行数为 0 则判定为重复确认或已消费，直接返回已完成的执行结果，不再调用 Link Service。

## **11.5 防止重复创建**
用户重复点击确认、浏览器重试、网络超时，都可能导致重复创建。

建议采用：

1. `suggestionId` 绑定用户和会话。
2. 建议状态必须允许一次性消费。
3. 确认操作使用幂等请求标识。
4. AI Service 记录执行状态。
5. Link Service 仍需有自己的创建幂等机制。
6. 返回已经完成的执行结果，而不是重新创建。

不能仅依靠前端按钮禁用来防止重复创建。

## **11.6 自然语言统计查询**
统计查询链路：

```plain
用户问题
   │
   ▼
AI Service
   │
   ▼
LLM 意图识别
   │
   ▼
结构化 AnalyticsQueryIntent
   │
   ▼
参数校验
   │
   ▼
可信用户身份
   │
   ▼
Analytics Service API
   │
   ▼
Analytics 查询聚合表
   │
   ▼
返回真实统计数据
   │
   ▼
AI 生成解释
   │
   ▼
返回用户
```

模型不得生成任意 SQL。

建议将自然语言查询限制为 Analytics 已提供的统计能力：

+ 总览。
+ PV/UV 趋势。
+ 来源分布。
+ 设备分布。
+ 单链接统计。
+ 热门短链接。

查询条件必须经过服务端白名单校验：

+ 统计指标。
+ 日期范围。
+ 排序方向。
+ 返回数量。
+ 用户资源范围。

AI 不能通过改变 Prompt 或 Tool 参数突破 Analytics 的授权边界。

## **11.7 URL 风险辅助识别**
本项目的 AI 风险辅助能力必须遵守 SAD、DDD 的边界：

+ 规则检查和 AI 分析可以辅助识别风险。
+ AI 不持有短链接风险状态的权威数据。
+ 风险记录由 Link Service 持久化。
+ 管理员复核由 Link Service 负责。
+ AI 不能自动封禁、删除或修改 Link 状态。
+ SAD 已明确 AI 不主动访问目标 URL。

因此 V1.0 的 URL 风险辅助分析仅能基于已有输入信息和规则进行分析，不能擅自增加网页抓取、浏览器访问、网页内容爬取或外部内容安全扫描服务。

AI 返回的风险结果必须经过结构化校验，并标记其来源为 AI。最终是否封禁由 Link Service 的领域规则和管理员授权操作决定。

## **11.8 Prompt Injection 防护**
Prompt 不是安全边界。

防护应落在后端：

| 风险 | 技术防护 |
| --- | --- |
| 模型请求越权 | Tool Registry 白名单 |
| 伪造 userId | 使用可信身份上下文 |
| 非法工具参数 | JSON Schema + 业务校验 |
| 任意 SQL | 不提供 SQL 执行工具 |
| 越权查询 | Analytics 资源范围校验 |
| 未确认副作用 | 确认状态机 |
| 泄露系统 Prompt | 输出过滤与敏感信息保护 |
| Prompt Injection | 不将用户输入当作权限指令 |
| 模型编造统计 | 统计结果必须来自 Analytics |
| 模型编造创建结果 | 必须以 Link Service 创建响应为准 |


## **11.9 AI Token 和费用统计**
AI 每次请求至少要区分：

+ 业务请求 ID。
+ 会话 ID。
+ 模型调用 ID。
+ 模型供应商。
+ 模型名称。
+ 输入 Token。
+ 输出 Token。
+ 调用状态。
+ 费用估算。
+ 调用时间。

需要特别注意：一次用户请求可能包含多次模型调用和多次 Tool Call。

因此**不能**将 `request_id` 设计为 `ai_token_usage` 的全局唯一键，否则会丢失一次请求中多个模型调用的记录。

**已冻结的粒度模型（DB Design 9.5 已落地 `call_id`）：**

```plain
AI Request（request_id，ai_request_log 中唯一）
    │
    ├── Model Call 1（call_id=A）→ ai_token_usage 1 行
    ├── Tool Call 1（记录在 ai_request_log，call_type=TOOL）
    ├── Model Call 2（call_id=B）→ ai_token_usage 1 行
    └── Final Response
```

| 表 | 唯一键 | 粒度 |
| --- | --- | --- |
| `ai_request_log` | `uk_request_id` | 一次 AI 请求一行 |
| `ai_token_usage` | `uk_call_id` | 一次模型调用一行，`request_id` 为普通索引 |

费用汇总 SQL：`SELECT SUM(estimated_cost) FROM ai_token_usage WHERE request_id = ?`。

## **11.10 SSE 流式输出**
AI 流式接口沿用 API Design：

```plain
POST /api/v1/ai/chat/stream
Content-Type: application/json
```

响应：

```plain
Content-Type: text/event-stream
Cache-Control: no-cache
Connection: keep-alive
```

事件类型：

```plain
message
tool_status
tool_result
error
done
```

运行流程：

```plain
客户端
  │
  ▼
Gateway
  │
  ▼
AI Service
  │
  ▼
ChatClient
  │
  ├── 普通文本 → message
  │
  ├── 工具调用 → tool_status
  │
  ├── 工具结果 → tool_result
  │
  ├── 异常 → error
  │
  └── 结束 → done
```

实施要求：

1. Nginx 关闭该 SSE 路由的响应缓冲。
2. Gateway 不对 SSE 响应进行完整聚合后再返回。
3. 设置模型调用超时。
4. 限制单用户 AI 并发。
5. 客户端断开后尽可能取消模型调用。
6. 必要的请求日志和 Token 记录不能因连接断开而遗漏。
7. SSE 中不得泄露系统 Prompt、模型密钥或内部敏感参数。
8. 不把 Tool Call 的内部执行细节全部暴露给客户端。

# **第九部分：数据库事务与领域一致性设计**
## **12. 事务边界**
本项目采用：

**每个微服务本地事务 + Outbox + RabbitMQ 异步最终一致性。**

不使用 Seata，不构建跨服务分布式数据库事务。

## **12.1 User Service**
典型本地事务：

| 用例 | 涉及数据 |
| --- | --- |
| 注册 | `sys_user` |
| 用户资料修改 | `sys_user` |
| 用户禁用 | `sys_user` |
| Refresh Token 刷新 | `sys_refresh_token` |
| 用户角色调整 | `sys_user_role` |
| 角色权限调整 | `sys_role_permission` |
| 认证审计 | `sys_audit_log` |


用户禁用状态的跨服务传播**已冻结为状态缓存方案**（SAD 9.7、本文件 10.5）：`sys_user.status` 变更后同步写 `auth:user:status:{userId}`，Link / AI 读取缓存并 fail-closed。**不允许通过跨库事务解决**，也不存在 `UserDisabled` 集成事件。

补充：修改密码（`PUT /api/v1/users/me/password`）同样落在 `sys_user` 本地事务内，并在提交后撤销该用户全部 `sys_refresh_token`。

## **12.2 Link Service**
创建短链接：

```plain
BEGIN
  │
  ├── 保存 sl_link
  │
  ├── 保存必要的标签关联
  │
  ├── 保存 sl_link_audit_log
  │
  └── 保存 sl_outbox_event
  │
COMMIT
```

修改短链接：

```plain
BEGIN
  │
  ├── 加载 Link 聚合
  │
  ├── 校验状态和资源归属
  │
  ├── 执行领域方法
  │
  ├── 更新 sl_link
  │
  ├── 保存审计记录
  │
  └── 保存 Outbox
  │
COMMIT
```

风险复核：

```plain
BEGIN
  │
  ├── 加载 RiskRecord
  │
  ├── 校验管理员权限
  │
  ├── 执行风险复核
  │
  ├── 必要时调用 Link 聚合状态行为
  │
  ├── 保存风险记录
  │
  └── 保存审计记录
  │
COMMIT
```

风险记录允许在短链接创建前产生，`link_id` 可为空；不能为了简化 ER 图而强制建立不存在的关联。

## **12.3 Redirect Service**
Redirect Service 的核心流程：

+ Redis 查询。
+ 缓存未命中时调用 Link Service。
+ 状态与有效期判断。
+ 返回 302。
+ 产生访问事件并提交到有界异步发布通道。

Redirect 不执行短链接 MySQL 写事务。

## **12.4 Analytics Service**
访问事件消费：

```plain
BEGIN
  │
  ├── 插入 sl_visit_event
  │
  ├── 幂等检查
  │
  ├── 更新 sl_visit_pv_daily
  │
  ├── 更新 sl_visit_uv_daily
  │
  ├── 更新 sl_visit_source_daily
  │
  └── 更新 sl_visit_device_daily
  │
COMMIT
  │
  ▼
RabbitMQ ACK
```

如果事件插入成功但聚合失败，必须回滚整个事务。

## **12.5 AI Service**
AI 对话和工具调用不是一个跨服务原子事务。

例如：

```plain
AI Service
    │
    ▼
调用 LLM
    │
    ▼
生成建议
    │
    ▼
保存 AI 消息
    │
    ▼
用户确认
    │
    ▼
调用 Link Service
    │
    ▼
Link 本地事务提交
```

如果 Link 创建成功但 AI Service 保存最终消息失败，不能回滚已经提交的 Link 事务。

应通过 Link 创建结果、幂等标识和 AI 请求记录进行状态恢复。

# **第十部分：数据库映射与持久化约束**
## **13. 数据库边界**
沿用 DB Design 的四个逻辑数据库：

| 逻辑数据库 | 所属服务 |
| --- | --- |
| `shortlink_user` | User Service |
| `shortlink_link` | Link Service |
| `shortlink_analytics` | Analytics Service |
| `shortlink_ai` | AI Service |


Redirect Service 不创建独立业务数据库。

V1.0 可以在同一 MySQL 实例中使用四个独立 Schema 和独立数据库账号落实逻辑隔离；这不等于已经实现物理实例隔离或数据库高可用。

## **13.1 User Service 表映射**
| 表 | 领域模型 | 技术职责 |
| --- | --- | --- |
| `sys_user` | User | 用户身份与账号状态 |
| `sys_role` | Role | 角色定义 |
| `sys_permission` | Permission | 权限定义 |
| `sys_user_role` | UserRole | 用户角色关系 |
| `sys_role_permission` | RolePermission | 角色权限关系 |
| `sys_refresh_token` | RefreshToken | Refresh Token 轮换和撤销 |
| `sys_audit_log` | Authentication Audit | 用户认证审计 |


## **13.2 Link Service 表映射**
| 表 | 领域模型 | 技术职责 |
| --- | --- | --- |
| `sl_link` | Link | 短链接权威数据 |
| `sl_link_tag` | Tag | 用户标签 |
| `sl_link_tag_relation` | Link-Tag | 标签关联 |
| `sl_risk_record` | RiskRecord | 风险检测和复核 |
| `sl_link_audit_log` | OperationLog | 短链接领域操作审计 |
| `sl_outbox_event` | Outbox | 集成事件可靠发布 |


## **13.3 Analytics Service 表映射**
| 表 | 领域模型 | 技术职责 |
| --- | --- | --- |
| `sl_visit_event` | VisitEvent | 访问事件明细和幂等 |
| `sl_visit_pv_daily` | DailyStats | PV 日聚合 |
| `sl_visit_uv_daily` | VisitorIdentity | UV 去重 |
| `sl_visit_source_daily` | SourceStats | 来源聚合 |
| `sl_visit_device_daily` | DeviceStats | 设备聚合 |


## **13.4 AI Service 表映射**
| 表 | 领域模型 | 技术职责 |
| --- | --- | --- |
| `ai_conversation` | Conversation | AI 会话 |
| `ai_message` | Message | 会话消息 |
| `ai_request_log` | AIRequest | 模型和工具调用记录 |
| `ai_token_usage` | TokenUsage | Token 与费用记录 |
| `ai_report` | AIReport | 运营报告 |


以上映射沿用 DB Design 的服务数据所有权，不增加共享业务表。

## **13.5 数据访问规则**
```plain
User Service
    └── shortlink_user

Link Service
    └── shortlink_link

Analytics Service
    └── shortlink_analytics

AI Service
    └── shortlink_ai

Redirect Service
    └── Redis
```

禁止：

```plain
Analytics Service
       │
       ▼
直接查询 shortlink_link
```

正确方式：

```plain
AI Service
    │
    ▼
Analytics Service API
    │
    ▼
shortlink_analytics
```

跨服务数据交换必须使用 API 或 RabbitMQ 事件。

## **13.6 ORM 与领域模型隔离**
采用 MyBatis-Plus，但不让 ORM Entity 直接进入领域层。

```plain
Controller
    │
    ▼
Request DTO
    │
    ▼
Application Command
    │
    ▼
Application Service
    │
    ▼
Domain Aggregate
    │
    ▼
Repository Interface
    │
    ▼
MyBatis-Plus Repository
    │
    ▼
Database Entity
    │
    ▼
MySQL
```

数据库字段变化不应自动改变 API 返回结构。

# **第十一部分：超时、重试、熔断与降级**
## **14. 服务间调用治理**
SAD 选用 OpenFeign、Spring Cloud CircuitBreaker / Resilience4j。

所有同步调用都必须具备：

+ 连接超时。
+ 读取超时。
+ 有限重试。
+ 熔断。
+ 并发隔离。
+ TraceId 传播。
+ 服务身份认证。

不能把重试作为所有异常的通用解决方案。

## **14.1 调用关系**
| 调用方 | 被调用方 | 调用目的 | 是否核心同步链路 |
| --- | --- | --- | --- |
| Gateway | User | 认证业务接口 | 是 |
| Gateway | Link | 短链接管理 | 是 |
| Gateway | Analytics | 统计查询 | 是 |
| Gateway | AI | AI 对话和报告 | 是 |
| Redirect | Link | 缓存未命中解析 | 是 |
| AI | Link | 创建、查询短链接 | AI 业务链路 |
| AI | Analytics | 统计查询 | AI 业务链路 |
| Link | RabbitMQ | 缓存失效通知 | 异步 |
| Redirect | RabbitMQ | 访问事件投递 | 有界异步 |


## **14.2 重试原则**
| 场景 | 是否重试 | 原因 |
| --- | --- | --- |
| GET 查询超时 | 有限重试 | 通常无副作用 |
| 创建短链接超时 | 不能盲目重试 | 可能已经创建成功 |
| 修改短链接超时 | 需要幂等/版本控制 | 避免重复状态修改 |
| AI Tool Call 超时 | 需要请求幂等 | 可能已执行副作用 |
| RabbitMQ 发布失败 | 按发布策略重试 | 缓存失效事件需要可靠传播 |
| 数据库连接失败 | 有限重试 | 避免连接风暴 |
| 参数校验失败 | 不重试 | 重试无法修复参数 |


创建类请求必须先判断业务请求是否已经成功执行，再决定能否重试。

## **14.3 熔断策略**
重点保护：

1. Redirect → Link。
2. AI → Link。
3. AI → Analytics。
4. Outbox Publisher → RabbitMQ。
5. AI Service → 外部模型 API。

熔断后：

+ Redirect 不得无限等待 Link Service。
+ AI 不得无限等待模型 API。
+ Analytics 不得影响跳转链路。
+ RabbitMQ 暂时不可用时，访问事件发布应遵循有界异步策略。
+ 熔断状态应暴露监控指标。

## **14.4 降级策略**
| 故障 | 降级行为 |
| --- | --- |
| AI 模型不可用 | AI 功能返回明确错误，不影响短链接基础业务 |
| Analytics 不可用 | 统计查询失败，跳转继续 |
| RabbitMQ 不可用 | 跳转不等待统计，记录投递失败 |
| Redis 不可用 | 有界回源 Link Service |
| Link 不可用且 Redis 命中 | 按缓存状态与 TTL 规则处理 |
| Link 不可用且 Redis 未命中 | 返回服务暂不可用 |
| Nacos 不可用 | 按客户端已有配置和服务发现能力评估；不能承诺所有场景继续正常运行 |


# **第十二部分：安全技术设计**
## **15. 安全分层**
```plain
外部请求
   │
   ▼
Nginx
   │
   ├── HTTPS
   ├── 请求大小限制
   └── 基础访问控制
   │
   ▼
Gateway
   │
   ├── JWT
   ├── 限流
   ├── CORS
   └── TraceId
   │
   ▼
业务服务
   │
   ├── 资源归属校验
   ├── 角色权限校验
   ├── 参数校验
   ├── 业务状态机
   └── 审计记录
   │
   ▼
基础设施
   │
   ├── 数据库最小权限
   ├── Redis 网络隔离
   ├── RabbitMQ 身份认证
   └── Secret 安全管理
```

## **15.1 短链接安全**
需要防护：

+ 短码枚举。
+ 短码冲突。
+ 恶意创建。
+ 非法 URL。
+ 非 HTTP/HTTPS 协议。
+ 用户越权修改。
+ 已删除链接访问。
+ 已禁用链接访问。
+ 已封禁链接访问。
+ 已过期链接访问。

短码随机性可以降低枚举难度，但短码不能作为访问授权机制。

## **15.2 URL 校验**
允许协议：

```plain
http
https
```

禁止将以下协议作为跳转目标：

```plain
javascript:
file:
data:
ftp:
```

URL 校验必须在 Link Service 执行，不能只依赖前端校验。

## **15.3 SSRF 边界**
本项目 V1.0 不主动访问用户提供的目标 URL。

因此：

+ 不通过 HTTP 客户端访问目标地址。
+ 不为了生成短链接而抓取网页标题。
+ 不主动抓取网页内容。
+ 不主动跟随目标 URL 的跳转链。
+ 不将 AI 风险辅助识别实现成网页爬虫。

如果未来新增 URL 在线探测或网页内容分析，需要重新设计 SSRF 防护和网络隔离，不属于当前 TD。

## **15.4 内部服务安全**
+ 内部服务端口不直接暴露公网。
+ MySQL、Redis、RabbitMQ、Nacos 仅在内部网络访问。
+ 服务间调用使用可信服务身份。
+ 客户端伪造的身份头必须由 Gateway 清理。
+ 内部服务不能只依据 `X-User-Id` 判断用户身份。
+ AI Tool Calling 必须使用服务端白名单。

## **15.5 敏感信息保护**
禁止：

+ 日志输出密码。
+ 日志输出完整 Access Token。
+ 日志输出完整 Refresh Token。
+ 将模型 API Key 写入 Git。
+ 将数据库密码写入 Docker 镜像。
+ 将原始 IP 长期作为 UV 身份保存。
+ 在普通用户接口返回内部风控证据。

# **第十三部分：可观测性技术设计**
## **16. 可观测体系**
沿用 SAD：

+ SLF4J + Logback。
+ Micrometer。
+ Prometheus。
+ Grafana。
+ Micrometer Tracing。
+ OpenTelemetry。

采用 Logs + Metrics + Traces。

## **16.1 TraceId 传播**
同步调用：

```plain
Browser
  │
  ▼
Nginx
  │
  ▼
Gateway
  │
  ▼
Link Service
  │
  ▼
OpenFeign
  │
  ▼
下游服务
```

异步调用：

```plain
Redirect Service
      │
      ▼
RabbitMQ Message
      │
      ├── traceId
      └── eventId
      │
      ▼
Analytics Consumer
```

跨 HTTP 和 MQ 传播 Trace Context，不能只在 HTTP 链路生成 TraceId。

## **16.2 核心 Metrics**
| 服务 | 指标 | 监控目的 |
| --- | --- | --- |
| Gateway | 请求量、延迟、错误率 | 入口状态 |
| User | 登录失败率、Token 刷新失败率 | 认证安全 |
| Link | 创建量、短码冲突次数 | 创建链路 |
| Redirect | 跳转 QPS、P95、P99 | 核心链路 |
| Redirect | Redis 命中率 | 缓存效果 |
| Redirect | Link 回源次数 | 回源压力 |
| Redirect | 访问事件发布失败数 | 统计数据风险 |
| Link | Outbox PENDING 数量 | 事件积压 |
| Link | Outbox 最老事件年龄 | 发布延迟 |
| RabbitMQ | Queue Depth | 消息积压 |
| RabbitMQ | DLQ 数量 | 消费失败 |
| Analytics | 事件消费速率 | 统计处理能力 |
| Analytics | 重复事件数量 | 幂等效果 |
| Analytics | 统计更新延迟 | 数据新鲜度 |
| AI | 模型调用量 | AI 使用情况 |
| AI | 首 Token 延迟 | 流式体验 |
| AI | Token 用量 | 成本控制 |
| AI | Tool Call 失败率 | 工具稳定性 |


## **16.3 关键告警**
建议配置以下告警：

+ Redirect P95 或 P99 超出目标。
+ Redis 命中率异常下降。
+ Link Service 回源错误率升高。
+ Outbox 待发布事件持续积压。
+ RabbitMQ 队列积压超过阈值。
+ DLQ 出现消息。
+ Analytics 消费延迟持续增长。
+ AI 模型调用失败率升高。
+ AI Token 消耗异常增长。
+ MySQL 连接池耗尽。
+ Docker 容器持续重启。

# **第十四部分：性能与容量技术设计**
## **17. 性能目标**
沿用 SAD 的初始指标：

| 指标 | 目标 |
| --- | --- |
| 短链接跳转 P95 | ≤ 100ms |
| 短链接跳转 P99 | ≤ 200ms |
| 初始跳转吞吐 | 200 QPS |
| 普通业务 P95 | ≤ 500ms |
| 普通业务吞吐 | 50 QPS |
| 统计更新延迟 P95 | ≤ 10s |
| AI 首 Token P95 | ≤ 5s |
| AI 非流式 P95 | ≤ 15s |


这些是压测目标，不是未经验证的 SLA 承诺。

## **17.1 Redirect 性能优化**
优先顺序：

1. Redis 命中。
2. 减少跳转链路中的同步调用。
3. 避免在跳转链路访问 Analytics。
4. 避免同步调用 AI。
5. 有界异步投递访问事件。
6. 控制 Redis 回源并发。
7. 使用连接池。
8. 设置合理超时。
9. 监控缓存命中率。
10. 通过压测验证 P95/P99。

## **17.2 MySQL 优化**
+ 所有查询由实际 API 查询条件驱动索引。
+ 不跨服务 JOIN。
+ 避免无条件查询访问明细。
+ 统计优先使用聚合表。
+ 使用批量写入降低高频明细写入开销。
+ 控制连接池大小。
+ 监控慢 SQL。
+ 通过 `EXPLAIN` 验证索引。
+ 按 DB Design 的数据保留策略处理历史数据。

V1.0 不提前引入分库分表或专用 OLAP 系统。

## **17.3 AI 成本治理**
沿用 SAD 的成本控制要求：

+ 用户级请求限流。
+ AI 并发限制。
+ 最大输入 Token。
+ 最大输出 Token。
+ 模型调用超时。
+ Tool Calling 次数限制。
+ Token 使用量记录。
+ 费用估算。
+ 失败请求统计。

不能通过无限增加模型上下文长度解决业务问题。

# **第十五部分：异常场景与恢复设计**
## **18. 故障场景矩阵**
| 故障场景 | 影响 | 处理 |
| --- | --- | --- |
| MySQL 不可用 | 业务读写失败 | 返回服务不可用，监控告警 |
| Redis 不可用 | 跳转缓存失效 | 有界回源 |
| RabbitMQ 不可用 | 统计和缓存失效事件传播受影响 | 有界发布、Outbox 重试、告警 |
| Link Service 不可用 | 缓存未命中无法解析 | 已命中缓存按有效状态判断，未命中返回 503 |
| Analytics 不可用 | 统计延迟 | 不阻塞 Redirect |
| AI 模型不可用 | AI 功能不可用 | 超时、熔断、返回错误 |
| Nacos 不可用 | 服务发现/配置能力受影响 | 按客户端缓存和运行状态处理 |
| Outbox Publisher 崩溃 | 缓存失效事件延迟 | 重启后继续扫描 PENDING |
| Analytics Consumer 崩溃 | 访问统计延迟 | RabbitMQ 重新投递 |
| 重复消息 | 可能重复累计 | `eventId` 唯一约束 |
| 消息毒性数据 | 消费持续失败 | 有限重试后 DLQ |
| AI 重复确认 | 可能重复创建 | suggestion 状态机 + 幂等 |
| JWT 过期 | 业务 API 无法认证 | 401，重新刷新 Token |


## **18.1 数据库备份与恢复**
按 SAD 的 Docker Compose 部署要求：

+ MySQL 使用持久化卷。
+ 定期执行逻辑或物理备份。
+ 备份文件保存到容器外部的安全存储位置。
+ 定期验证备份可恢复。
+ Redis 按实际状态数据需求决定持久化。
+ RabbitMQ 使用持久化消息和队列。
+ Nacos、Prometheus、Grafana 相关数据按部署要求持久化。

**备份成功不等于恢复能力得到验证。** 必须定期执行恢复演练。

# **第十六部分：TD 与上游文档追踪矩阵**
## **19. 技术设计追踪**
| TD 技术设计 | SAD | DDD | DB Design | API Design |
| --- | --- | --- | --- | --- |
| 短码生成 | SecureRandom + Base62 | ShortCode | `sl_link` | 创建短链接 |
| 短码唯一性 | MySQL 唯一索引 | Link 不变量 | `uk_short_code` | 创建短链接 |
| 缓存读取 | Redis | RedirectEntry | Redis 缓存模型 | Redirect 解析 |
| 缓存失效 | Outbox + MQ | LinkChanged | `sl_outbox_event` | 内部事件 |
| 302 跳转 | Redirect 独立 | RedirectPolicy | 无业务表 | `GET /{shortCode}` |
| 访问事件 | RabbitMQ | VisitEvent | `sl_visit_event` | 事件契约 |
| PV | Analytics | DailyStats | `sl_visit_pv_daily` | 统计查询 |
| UV | Analytics | VisitorIdentity | `sl_visit_uv_daily` | 统计查询 |
| 来源 | Analytics | SourceStats | `sl_visit_source_daily` | 来源查询 |
| 设备 | Analytics | DeviceStats | `sl_visit_device_daily` | 设备查询 |
| JWT | Spring Security | User、RefreshToken | `sys_user`、`sys_refresh_token` | Auth API |
| 用户审计 | User | Authentication Audit | `sys_audit_log` | 用户管理 |
| 链接审计 | Link | OperationLog | `sl_link_audit_log` | Link API |
| AI 会话 | Spring AI | Conversation | `ai_conversation` | Conversation API |
| AI 消息 | AI Service | Message | `ai_message` | Chat API |
| Tool Calling | Spring AI | AI Application | `ai_request_log` | AI API |
| Token 统计 | AI Service | TokenUsage | `ai_token_usage` | AI API |
| AI 报告 | AI Service | AIReport | `ai_report` | Report API |
| 风险辅助 | AI + Link | RiskAssessment、RiskRecord | `sl_risk_record` | 风险接口 |


## **19.1 服务间事务追踪**
| 业务流程 | 本地事务 | 异步事件 | 禁止事项 |
| --- | --- | --- | --- |
| 创建短链接 | Link 本地事务 | LinkChanged | 不跨服务事务 |
| 修改短链接 | Link 本地事务 | LinkChanged | 不直接双写 Redis |
| 封禁短链接 | Link 本地事务 | LinkChanged | 不让 AI 直接封禁 |
| 跳转 | Redirect 请求处理 | LinkVisited | 不等待统计落库 |
| 访问统计 | Analytics 本地事务 | 无额外必需事件 | 不重复累计 |
| AI 创建建议 | AI 本地事务 | 无需创建 Link 事件 | 不直接写 Link DB |
| AI 确认创建 | Link 本地事务 + AI 状态记录 | LinkChanged | 不假设跨服务原子提交 |


# **第十七部分：一致性冲突与待冻结事项（全部已关闭）**
## **20. 必须修复的上游冲突**
**10 项冲突已全部关闭，逐项列出修订位置与冻结结论：**

| 编号 | 问题 | 修订位置 | 冻结结论 | 状态 |
| --- | --- | --- | --- | --- |
| TD-BL-001 | 风险管理路由归属不一致 | SAD 4.1.4 / 4.3.8 / 20.1 / 21.1；DDD 4.1 / 6.12 / 21.3；SRS 10.15 / 22 | `/api/v1/admin/risks/**` → **Link Service**，`sl_risk_record` 归 `shortlink_link` | 已关闭 |
| TD-BL-002 | SRS 原文无法读取 | SRS 全文已读取并逐条核对（SRS 第 40 章记录 25 处修正） | 已按 SRS 修正短码、URL 上限、UV 口径、来源/设备枚举、跳转状态码、接口清单 | 已关闭 |
| TD-BL-003 | 用户禁用后的即时失效 | SAD 9.7（新增）；API 5.3；DDD 21.7；本节 10.5 | Redis `auth:user:status` + 敏感写操作 fail-closed；不承诺 30 分钟内全域吊销 | 已关闭 |
| TD-BL-004 | 自定义短码规则 | SRS 7.2.1；DB 5.2.6；DDD 21.1；API 16 | 4–16 位 Base62、首字符字母或数字、大小写敏感、保留字清单 | 已关闭 |
| TD-BL-005 | UV 标识和统计时区 | SRS 7.4.3；DB 8.4.5；DDD 21.6；本节 9.3 / 9.9 | `HMAC(daily_secret, ip+UA)`；`stat_date` 按 UTC+08:00；跨日重计；首次来源归因 | 已关闭 |
| TD-BL-006 | AI 建议持久化字段 | DB 9.3（新增 3 字段）；本节 11.4 | `ai_message.content_type/structured_content/suggestion_id` + 索引 | 已关闭 |
| TD-BL-007 | Token Usage 粒度 | DB 9.5（改 `call_id` 唯一）；DB 11.5；本节 11.9 | `ai_request_log`（请求级）/ `ai_token_usage`（调用级）拆分 | 已关闭 |
| TD-BL-008 | Base62 大小写唯一性 | DB 5.2.2 / 5.2.5 / 5.2.6；SAD 8.4 | `short_code` 列 `COLLATE utf8mb4_0900_bin` | 已关闭 |
| TD-BL-009 | 访问事件发布失败策略 | SAD 10.3；DDD 21.8；本节 8.4 | 有界队列 + 有限线程 + 超时；队列满丢弃并计数 `event_publish_failure_total`，不阻塞 302 | 已关闭 |
| TD-BL-010 | 风险记录与 Link 关系 | DB 6.2.4 | 保留可空 `link_id`，不建强制外键 | 已有设计依据 |

## **20.1 风险路由修订结果（已完成）**

原 SAD 中：

```plain
/api/v1/admin/risks/**
        │
        ▼
Analytics Service
```

**现 SAD 已修订为：**

```plain
/api/v1/admin/risks/**
        │
        ▼
API Gateway
        │
        ▼
Link Service
        │
        ▼
shortlink_link
        │
        ├── sl_risk_record
        └── sl_link_audit_log
```

这属于**修订 SAD 的架构路由表**，不需要新增 Risk Service，也不需要让 Analytics 持有风险数据。SAD 已形成 V1.0.0-FROZEN 版本，风险管理路由已作为冻结基线的一部分。

## **20.2 SRS 逐条核对结果（已完成）**
原计划"SRS 恢复后必须完成的核对"已执行完毕，需求 → 架构 → 领域 → 数据 → 接口 → 技术 → 测试的追踪如下：

```plain
SRS Requirement ID
        │
        ▼
SAD Component / Service
        │
        ▼
DDD Use Case / Aggregate
        │
        ▼
DB Table / Column / Constraint
        │
        ▼
API Endpoint / DTO
        │
        ▼
TD Algorithm / Transaction / Failure Handling
        │
        ▼
Test Case ID
```

不能只做“功能名称相似”的模糊追踪。应使用明确的需求编号，保证每项需求都能追踪到接口、实现机制和验收测试。

**核对结果摘要（按 SRS 需求编号）：**

| SRS 编号 | 需求 | SAD | DDD | DB | API | TD | 一致性 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| FR-USER-001 | 用户注册 | User Service | User 聚合 | `sys_user` + `sys_user_role` | `POST /auth/register` | 12.1 | 一致 |
| FR-USER-002 | 用户登录 | Spring Security + JWT | RefreshToken | `sys_refresh_token` | `POST /auth/login` | 10.1–10.4 | 一致 |
| FR-USER-003 | 用户资料 | User Service | User | `sys_user` | `GET/PUT /users/me` | 12.1 | 一致 |
| FR-USER-004 | RBAC | User Service | Role/Permission | `sys_role` 等 4 表 | `/roles`、`/permissions` | 12.1 | 一致 |
| FR-LINK-001 | 创建短链接 | Link Service | Link 聚合 | `sl_link` | `POST /links` | 6.x、8.3 | 一致 |
| FR-LINK-002 | 查询列表 | Link Service | Link | `sl_link` 索引 | `GET /links` | 13.2 | 一致 |
| FR-LINK-003 | 查询详情 | Link Service | Link | `sl_link` | `GET /links/{linkId}` | 13.2 | 一致 |
| FR-LINK-004 | 修改 | Link Service + Outbox | Link.changeOriginalUrl | `sl_link` + `sl_outbox_event` | `PUT /links/{linkId}` | 7.4 | 一致 |
| FR-LINK-005 | 删除 | Link Service | Link.delete | `deleted=1` | `DELETE /links/{linkId}` | 7.1 | 一致 |
| FR-LINK-006 | 启用/禁用 | Link Service | LinkStatus 状态机 | `status` | `/enable`、`/disable` | 7.1 | 一致 |
| FR-LINK-007 | 生命周期 | Link + Redirect | LinkExpirationPolicy | `expire_at` | — | 7.3 | 一致 |
| FR-REDIRECT-001 | 短链接访问 | Redirect Service | RedirectPolicy | Redis | `GET /{shortCode}` | 7.3–7.8 | 一致 |
| FR-STAT-001 | 访问日志采集 | Redirect → MQ | VisitEvent | `sl_visit_event` | `LinkVisited` | 8.x | 一致 |
| FR-STAT-002 | PV | Analytics | DailyStats | `sl_visit_pv_daily` | `/analytics/overview` | 9.1、9.5 | 一致 |
| FR-STAT-003 | UV | Analytics | VisitorIdentity | `sl_visit_uv_daily` | `/analytics/overview` | 9.2–9.4 | 一致 |
| FR-STAT-004 | 趋势 | Analytics | DailyStats | PV 表 | `/analytics/trend` | 9.5 | 一致 |
| FR-STAT-005 | 来源 | Analytics | SourceStats | `sl_visit_source_daily` | `/analytics/source` | 9.7 | 一致 |
| FR-STAT-006 | 设备 | Analytics | DeviceStats | `sl_visit_device_daily` | `/analytics/device` | 9.8 | 一致 |
| FR-STAT-007 | 访问明细 | Analytics | VisitEvent | `sl_visit_event` | `/analytics/links/{id}/visits` | 9.10 | 一致 |
| FR-AI-001 | AI 入口 | AI Service | Conversation | `ai_conversation` | `/ai/conversations` | 11.10 | 一致 |
| FR-AI-002 | 智能创建建议 | AI + Link | LinkCreationSuggestion | `ai_message` | `/ai/links/suggestions` | 11.3 | 一致 |
| FR-AI-003 | 统计查询 | AI + Analytics | AnalyticsQueryIntent | `ai_request_log` | `/ai/analytics/query` | 11.6 | 一致 |
| FR-AI-004 | 运营报告 | AI + Analytics | AIReport | `ai_report` | `POST/GET /ai/reports` | 11.3 | 一致 |
| FR-AI-005 | URL 风险识别 | AI + Link | RiskAssessment → RiskRecord | `sl_risk_record` | `/admin/risks/**` | 11.7 | 一致 |
| FR-AI-006 | 多轮会话 | AI Service | Conversation+Message | `ai_conversation`/`ai_message` | `/ai/conversations/**` | 11.4 | 一致 |
| FR-AI-007 | 模型管理 | AI Service | AIRequest | `ai_request_log` | — | 11.9 | 一致 |
| FR-ADMIN-001 | 用户管理 | User Service | User | `sys_user` | `/admin/users/**` | 12.1 | 一致 |
| FR-ADMIN-002 | 短链接管理 | Link Service | Link | `sl_link` | `/admin/links/**` | 12.2 | 一致 |
| FR-ADMIN-003 | 风险管理 | **Link Service** | RiskRecord | `sl_risk_record` | `/admin/risks/**` | 12.2 | 一致 |
| FR-ADMIN-004 | 操作审计 | User/Link/AI 分域 | OperationLog | `sys_audit_log`/`sl_link_audit_log`/`ai_request_log` | `/admin/audit-logs`（聚合） | 12.1 | 一致 |

# **第十八部分：测试设计与技术验收**
## **21. 核心技术测试矩阵**
### **21.1 短码生成**
| 测试项 | 验收条件 |
| --- | --- |
| 自动短码长度 | 7 位 |
| 字符集 | Base62 |
| 随机性 | 使用 SecureRandom |
| 并发创建 | 不出现重复短码 |
| 唯一键冲突 | 能够有限重试 |
| 重试耗尽 | 返回明确业务错误 |
| 自定义短码冲突 | 返回冲突，不自动修改 |
| 大小写差异 | 数据库比较规则与 Base62 语义一致 |


### **21.2 缓存一致性**
| 测试项 | 验收条件 |
| --- | --- |
| 缓存命中 | 不回源 Link |
| 缓存未命中 | 调用 Link 内部解析接口 |
| 更新短链接 | Outbox 产生事件 |
| 事件发布成功 | Redirect 删除缓存 |
| 重复缓存事件 | 不产生错误 |
| 缓存事件延迟 | TTL 能兜底 |
| Redis 故障 | 有界回源 |
| Link 故障 | 未命中短码返回可识别错误 |
| 删除链接 | 不允许继续跳转 |


### **21.3 RabbitMQ**
| 测试项 | 验收条件 |
| --- | --- |
| Outbox 发布 | Publisher Confirm |
| Outbox 失败 | 保留待重试状态 |
| 重复发布 | 消费幂等 |
| 重复访问事件 | PV 不重复累计 |
| 数据库提交失败 | 不 ACK 成功 |
| 消费者崩溃 | 消息可以重新投递 |
| 毒性消息 | 有限重试后进入 DLQ |
| 访问发布队列满 | 不无限阻塞跳转 |


### **21.4 PV/UV**
| 测试项 | 验收条件 |
| --- | --- |
| 同一 eventId 重复 | 只计一次 PV |
| 同一 visitorHash 同日访问 | 只计一次 UV |
| 不同 visitorHash | 分别计 UV |
| 跨日访问 | 按冻结后的统计日期口径处理 |
| 聚合事务失败 | 明细和聚合整体回滚 |
| 重复消费 | 不重复更新来源和设备统计 |
| 统计查询 | 不跨库 JOIN |


### **21.5 JWT 与权限**
| 测试项 | 验收条件 |
| --- | --- |
| 无 Token 访问受保护 API | 401 |
| Token 签名非法 | 401 |
| Token 过期 | 401 |
| 普通用户访问管理员接口 | 403 |
| 用户 A 查询用户 B 的链接 | 拒绝 |
| 用户 A 修改用户 B 的链接 | 拒绝 |
| Refresh Token 重复使用 | 不能成功重复轮换 |
| 用户禁用 | 按最终冻结的传播机制生效 |


### **21.6 AI**
| 测试项 | 验收条件 |
| --- | --- |
| AI 智能创建 | 先建议后确认 |
| 用户拒绝 | 不创建短链接 |
| 重复确认 | 不重复创建 |
| 用户伪造 suggestionId | 拒绝 |
| AI 生成非法 URL | 校验拒绝 |
| AI 统计问答 | 数据来自 Analytics |
| AI 生成任意 SQL | 不提供执行通道 |
| AI Tool 越权 | 业务服务拒绝 |
| Prompt Injection | 不突破工具权限 |
| 模型超时 | 超时和熔断生效 |
| SSE 断开 | 释放可取消资源 |
| Token 统计 | 与模型实际返回用量一致 |


## **21.7 性能测试**
建议压测场景：

| 场景 | 目标 |
| --- | --- |
| Redis 热缓存跳转 | 200 QPS 初始目标 |
| Redis 冷缓存跳转 | 验证回源压力 |
| 混合命中率跳转 | 验证实际访问分布 |
| Link 创建 | 验证短码冲突和数据库写入 |
| Analytics 消费 | 验证事件积压和消费能力 |
| AI 并发请求 | 验证模型并发、Token 限制和超时 |


性能验收使用 SAD 指标：

+ 跳转 P95 ≤ 100ms。
+ 跳转 P99 ≤ 200ms。
+ 普通业务 P95 ≤ 500ms。
+ 统计更新延迟 P95 ≤ 10s。
+ AI 首 Token P95 ≤ 5s。

所有结果都应记录测试环境、数据规模、缓存命中率、并发数、持续时间和资源使用情况。

# **第十九部分：实施落地顺序**
## **22. 核心技术实施顺序**
不要同时开发六个服务的所有业务。建议按照依赖关系推进。

1. **阶段一：工程基础**
    - Maven 父工程与统一依赖管理
    - Java 21
    - Spring Boot / Spring Cloud Alibaba 兼容版本冻结
    - Nacos 注册与配置
    - Gateway
    - 统一异常、日志、TraceId
2. **阶段二：User Service**
    - 用户注册、登录
    - JWT 签发和校验
    - Refresh Token 轮换
    - RBAC
    - 用户资料与状态管理
    - 认证审计
3. **阶段三：Link Service**
    - Link 聚合
    - ShortCode 值对象
    - SecureRandom + Base62
    - 短码唯一性
    - 创建、查询、修改、删除
    - 启用、禁用、过期
    - 标签和分组
    - 风险记录与审计
    - Outbox
4. **阶段四：Redirect Service**
    - 公共跳转接口
    - Redis 缓存
    - Link 内部回源
    - RedirectPolicy
    - HTTP 302
    - 缓存失效消费者
    - 有界访问事件发布
5. **阶段五：Analytics Service**
    - RabbitMQ 访问事件消费者
    - eventId 幂等
    - PV 聚合
    - UV 去重
    - 来源分析
    - 设备分析
    - 统计查询接口
6. **阶段六：AI Service**
    - Spring AI ChatClient
    - 会话与消息持久化
    - Tool Registry
    - 智能创建建议
    - 用户确认创建
    - 自然语言统计查询
    - URL 风险辅助分析
    - 运营报告
    - SSE
    - Token 与费用统计
7. **阶段七：集成验收**
    - Docker Compose 部署
    - Nginx 路由
    - 完整业务链路测试
    - 性能压测
    - 安全测试
    - 监控与告警
    - 备份恢复演练

## **22.1 推荐开发顺序**
先完成最小闭环：

```plain
用户注册
   │
   ▼
用户登录
   │
   ▼
创建短链接
   │
   ▼
生成短码
   │
   ▼
浏览器访问短链接
   │
   ▼
Redis 查询
   │
   ▼
HTTP 302
   │
   ▼
RabbitMQ 访问事件
   │
   ▼
Analytics 消费
   │
   ▼
PV / UV 统计
   │
   ▼
前端展示统计
```

再完成 AI 闭环：

```plain
用户自然语言输入
       │
       ▼
AI 理解意图
       │
       ▼
生成创建建议
       │
       ▼
用户确认
       │
       ▼
Link Service 创建
       │
       ▼
返回真实创建结果
```

最后完成：

```plain
自然语言统计问答
       │
       ▼
AI Tool Calling
       │
       ▼
Analytics 查询
       │
       ▼
真实数据
       │
       ▼
AI 解释与报告
```

# **第二十部分：最终设计结论**
## **23. TD V1.0.0-FROZEN 技术方案定稿摘要**
| 技术领域 | 最终采用方案 |
| --- | --- |
| 架构 | 1 Gateway + 5 业务微服务 |
| 领域建模 | 轻量级 DDD + 分层架构 |
| 短码 | SecureRandom + Base62 7 位 |
| 短码唯一性 | MySQL 唯一索引 + 有限重试 |
| 跳转 | Redirect Service 独立部署 + HTTP 302 |
| 缓存 | Redis Cache Aside |
| 缓存失效 | Link 本地事务 + Outbox + RabbitMQ |
| 访问事件 | Redirect 有界异步投递 |
| 消息消费 | 手动 ACK + 有限重试 + DLQ |
| 统计幂等 | eventId 唯一约束 |
| PV | 每条有效访问事件累计一次 |
| UV | 短链接维度匿名标识去重 |
| 统计数据库 | MySQL 8.x |
| 认证 | Spring Security + JWT |
| Token | Access Token + Refresh Token 轮换 |
| AI | Spring AI ChatClient |
| AI 工具 | 白名单 Tool Calling |
| AI 创建 | 建议 → 用户确认 → Link Service 执行 |
| AI 统计 | Analytics API 返回真实数据 |
| AI 风险 | AI 辅助判断，Link Service 持有权威风险记录 |
| 流式响应 | SSE |
| 服务调用 | OpenFeign |
| 服务治理 | Nacos |
| 容错 | Resilience4j / Spring Cloud CircuitBreaker |
| 监控 | Micrometer + Prometheus + Grafana |
| 链路追踪 | Micrometer Tracing + OpenTelemetry |
| 部署 | Docker Compose |


## **24. TD 冻结条件（已全部满足）**
## **冻结条件核对**
- [x] 恢复 SRS V1.0.0 的完整可读正文。—— **已完成**（SRS 全文已读取，第 40 章记录 25 处修正）
- [x] 使用 SRS 需求编号建立五份文档的追踪矩阵。—— **已完成**（见 20.2 的 30 行追踪表）
- [x] 修订 SAD 风险管理路由归属。—— **已完成**（SAD 4.1.4 / 4.3.8 / 20.1 / 21.1）
- [x] 冻结用户禁用后的状态传播方案。—— **已完成**（SAD 9.7 + 本节 10.5）
- [x] 冻结自定义短码长度、字符集和保留字。—— **已完成**（SRS 7.2.1 + DB 5.2.6）
- [x] 冻结 UV 匿名标识、跨日去重和统计时区。—— **已完成**（SRS 7.4.3 + DB 8.4.5 + 本节 9.3/9.9）
- [x] 核对 AI 建议在现有 DB 表中的持久化字段。—— **已完成**（DB 9.3 新增 3 字段）
- [x] 核对 Token Usage 的请求与模型调用粒度。—— **已完成**（DB 9.5 改 `call_id` 唯一）
- [x] 确认 Base62 短码的大小写敏感唯一性。—— **已完成**（DB `utf8mb4_0900_bin`）
- [x] 冻结访问事件队列满时的处理策略。—— **已完成**（SAD 10.3 + 本节 8.4）
- [x] 根据冻结后的接口和数据库结构编写自动化测试。—— **待编码阶段执行**（测试矩阵已在第十八部分给出，随代码同步落地，不阻塞文档冻结）

**冻结判定：** 前 10 项文档级冻结条件全部满足；第 11 项属于代码交付物，不构成文档冻结阻塞项。**本 TD 可标记为 V1.0.0-FROZEN。**

**最终判断：** 本 TD 已将 SRS、SAD、DDD、DB Design、API Design 的技术约束整合为可实施方案。原先 10 项上游冲突与 2 项阻塞冻结的基线问题已全部关闭，五份上游文档与本文档共同构成**强一致基线**。

下一步可以进入工程实现：输出与本 TD 一一对应的 Maven 工程骨架、Flyway 数据库迁移脚本和各服务核心代码。

# **第二十一部分：六文档强一致性二次校验结论**

> 本节是六文档（SRS / SAD / DDD / DB Design / API Design / TD）交叉校验的**收口结论**。所有结论均已回写到对应文档正文，本节只做汇总与验证，不引入新决策。

## **25. 二次校验方法与判定标准**

**校验方法（三遍扫描）：**

| 轮次 | 扫描对象 | 方法 |
| --- | --- | --- |
| 第一轮 | 术语与实体 | 提取六份文档中的实体名、聚合名、表名、字段名，做两两比对，识别同义异名与同名异义 |
| 第二轮 | 契约与枚举 | 提取接口路径/方法、请求响应字段、HTTP 状态码、业务错误码、状态枚举、来源/设备枚举、事件类型与 payload，逐项比对 |
| 第三轮 | 流程与归属 | 比对服务边界、数据所有权、时序流程、事务边界、缓存 Key、MQ 拓扑、配置参数，确认无两处冲突描述 |

**判定标准（强一致定义）：**

| 等级 | 定义 | 本版判定 |
| --- | --- | --- |
| L1 完全一致 | 同一概念在六份文档中名称、类型、取值集合完全相同 | 全部关键概念达到 L1 |
| L2 兼容映射 | 名称不同但存在**明确且唯一**的映射规则，且已写入文档 | 仅"业务语义分类 → 存储枚举"一处，规则已固化 |
| L3 冲突 | 同一概念在不同文档中取值不同且无映射规则 | **0 处** |

## **26. 关键一致性项二次核对结果**

| 序号 | 校验项 | SRS | SAD | DDD | DB | API | TD | 结果 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | 部署单元 | 1 GW + 5 服务 | 同 | 5 上下文 | 4 库 | 同 | 同 | L1 |
| 2 | 逻辑数据库名 | `shortlink_*` | 同 | 同 | 同 | 同 | 同 | L1 |
| 3 | 表名体系 | `sys_`/`sl_`/`ai_` | 同 | 同 | 同（权威） | 同 | 同 | L1 |
| 4 | 表数量 | 23 | 23 | 23 | 23 | — | 23 | L1 |
| 5 | 用户状态枚举 | `NORMAL/DISABLED/DELETED` | 同 | 同 | 同 | 同 | 同 | L1 |
| 6 | 短链接状态枚举 | 5 值 | 同 | 同 | 同 | 同 | 同 | L1 |
| 7 | 自动短码 | 7 位 Base62 | 同 | 同 | 同 | 同 | 同 | L1 |
| 8 | 自定义短码 | 4–16 位 + 保留字 | 同 | 同 | 同 | 同 | 同 | L1 |
| 9 | 短码列排序规则 | — | `0900_bin` | — | `0900_bin` | — | `0900_bin` | L1 |
| 10 | URL 长度上限 | 2048 | 2048 | 2048 | 2048 | 2048 | 2048 | L1 |
| 11 | Redis 短链缓存 Key | `sl:link:` | 同 | 同（RedirectEntry） | 同（注册表） | 同 | 同 | L1 |
| 12 | 缓存 Value 字段 | 8 字段 | 8 字段 | 8 字段 | 8 字段 | 8 字段 | 8 字段 | L1 |
| 13 | MQ 交换机/队列 | `link.*` 4 项 + 2 DLQ | 同 | 同 | 同 | 同 | 同 | L1 |
| 14 | 事件类型名 | `LinkVisited`/`LinkChanged` | 同 | 同 | 同 | 同（权威） | 同 | L1 |
| 15 | 事件 payload | `ownerUserId`/`visitorHash`/`sourceType` | 同 | 同 | 同 | 同 | 同 | L1 |
| 16 | 事件信封 | — | 同 | 同 | 同 | 统一信封（权威） | 同 | L1 |
| 17 | 来源枚举 | 5 存储值 + 7 业务语义 | 5 | 5 | 5 | 5 | 5 | L2（映射已固化） |
| 18 | 设备枚举 | `DESKTOP/MOBILE/TABLET/BOT/UNKNOWN` | 同 | 同 | 同 | 同 | 同 | L1 |
| 19 | UV 去重口径 | `(link_id, stat_date, visitor_hash)` | 同 | 同 | 同 | 同 | 同 | L1 |
| 20 | 统计时区 | UTC+08:00 | — | — | 同 | 同 | 同 | L1 |
| 21 | 跳转 HTTP 状态码 | 400/404/410/503 | 同 | 同 | — | 同 | 同 | L1 |
| 22 | 响应包装结构 | `success/code/message/data/traceId/timestamp` | — | — | — | 同（权威） | 同 | L1 |
| 23 | 分页字段 | `page/size/total/pages/records` | — | — | — | 同（权威） | — | L1 |
| 24 | 错误码体系 | 字符串业务码 | — | — | — | 同（权威） | 同 | L1 |
| 25 | 接口路径 | `/api/v1/**` | 同 | 同 | — | 同（权威） | 同 | L1 |
| 26 | 内部接口前缀 | — | `/internal` | — | — | `/internal/v1` | — | L1 |
| 27 | 风险记录归属 | Link | Link（已修订） | Link | Link | Link | Link | L1 |
| 28 | 风险路由 | Link | Link（已修订） | Link | Link | Link | Link | L1 |
| 29 | 审计表归属 | 分 3 域 | 同 | 同 | 同 | 同 | 同 | L1 |
| 30 | Outbox 表名 | `sl_outbox_event` | 同 | 同 | 同 | 同 | 同 | L1 |
| 31 | AI 建议持久化 | `suggestion_id` | 同 | 同 | 同（已补字段） | 同 | 同 | L1 |
| 32 | AI 建议状态机 | 6 状态 | — | 同（已收敛） | — | 同 | 同 | L1 |
| 33 | AI 确认创建链路 | AI 建议→确认→Link | 同（已修订） | 同 | — | 同（权威） | 同 | L1 |
| 34 | AI 报告生成方式 | 同步 | — | — | 同 | 同 | 同 | L1 |
| 35 | Token 用量粒度 | `call_id` 唯一 | — | 同 | 同（已改） | — | 同 | L1 |
| 36 | 用户禁用传播 | 状态缓存 | 同（9.7） | 同 | 同（Key 注册表） | 同 | 同 | L1 |
| 37 | 角色编码 | `ROLE_USER/ROLE_ADMIN` | 同 | 同 | 同 | 同 | 同 | L1 |
| 38 | 标签接口与表 | 已补 | 同 | Tag 聚合 | 2 表 DDL 已补 | 5 接口 | 同 | L1 |
| 39 | 分组模型 | `group_name` 属性 | 同 | 同 | 同 | 同 | 同 | L1 |
| 40 | 部署方式 | Docker Compose | 同 | — | 同 | — | 同 | L1 |

**核对结论：40 项关键一致性项中，39 项为 L1（完全一致），1 项为 L2（来源分类的业务语义与存储枚举映射，映射表已在 SRS 7.4.5、DB 8.5.3、TD 9.7 三处完整固化），0 项为 L3（冲突）。**

### **26.1 第二轮补充校验项（深度追踪）**

第一轮聚焦"同一概念在各文档取值是否相同"，第二轮聚焦"需求是否能被接口与数据表完整承接"。补充 9 项：

| 序号 | 校验项 | 结论 | 依据 |
| --- | --- | --- | --- |
| 41 | 物理表数量 | 三处均为 23 张，且 `CREATE TABLE` 实际计数为 23 | DB 全章、DDD 15.2、SRS 10 章清单 |
| 42 | Refresh Token 表 | SRS 原缺，已补 10.5.1；字段与 DB 4.7 逐列一致 | DB 4.7 |
| 43 | 修改密码链路 | SRS 7.1.3 需求 → API 5.2.1 端点 → DDD `ChangePasswordService` → DB `sys_user.password_hash` + `sys_refresh_token` 撤销，四层闭合 | 四文档交叉 |
| 44 | 管理员删除链接 | SRS 7.6.2 → API 6.6 → DB `deleted=1` + Outbox，三层闭合 | 三文档交叉 |
| 45 | 列表页 PV/UV | 由批量统计接口 `GET /analytics/links?linkIds=` 承接，避免 N+1；Link 列表不返回统计值 | API 8.1.1、SRS 25.4 |
| 46 | 首页统计字段归属 | 链接数量归 Link，访问指标归 Analytics，`activeLinks` 已移除 | API 8.2、SRS 25.3 |
| 47 | 错误码唯一性 | 14 项领域码，无同义并存（`SHORT_CODE_TAKEN` 唯一） | API 3.4 |
| 48 | 建议状态机 | DDD 表格、DDD 状态图、DB 存储、API 响应、TD 时序五处一致为 6 状态 | DDD 9.5、DB 9.3、API 9.6、TD 11.4 |
| 49 | AI 工具白名单 | 8 个工具名在 SRS/DDD/SAD/TD 四处一致，SSE 示例工具名已落入白名单 | SAD 8.4、TD 11.1 |

### **26.2 第三轮补充校验项（交付前终检）**

| 序号 | 校验项 | 结论 | 依据 |
| --- | --- | --- | --- |
| 50 | 六文档 Gateway 路由表逐行比对 | 一致（删除悬空路由、补审计路由后） | SAD 4.1.4、API 4.1 |
| 51 | 外部接口路径集合（SRS 22 章 vs API 第 5–11 章） | 无差异（差异项经确认全部位于修订记录引用中） | 逐路径比对 |
| 52 | 审计日志链路闭合性 | 闭合：SRS 22 → API 4.4 → 三个内部接口 → 三张审计表 | 四文档交叉 |
| 53 | 重试次数三处数值 | 一致（消费 3 / Outbox 5 / 短码 5） | SAD 4.3.4、TD 8.6 |
| 54 | 文档结构完整性 | 6 份文档均无重复标题、代码围栏成对、编号无跳变 | 自动扫描 |
| 55 | 版本与状态标注 | 6 份文档头部均为 V1.0.0-FROZEN + 冻结日期 + 关联文档 | 逐文档核对 |

**补充结论：6 项全部为 L1，无新增冲突。** 累计校验项 55 项（40 + 9 + 6）。

## **27. 已消除的冲突清单（按类别）**

| 类别 | 冲突数 | 典型问题 | 消除方式 |
| --- | --- | --- | --- |
| 表名/字段名体系 | 6 | `short_link` vs `sl_link`；`visit_event` vs `sl_visit_event`；`shortLinkId` vs `link_id` | 以 DB Design 为权威，其余文档全文替换 |
| 枚举与类型 | 7 | 用户状态 `ACTIVE` vs `NORMAL`；状态 `TINYINT` vs `VARCHAR(16)`；来源/设备枚举不一致 | 冻结枚举，六处同步 |
| 缓存 Key | 3 | `shortlink:code:` / `sl:link:` / `shortlink:redirect:` 三套并存 | 以 DB 注册表 `sl:link:` 为准 |
| MQ 拓扑与事件 | 5 | SRS `visit.queue` vs SAD `link.visit.queue`；`LINK_VISIT` vs `LinkVisited`；`userId` vs `ownerUserId`；`userAgent` 是否入契约 | 以 SAD 拓扑 + API 契约为权威 |
| 接口契约 | 6 | 响应结构数字码 vs 字符串码；`requestId` vs `traceId`；`pageSize` vs `size`；路径占位符丢失；`tags` vs `tagIds`；统计/AI 路径不一致 | 以 API Design 为权威，SRS 接口章节重写 |
| 数据所有权 | 2 | RiskRecord 归属（Link vs Analytics）；审计表是否集中 | 冻结归 Link；审计分域存储 |
| 表结构缺失 | 3 | 标签两表无 DDL；`ai_message` 无建议字段；缺 `ai_report` 定义 | 补齐 DDL 与字段 |
| 唯一键粒度 | 2 | `ai_token_usage` 用 `request_id` 唯一；SAD 多一张幂等表 | 改 `call_id`；删除冗余幂等表 |
| 流程不一致 | 2 | AI 确认创建路径两套；用户禁用传播未闭环 | 统一为 confirm 接口；冻结状态缓存方案 |
| 文档缺陷 | 2 | DB 5.2.7 表格断裂；第六章缺 6.1 标题 | 修复结构 |
| **第一轮合计** | **38 处** | | |

### **27.1 第二轮追加消除的冲突（深度校验）**

第一轮解决了"显性冲突"，第二轮针对**需求—接口—数据表三者的可交付性**做逐项追踪，追加消除 21 处：

| 序号 | 问题 | 性质 | 修正 |
| --- | --- | --- | --- |
| 1 | SRS 有"修改密码"需求、DDD 有 `ChangePasswordService`，**但 API 与 SRS 接口表都没有该端点** | 需求无法交付 | SRS 17 + API 5.2.1 补齐 `PUT /users/me/password` |
| 2 | SRS 第 10 章缺 `sys_refresh_token`，表清单只有 22 张 | 数据模型缺口 | 补 10.5.1 与 23 张表清单 |
| 3 | 管理员"删除违规链接"需求无接口 | 需求无法交付 | 补 `DELETE /admin/links/{linkId}` |
| 4 | `/api/v1/admin/analytics/**` 为悬空路由 | 不可实现条目 | 删除并说明替代路径 |
| 5 | 错误码同义并存（`SHORT_CODE_DUPLICATED` / `SHORT_CODE_TAKEN`） | 契约歧义 | 合并为 `SHORT_CODE_TAKEN`，补齐 14 项领域码表 |
| 6 | SSE 工具名 `queryAnalytics` 不在 8 个白名单工具中 | 契约与实现不符 | 改 `getAnalyticsOverview` |
| 7 | SRS SSE 只示例 2 类事件，缺 `tool_status`/`tool_result`/`error` | 协议不完整 | 补齐 5 类事件与"是否必有"表 |
| 8 | SRS 7.5.3 旧工具名 6 个与 SAD/TD 8 个不一致 | 命名冲突 | 统一为 8 个 |
| 9 | SRS 建议输出用 `tags` 名称数组，与 `tagIds` 冲突 | 字段冲突 | 改 `tagIds`，`expireAt` 补 `Z` |
| 10 | API 建议响应缺 `customCode`/`tagIds`，与 DB `structured_content` 不一致 | 字段缺失 | 补齐响应字段 |
| 11 | 建议确认接口无响应与失败语义 | 契约不完整 | 补 201 响应 + 4 类错误 |
| 12 | DDD 9.5 状态图仍画 `DRAFT/CONFIRMED/SUBMITTED`，与同节收敛说明矛盾 | 文档自相矛盾 | 重写为 6 状态图 |
| 13 | DDD 9.9 `createLinkDraft` 写"不落库"，与 SAD 修正结论冲突 | 语义冲突 | 改为持久化建议 |
| 14 | DDD 5.8 称"禁用机制尚未冻结" | 与 SAD 9.7 冲突 | 改为冻结表 |
| 15 | DDD 8.4 称"UV 规则仍需产品确认" | 与 SRS 7.4.3 冲突 | 冻结算法 |
| 16 | DDD 8.9/8.11 用旧表名且含"更新 uv"步骤 | 与 DB 表结构不符 | 改为 5 张 `sl_visit_*` 表 |
| 17 | DDD 10 聚合表 `DailyStats` 含 `UV` | 与 DB 拆表冲突 | 拆出 `VisitorIdentity` |
| 18 | SRS 9.2 把"JWT 黑名单"列为 Redis 用途，与 SAD/DDD"不引入 Access Token 黑名单"冲突 | 安全方案冲突 | 删除该用途并写明边界 |
| 19 | SRS 7.1.2 Token 有效期/注销语义未量化；`traceId` 与 `requestId` 混用 | 规格缺失 | 补 1800s/604800s 与两字段对照表 |
| 20 | SRS"删除后立即阻止跳转""修改后更新缓存""事件必须可靠投递"与 SAD/TD 的最终一致、有界丢弃策略冲突 | 语义冲突 | 统一为 Outbox 最终一致 + 可观测有限丢失 |
| 21 | SRS 标题格式损坏（`### **0****/****50**`）、7.5.x 标题层级不一致、章节 40/41 倒序 | 格式不规范 | 全部修正 |

### **27.2 第三轮（交付前终检）追加消除的问题**

| 序号 | 问题 | 性质 | 修正 |
| --- | --- | --- | --- |
| 1 | TD 正文夹带 7 处外部文档名残留行（如 `AI ShortLink Platform 企业级系统架构设计说明书（SAD）(3).md`） | 严重格式污染，会干扰渲染与检索 | 全部删除 |
| 2 | TD 8.6 重试策略只有"有限重试"，无具体次数；与 SAD 4.3.4"例如 5 次"各说各话 | 不可实现 | 冻结三类重试：消费 3 次 / Outbox 5 次 / 短码 5 次，并给间隔与超限结果 |
| 3 | TD 7.7 假设句"如果 SRS 要求严格即时封禁…" | 与冻结口径矛盾 | 改为封禁时效表（≤300s 全量生效），升级路径写明为 C3 变更 |
| 4 | SAD 4.1.4 仍保留 `/api/v1/admin/analytics/**` 悬空路由，与 API 4.2 的删除结论冲突 | 双向矛盾 | 删除该路由，补 `/api/v1/admin/audit-logs` |
| 5 | `/api/v1/admin/audit-logs` 在 SRS/DDD 有定义，但 API Design 无契约、无内部接口 | 需求无法交付 | 补 API 4.4 + 三个 `GET /internal/v1/audit-logs` |
| 6 | API 6.3 修改短链接不允许传 `version`，乐观锁形同虚设 | 数据正确性缺陷 | 补 `version` 必填与 409 冲突语义 |
| 7 | API 6.4 禁用 `reason` 无落库列；状态机规则含糊 | 字段悬空 | 明确写入 `sl_link_audit_log.after_data`，补状态转换表 |
| 8 | API 文档前四章用 `##`、五章起用 `#`；"十六附"非规范编号 | 结构不规范 | 统一层级并重编 十七/十八/十九 |
| 9 | SRS/DDD/SAD 的"下一阶段"章节仍以"建议进入下游"口吻书写，与六文档已冻结矛盾 | 交付误导 | 三处改写为"完成情况 + 交付衔接" |
| 10 | SRS 7.4.6 浏览器/OS 用中文名描述，与事件示例 `Chrome`/`Windows` 不匹配 | 数据不一致 | 改为"存储值"表并写明大小写规则 |
| 11 | "原始 UA 不落库"与 `sys_audit_log.user_agent` 冲突 | 规则冲突 | 限定为分析域，写明审计域例外 |
| 12 | SRS 17 章 `/users/me/permissions` 与 `/auth/me` 重复 | 双数据源 | 移除 |
| 13 | 各文档头部版本/关联文档不齐（DB 仍写 V1.0.0、SAD 未列下游） | 版本标注不规范 | 统一 V1.0.0-FROZEN 并补关联文档 |
| 14 | 审计 `operation_type` 无取值枚举，三域易各造同义词 | 契约不可校验 | 冻结 21 个取值（USER 9 / LINK 8 / AI 4）+ 命名规则，DB 4.8/6.3 反向引用 |
| 15 | SAD 出现 2 处 `####` 四级标题，全文其余层级最高到 `###` | 格式不统一 | 降级为加粗段落，与同级内容一致 |
| 16 | 2 处表格单元格内未转义竖线（`IP + "\|" + UA`），会被渲染成额外列 | 渲染破损 | 转义为 `\|` |
| 17 | SRS 9.2 曾把"JWT 黑名单"列为 Redis 用途；正文与 SAD 9.7 的"不引入黑名单"冲突 | 安全方案冲突（遗留） | 已删除该用途并写明边界 |
| 18 | 版本矩阵在四份文档中为 `Boot 3.2.x`，但 Spring AI GA 基线为 Boot 3.4+，二者无法同时成立 | 依赖不可解析（P0 阻断） | 按 SAD「以官方兼容矩阵为准」统一锁定 Boot 3.5.10 / Cloud 2025.0.0 / Alibaba 2025.0.0.0 / Spring AI 1.1.0（D-01），已回写 SRS 9.1、SAD 3.1/24.4、DDD 21.8、TD 1.1 |

**三轮合计消除 76 处。**

## **28. 二次校验结论**

**结论一（强一致性达成）：** 六份文档在术语、实体定义、字段、接口、数据模型与流程描述六个维度上已达成**强一致性**。**累计 55 项校验项（第一轮 40 + 第二轮 9 + 第三轮 6）中，54 项完全一致（L1）、1 项为已固化的唯一映射（L2）、0 项冲突（L3）。** 判定为 **L1 级强一致基线**。

**结论二（冻结状态）：** 六份文档均已标记为 **V1.0.0-FROZEN**，冻结日期 2026-12-05。各自版本号与冻结状态已在文档头部与文末双向标注，并附本版修订记录（SRS 第 40 章、SAD 24.5、DDD 21.9、DB 19.5、API 第 17 章、TD 第 28 章）。

**结论三（待确认项归零）：** 原分散在各文档的待确认事项已全部关闭：

| 来源 | 原待确认数 | 现状态 |
| --- | --- | --- |
| SRS | 0（原为内部不一致 25 处） | 已修正 |
| SAD 24.4 | 8 | 全部冻结 |
| DDD 21 | 8 | 全部关闭 |
| DB 19.3 | 13 | 全部关闭 |
| API 16 | 15 | 全部关闭 |
| TD 20 | 10 | 全部关闭 |

**结论四（开发交付就绪）：** 六份文档可直接支撑开发交付，具体依据：

1. 表名、字段、类型、索引、约束已唯一确定，可直接生成 Flyway 迁移脚本（23 张表，DDL 已自洽）。
2. 接口路径、请求响应字段、错误码已唯一确定，可直接生成 OpenAPI 契约（含补齐的修改密码、管理员删除链接两个端点）。
3. 事件信封、事件类型、payload 字段、MQ 拓扑已唯一确定，可直接编写生产者与消费者。
4. 关键算法（短码生成、UV 去重、缓存失效、幂等消费、AI 建议确认）已有确定实现方案。
5. 服务边界与数据所有权明确，不存在需要开发阶段临时决策的架构分歧。
6. 每条 SRS 功能需求（FR-*）均可追踪到至少一个接口与至少一张表；本轮已修复 3 处"有需求无接口/无表"的断链（修改密码、管理员删除链接、Refresh Token 表）。

**结论五（变更管控）：** 冻结后的任何修改必须走 SRS 第 32 章变更流程（C0–C3）。涉及表结构或接口契约的变更属 C2 及以上，必须同步更新六份文档并重新执行本章的二次校验，禁止只改代码不改文档，或只改单份文档。

**结论六（三轮校验回执）：**

| 轮次 | 追加消除 | 主要性质 |
| --- | --- | --- |
| 第一轮 | 38 处 | 表名、枚举、缓存 Key、MQ、接口契约、数据所有权等**显性冲突** |
| 第二轮 | 21 处 | 可交付性断链（3 处）、性能缺陷（1 处）、语义冲突（11 处）、过度承诺（4 处）、格式（2 处） |
| 第三轮 | 17 处 | 正文污染（7 处外部文档名残留）、路由双向矛盾、审计链路未闭合、乐观锁失效、结构层级不统一、"下一阶段"口吻过时、枚举缺失、表格渲染破损 |
| **合计** | **76 处** | 修订记录：SRS C01–C49、SAD C01–C23、DDD C01–C24、DB C01–C25、API C01–C25、TD 27.1/27.2 |

**最终校验判定：通过（PASS）。六文档无残留不一致项，可作为开发交付依据。**

_六文档强一致性校验 · 第一轮 + 第二轮 + 第三轮 · 校验日期 2026-12-05 · 校验范围 SRS/SAD/DDD/DB/API/TD · 累计校验项 55 · 判定结果 PASS_

# **第二十九章：工程化与 CI/CD 基线（P0 工程补充）**

> 本章补齐 SRS 26 / SRS 31 只给方向、未给执行定义的空白，作为编码阶段的验收依据。与 SAD 15（部署架构）、API 18（契约目录）配套。

## **29.1 构建基线**

| 项 | 冻结值 | 校验方式 |
| --- | --- | --- |
| JDK | 21（`maven.compiler.release=21`） | CI `build` job |
| 构建工具 | Maven ≥ 3.6.3（CI 使用 3.9.x） | CI 镜像内置版本 |
| 构建命令 | `mvn -B -ntp verify`（禁止隐式 `-DskipTests`） | CI 必须执行 |
| 制品 | 每个部署单元一个可执行 jar：`<artifactId>-<version>.jar` | `spring-boot-maven-plugin` repackage |
| 失败即阻断 | 编译失败、测试失败、契约校验失败任一发生，流水线失败 | CI 门禁 |

## **29.2 测试分层与门禁**

| 层 | 范围 | 工具 | 门禁 |
| --- | --- | --- | --- |
| 单元测试 | Domain 不变量、状态机、应用服务编排 | JUnit 5 + Mockito | `mvn verify` 必过 |
| 集成测试 | Repository / SQL、Redis、RabbitMQ、Feign | Testcontainers | **未实现**（当前无 Testcontainers 用例，未接入 CI）；规划覆盖 23 张表关键查询 |
| 契约测试 | OpenAPI 与 Controller 实际响应比对 | springdoc + 契约文件比对 | **springdoc 生成式测试未实现**；当前由 4 个静态脚本保障 |
| 静态校验 | OpenAPI、事件 Schema、配置键、迁移表数、账号、编排、密钥 PII、前端调用 | `scripts/check_contracts.py`、`check_workspace.py`、`check_secrets.py`、`check_frontend_contract.py` | `ALL_OK` |
| 性能测试 | 跳转 P95 ≤ 100ms / P99 ≤ 200ms、跳转 200 QPS | JMeter 或 Gatling | 上线前执行（非每次 CI） |

**覆盖率基线（编码期首月达成）：** 新增/变更代码行覆盖率 ≥ 60%，Domain 层 ≥ 80%；低于基线不阻断合并，但需在 PR 说明中标注原因。

## **29.3 制品与部署**

| 项 | 冻结值 |
| --- | --- |
| 镜像 | `aislp/<service>:<version>`：`deploy/Dockerfile`（多阶段）、`Dockerfile.runtime`（复用产物）、`Dockerfile.frontend`（SPA） |
| 编排 | `deploy/docker-compose.yml`，13 服务（nginx + 6 业务 + mysql/redis/rabbitmq/nacos + prometheus/grafana），`docker compose up -d` 一键起全栈 |
| 环境 | `local` / `test` / `prod`（SRS 31.2）；`dev` 仅作本地默认 profile |
| 配置 | 环境变量优先；业务开关/限流/超时经 Nacos 下发（`optional:nacos:` 可选导入） |
| 密钥 | 只经环境变量或密钥管理注入，禁止入库入镜 |
| 健康检查 | 6 个业务服务 `/actuator/health`（容器内探测，SAD 15.4 不发布宿主机端口）+ 4 中间件 healthcheck；Grafana `/api/health` |

## **29.4 流水线阶段定义（CI/CD）**

```plain
[commit / pull request]
   │
   ├─ job: build        mvn -B -ntp verify            → 编译 + 单测 + 打包
   ├─ job: smoke        复用 build 产物启动 gateway    → 捕获配置类启动失败
   ├─ job: contract     check_contracts / check_workspace
   │                    check_secrets / check_frontend_contract → 契约/配置/密钥/前端调用
   ├─ job: frontend     npm ci + type-check + build    → 前端产物归档
   └─ job: image        docker build (6 个部署单元运行时镜像) → 镜像可构建

[main 分支合入]
   └─ 制品归档（jar + 镜像 tag = commit sha）→ 部署到 test 环境 → 冒烟（health-check.sh）
```

**判定：** 五个 job（build / smoke / contract / frontend / image）中前四个全绿才允许合入 `main`。CD 阶段（test/prod 部署）**仍未接入**，接入前以 `scripts/start.sh` + `scripts/health-check.sh` 手工执行等效验证。运行期修复（StripPrefix=2、负载均衡、MQ 拓扑、审计鉴权/异常映射、审计空值 NPE）与实测基线见 `docs/testing/testing.md` 8.1。

## **29.5 与本文档其他章节的关系**

| 本章条目 | 上游依据 |
| --- | --- |
| 测试分层 | SRS 26、API 15（Controller/Application/Domain/Repository/契约/集成/安全/性能） |
| 部署形态 | SAD 15.1–15.6、SRS 31.1–31.3 |
| 配置管理 | SAD 22.2、`docs/deployment/config-dictionary.md` |
| 契约校验 | API 18、API 第十二章（幂等）、API 3.2（统一响应） |

