<script setup lang="ts">
import { onMounted, onUnmounted } from 'vue'
import { RouterLink } from 'vue-router'
import '@/styles/landing.css'

const NAV = [
  { href: '#flow', label: '工作方式' },
  { href: '#capabilities', label: '能力边界' },
  { href: '#close', label: '开始使用' }
]

const STATS = [
  { value: '302', label: '跳转响应，不等统计' },
  { value: '300s', label: '跳转缓存 TTL' },
  { value: '10,000', label: '事件队列容量' },
  { value: 'UTC+08:00', label: '统计归集时区' },
  { value: '3', label: '审计域，可单域降级' },
  { value: '73', label: '已定义接口' }
]

function setMeta(name: string, content: string) {
  let tag = document.head.querySelector<HTMLMetaElement>(`meta[name="${name}"]`)
  if (!tag) {
    tag = document.createElement('meta')
    tag.setAttribute('name', name)
    document.head.appendChild(tag)
  }
  tag.setAttribute('content', content)
}

onMounted(async () => {
  document.title = 'AI ShortLink：短链接管理与访问分析平台'
  document.documentElement.setAttribute('data-type', 'software')
  setMeta('page-type', 'software')
  setMeta('site-kind', 'software')
  setMeta('description', '创建、跳转、统计与审计在同一条链路完成，跳转命中缓存不查库。')

  // taste-skill moment 加载器：public/ 下的文件必须用 <script type="module"> 引入，
  // 走 import() 会被 Vite 拦截（public 资源不参与模块图），并在页面上抛 overlay。
  if (!document.querySelector('script[data-moments-loader]')) {
    const tag = document.createElement('script')
    tag.type = 'module'
    tag.src = '/assets/moments/moments.js'
    tag.dataset.momentsLoader = '1'
    document.head.appendChild(tag)
  }
})

onUnmounted(() => {
  document.documentElement.removeAttribute('data-type')
})
</script>

