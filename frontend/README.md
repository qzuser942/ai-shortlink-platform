# AI ShortLink Platform · 前端

Vue 3 + TypeScript + Vite 实现的控制台，覆盖 SAD 16 定义的全部页面能力。

## 1. 技术选型

| 项 | 选择 | 说明 |
| --- | --- | --- |
| 框架 | Vue 3.5（`<script setup>`） | Composition API |
| 构建 | Vite 6 | 开发态代理 `/api` 到 Gateway；vendor 分包 |
| 语言 | TypeScript 5.7 | `npm run type-check` 无错误 |
| UI 组件 | **Element Plus 2.14** + `@element-plus/icons-vue` | 表格/表单/弹窗/分页/消息提示统一用组件库，中文 locale |
| 图表 | **ECharts 6**（按需引入 LineChart） | 趋势图，ResizeObserver 自适应 |
| 路由 | vue-router 4 | history 模式，Nginx 做 SPA 回退 |
| 状态 | Pinia 2 | 仅 auth store，业务状态留在页面 |
| 请求 | axios | 统一解包 `success/code/message/data`，401 自动跳登录 |
| 主题 | Element Plus CSS 变量覆盖 | 主色 `#3b5bfd`，统一圆角与阴影 |

## 2. 目录结构

```
frontend/
├── index.html
├── vite.config.ts            # 开发代理：/api → VITE_GATEWAY_URL(默认 8080)
├── tsconfig.json
└── src/
    ├── main.ts / App.vue
    ├── router/index.ts       # `/` 产品首页；`/app/*` 控制台（登录态 + 管理员守卫）
    ├── stores/auth.ts        # Token 持久化、登录、注销、Profile
    ├── api/http.ts           # 拦截器 + 统一解包 + ApiError
    ├── api/index.ts          # 按域划分的接口（auth/link/tag/analytics/ai/admin）
    ├── types.ts              # 与 OpenAPI 对齐的 DTO
    ├── layouts/AppLayout.vue # ElContainer + ElMenu 侧边导航 + ElDropdown 用户菜单
    ├── components/TrendChart.vue # ECharts 封装（按需注册、自动 resize）
    ├── views/
    │   ├── LandingView.vue   # 产品首页（software 页型：单屏分区、真实 UI 预览）
    │   ├── LoginView.vue     # ElForm + 校验 + 图标前缀
    │   ├── RegisterView.vue  # 二次密码一致性校验
    │   ├── DashboardView.vue # ElStatistic + ECharts 趋势 + ElProgress 分布
    │   ├── LinksView.vue     # ElTable + ElDialog + ElPagination（幂等键/乐观锁）
    │   ├── AiChatView.vue    # 会话列表 + 气泡对话 + 快捷键发送
    │   ├── ReportsView.vue   # ElTable + 日期区间 + 报告详情
    │   └── AdminView.vue     # ElTabs：用户 / 角色权限 / 审计聚合
    ├── utils/date.ts
    └── styles/main.css
```

## 2.1 设计系统

| 维度 | 约定 |
| --- | --- |
| 配色 | 石墨中性色（`#12141a` / `#f6f6f7`）+ 单一青绿强调色 `#0d9488`；语义色只用于状态（成功/警示/危险），不用渐变堆叠 |
| 数据可视化 | PV `#0d9488` 实线 + 渐变面积，UV `#d97706` 虚线；网格虚线、坐标轴弱化，强调数据本身 |
| 字体 | 系统字族；标题 `-0.03em` 字距；所有指标与表格数字启用 `tabular-nums`，刷新不跳动 |
| 间距/圆角 | 卡片 12px、控件 8–10px；页面纵向 18px 栅格，内容最大宽 1440px 居中 |
| 层级 | 卡片默认 1px 边框 + 极轻阴影，hover 才提升到二级阴影并上浮 2px，避免"满屏投影" |
| 动效 | 统一 `cubic-bezier(.22,.8,.24,1)`，120/180/280ms 三档；路由淡入上移 6px；列表 `--i` 逐项 45ms 错峰；骨架屏微光 |
| 交互细节 | `⌘/Ctrl + K` 命令面板、复制按钮 hover 浮现、状态点带柔光、AI 输入"思考中"三点闪烁 |
| 可访问性 | 焦点环 3px 青绿；`prefers-reduced-motion` 下关闭全部动画 |

## 2.2 样式加载与降级约定

- **Element Plus 样式按路由异步加载**：`src/styles/element-plus.ts` 只被 `AppLayout`、`LoginView`、`RegisterView` 引用，营销首页不加载 EP 的 300KB CSS，也不受其日期组件 `:focus { outline: none }` 影响。
- **禁止假数据**：首页只呈现结构（字段名、表头、坐标轴），所有数值位为「—」，并标注「界面结构示意，登录后显示你的真实数据」。控制台所有数值来自接口，未取到时为 `null`，不填 0。
- **显式降级**：`composables/useResource.ts` 提供 `data/loading/error/degraded/stale/updatedAt/retry`；`components/StatValue.vue` 统一「—」占位；`components/DegradedBanner.vue` 用于单页部分失败；`components/ServiceBanner.vue` 由 `http.ts` 在**网络错误或 5xx** 时全局广播，提示「服务暂不可用，页面已降级」。
- **不吞错**：降级时保留 `null` 与错误原因，禁止用空列表或 0 值伪装成真实结果；401 仍由拦截器清 Token 跳登录。

## 3. 本地开发

```bash
cd frontend
npm install
npm run dev          # http://localhost:5173，/api 代理到 http://127.0.0.1（Nginx 80）
npm run type-check   # vue-tsc 严格类型检查
npm run build        # 产物 dist/
npm run preview      # 预览构建产物
```

前置：后端 Gateway 已启动（`scripts/start.sh` 或 IDE 内跑 6 个服务）。

## 4. 部署

`docker compose up -d` 会通过 `deploy/Dockerfile.frontend` 多阶段构建，产物由 Nginx 托管：

- `http://<host>/` → 前端 SPA（history 回退到 `index.html`）
- `http://<host>/api/...` → 反代 Gateway
- 跳转域名（`s.aislp.local`）仍直连 redirect-service，不经过前端

## 5. 环境变量

| 变量 | 默认 | 说明 |
| --- | --- | --- |
| `VITE_API_BASE` | `/api/v1` | 构建期注入的 API 前缀；同源部署保持默认 |
| `VITE_GATEWAY_URL` | `http://127.0.0.1` | 仅开发代理使用；IDE 内跑 Gateway 时设为 `http://127.0.0.1:8080` |

> 前端不持有任何密钥；Token 存在 `localStorage`，401 时自动清理并跳转登录。

## 6. 与后端的契约对齐

- 响应体按 API 3.2 解包；`success=false` 统一抛 `ApiError(code, message)`，页面只处理一种异常。
- 创建短链接必带 `Idempotency-Key`（每次 UUID）。
- 编辑短链接必带 `version`（来自详情接口），冲突时提示刷新。
- 管理后台的审计查询会展示 `partial` 与 `failedServices`（部分域降级）。