<template>
  <div class="lp">
    <header class="nav">
      <div class="nav-inner">
        <a class="brand" href="#hero">
          <span class="brand-mark">SL</span>
          <span>AI ShortLink</span>
        </a>
        <nav class="nav-links">
          <a v-for="item in NAV" :key="item.href" :href="item.href">{{ item.label }}</a>
        </nav>
        <div class="nav-actions">
          <RouterLink class="btn btn-ghost" to="/login">登录</RouterLink>
          <RouterLink class="btn btn-solid" to="/app/dashboard">进入控制台</RouterLink>
        </div>
      </div>
    </header>

    <main>
      <!-- 屏幕 1：hero（左文案 / 右产品界面） -->
      <section class="section" id="hero" data-enter>
        <div class="wrap hero" data-enter>
          <div class="hero-text rise">
            <p class="eyebrow">短链接基础设施</p>
            <h1 class="h1">把每一次点击，记成一笔可查的账</h1>
            <p class="lead">
              创建、302 跳转、访问统计与操作审计在同一条链路完成。跳转命中缓存时不查数据库，
              统计按 UTC+08:00 自然日归集，单个统计域故障不会拖垮整页数据。
            </p>
            <div class="actions">
              <RouterLink class="btn btn-solid" to="/register">免费开始</RouterLink>
              <a class="btn btn-ghost" href="#flow">看它怎么工作</a>
            </div>
            <p class="fact">
              <b>302</b> 跳转 <span class="sep" /> <b>300s</b> 缓存 <span class="sep" />
              <b>6</b> 个服务 <span class="sep" /> <b>73</b> 个接口
            </p>
          </div>

          <div class="hero-layer" data-ui aria-hidden="true">
          <div class="app rise" aria-label="控制台界面结构">
            <div class="app-bar">
              <i /><i /><i />
              <span>link.aislp.local / 数据总览</span>
            </div>
            <div class="app-body">
              <aside class="app-side">
                <p>工作台</p>
                <div class="app-nav on"><i />数据总览</div>
                <div class="app-nav"><i />短链接</div>
                <div class="app-nav"><i />AI 助手</div>
                <p style="margin-top: 12px">治理</p>
                <div class="app-nav"><i />审计日志</div>
              </aside>
              <div class="app-main">
                <div class="kpis">
                  <div class="kpi"><span>PV</span><strong class="dash">—</strong></div>
                  <div class="kpi"><span>UV</span><strong class="dash">—</strong></div>
                  <div class="kpi"><span>活跃链接</span><strong class="dash">—</strong></div>
                  <div class="kpi"><span>平均 PV</span><strong class="dash">—</strong></div>
                </div>
                <div class="app-chart">
                  <span>近 7 天</span>
                  <svg viewBox="0 0 420 62" preserveAspectRatio="none" role="img" aria-label="趋势图坐标轴">
                    <line x1="0" y1="52" x2="420" y2="52" stroke="#e2e3e9" stroke-width="1" />
                    <line x1="0" y1="30" x2="420" y2="30" stroke="#f0f1f4" stroke-width="1" stroke-dasharray="3 4" />
                    <line x1="0" y1="8" x2="420" y2="8" stroke="#f0f1f4" stroke-width="1" stroke-dasharray="3 4" />
                  </svg>
                </div>
                <div class="app-table">
                  <div class="app-tr head"><span>短码</span><span>目标地址</span><span>状态</span><span>PV</span></div>
                  <div class="app-tr"><b class="dash">—</b><span>目标地址字段</span><em>—</em><span class="dash">—</span></div>
                  <div class="app-tr"><b class="dash">—</b><span>目标地址字段</span><em>—</em><span class="dash">—</span></div>
                </div>
              </div>
            </div>
          </div>
          </div>
        </div>
      </section>

      <!-- 屏幕 2：工作方式（左步骤 / 右队列） -->
      <section class="section section-tint" id="flow">
        <div class="wrap split">
          <div class="col-text">
            <p class="eyebrow">工作方式</p>
            <h2 class="h2">一次点击，三步落账</h2>
            <p class="sub">跳转与统计是两条路径：访问者先拿到 302，统计在后台异步完成。</p>

            <ol class="steps">
              <li class="step">
                <span class="step-num">01</span>
                <div>
                  <h3>缓存命中直接返回</h3>
                  <p>短码在 Redis 命中即 302，未命中才回源 Link 服务；TTL 300s 并带 0–30s 抖动，避免同一秒集体失效。</p>
                  <code>GET /{code} → 302</code>
                </div>
              </li>
              <li class="step">
                <span class="step-num">02</span>
                <div>
                  <h3>访问事件异步入队</h3>
                  <p>跳转线程把事件放进容量 10,000 的有界队列，由固定线程投递 MQ；队列满则丢弃并计数，绝不阻塞 302。</p>
                  <code>link.visit</code>
                </div>
              </li>
              <li class="step">
                <span class="step-num">03</span>
                <div>
                  <h3>按自然日去重</h3>
                  <p>消费端以 eventId 幂等写明细，累加 PV 并按 visitorHash 去重 UV，跨日重新计数，时区固定 UTC+08:00。</p>
                  <code>stat_date</code>
                </div>
              </li>
            </ol>
          </div>

          <div class="col-visual">
            <div class="panel" data-ui aria-label="事件队列结构">
              <div class="panel-head">
                <strong>事件队列</strong>
                <span>consumer group · analytics</span>
                <span class="spacer" />
                <span>depth — / 10,000</span>
              </div>
              <div class="panel-rows">
                <div class="panel-row"><b class="dash">—</b><span>link.visit · 302</span><span class="tag">consumed</span></div>
                <div class="panel-row"><b class="dash">—</b><span>link.visit · 302</span><span class="tag">consumed</span></div>
                <div class="panel-row"><b class="dash">—</b><span>link.visit · 410</span><span class="tag amber">retry</span></div>
                <div class="panel-row"><b class="dash">—</b><span>link.visit · 302</span><span class="tag">consumed</span></div>
              </div>
              <div class="lanes" aria-label="请求链路结构">
                <svg viewBox="0 0 520 104" preserveAspectRatio="none" role="img" aria-label="请求链路：浏览器 → Gateway → Redis → Analytics">
                  <g stroke="#e0e2e8" stroke-width="1.3" fill="none">
                    <path d="M20 56 H120" />
                    <path d="M170 56 H270" />
                    <path d="M320 56 H420" />
                    <path d="M500 56 H520" />
                  </g>
                  <g fill="#0d9488">
                    <circle cx="30" cy="56" r="4" />
                    <circle cx="130" cy="56" r="4" />
                    <circle cx="280" cy="56" r="4" />
                    <circle cx="430" cy="56" r="4" opacity="0.45" />
                  </g>
                  <g font-size="10" fill="#4b5262" font-family="inherit">
                    <text x="20" y="82">浏览器</text>
                    <text x="120" y="82">Gateway</text>
                    <text x="270" y="82">Redis</text>
                    <text x="420" y="82">Analytics</text>
                  </g>
                </svg>
              </div>
            </div>
          </div>
        </div>
      </section>

      <!-- 屏幕 3：能力边界（左说明 / 右审计） -->
      <section class="section" id="capabilities">
        <div class="wrap split">
          <div class="col-text">
            <p class="eyebrow">能力边界</p>
            <h2 class="h2">四个不能省的地方</h2>
            <p class="sub">它们决定了数据能不能被信任，也决定了出问题时能不能解释清楚。</p>

            <div class="features">
              <div class="feature">
                <h3>创建请求可重放</h3>
                <p>带 <code>Idempotency-Key</code> 的创建请求，24 小时内重复提交返回同一个短码，网络重试不会产生重复链接。</p>
              </div>
              <div class="feature">
                <h3>并发编辑有版本号</h3>
                <p>更新必须带 <code>version</code>，落后版本返回 409 而不是静默覆盖，两个人的修改不会互相吃掉。</p>
              </div>
              <div class="feature">
                <h3>AI 只做建议</h3>
                <p>模型生成标题与建链建议，写入必须由用户确认；未配置模型时相关接口返回 503，其余功能照常。</p>
              </div>
              <div class="feature">
                <h3>单域故障可降级</h3>
                <p>统计、AI、短链独立部署；某域不可用时其余功能照常，网关按域返回 503 而不是整站不可用。</p>
              </div>
            </div>
          </div>

          <div class="col-visual">
            <div class="panel" data-ui aria-label="审计日志结构">
              <div class="panel-head">
                <strong>审计日志</strong>
                <span>三域聚合 · 归并排序</span>
                <span class="spacer" />
                <span>partial —</span>
              </div>
              <div class="panel-rows">
                <div class="panel-row"><b>LINK</b><span>LINK_DISABLE · 短码字段</span><span class="tag">success</span></div>
                <div class="panel-row"><b>USER</b><span>USER_LOGIN · 操作人字段</span><span class="tag">success</span></div>
                <div class="panel-row"><b>AI</b><span>AI_SUGGEST · pending confirm</span><span class="tag amber">review</span></div>
                <div class="panel-row"><b>LINK</b><span>LINK_CREATE · 短码字段</span><span class="tag">success</span></div>
                <div class="panel-row"><b>USER</b><span>USER_LOGOUT · 操作人字段</span><span class="tag">success</span></div>
              </div>
              <div class="panel-foot">任一域不可用时返回已取到的部分，并标注 partial 与 failedServices</div>
            </div>
          </div>
        </div>
      </section>

      <!-- 屏幕 4：主张（kit moment） -->
      <section class="section note" data-moment="word-highlight">
        <div class="wrap">
          <p class="mo-wh__text">
            短链接 不只是 一次 跳转， 它 是 一条 可 复核 的 记录： 谁 点 了、 何时 点 的、 落到 哪里， 都 留在 同 一条 链路 里。
          </p>
          <div class="note-lanes" data-ui aria-hidden="true">
            <svg viewBox="0 0 520 84" preserveAspectRatio="none">
              <g stroke="#e0e2e8" stroke-width="1.3" fill="none">
                <path d="M10 42 H130" />
                <path d="M180 42 H300" />
                <path d="M350 42 H500" />
              </g>
              <g fill="#0d9488">
                <circle cx="20" cy="42" r="4" />
                <circle cx="140" cy="42" r="4" />
                <circle cx="310" cy="42" r="4" />
                <circle cx="500" cy="42" r="4" opacity="0.45" />
              </g>
            </svg>
          </div>

          <div class="note-rows">
            <div class="note-row"><b>WHO</b><span>点击来自哪个访客（visitorHash 去重，不存明文 IP）</span></div>
            <div class="note-row"><b>WHEN</b><span>按 UTC+08:00 自然日归集，跨日重新计数</span></div>
            <div class="note-row"><b>WHERE</b><span>落到哪个目标地址，302 与 410 分别记账</span></div>
          </div>
        </div>
      </section>
    </main>

    <!-- 屏幕 5：收尾 + 页脚 -->
    <footer class="closing" id="close">
      <div class="wrap">
        <div class="closing-grid">
          <div>
            <p class="eyebrow">开始使用</p>
            <h2 class="h2">先用一条链接跑通整条链路</h2>
            <p class="lead">
              注册后即可创建短链、查看跳转与统计；需要治理能力时，把账号加入 ROLE_ADMIN 就能看到审计与用户管理。
            </p>
            <div class="actions">
              <RouterLink class="btn btn-solid" to="/register">创建账号</RouterLink>
              <RouterLink class="btn btn-ghost" to="/login">已有账号，登录</RouterLink>
            </div>
          </div>

          <div class="stats">
            <div v-for="item in STATS" :key="item.label" class="stat">
              <strong>{{ item.value }}</strong>
              <span>{{ item.label }}</span>
            </div>
          </div>

          <div class="close-list">
            <div class="close-row"><b>01</b><span>注册账号，自动分配 ROLE_USER</span><span class="muted">已开放</span></div>
            <div class="close-row"><b>02</b><span>新建短链，获取 7 位短码</span><span class="muted">已开放</span></div>
            <div class="close-row"><b>03</b><span>打开短链，查看跳转与统计</span><span class="muted">含审计</span></div>
          </div>
        </div>

        <div class="closing-foot">
          <span>© 2026 AI ShortLink · 演示环境，数据每日重置</span>
          <nav class="foot-links">
            <a href="mailto:hello@aislp.example">联系</a>
            <RouterLink to="/login">登录</RouterLink>
            <a href="#hero">回到顶部</a>
          </nav>
        </div>
      </div>
    </footer>
  </div>
</template>
