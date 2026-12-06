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
  { value: '73', label: '已定义接口' },
  { value: '23', label: '数据表，四库隔离' },
  { value: '6', label: '独立部署单元' }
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

onMounted(() => {
  document.title = 'AI ShortLink：短链接管理与访问分析平台'
  document.documentElement.setAttribute('data-type', 'software')
  setMeta('page-type', 'software')
  setMeta('site-kind', 'software')
  setMeta('description', '创建、跳转、统计与审计在同一条链路完成，跳转命中缓存不查库。')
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
      <!-- 屏幕 1：hero -->
      <section class="section" id="hero">
        <div class="wrap hero">
          <div class="hero-text">
            <p class="eyebrow rise">短链接基础设施</p>
            <h1 class="h1 rise">把每一次点击，记成一笔可查的账</h1>
            <p class="lead rise">
              短链接创建、302 跳转、访问统计与操作审计由一个平台完成。跳转命中缓存时不查数据库，
              统计按 UTC+08:00 自然日归集，单个统计域故障不会拖垮整页数据。
            </p>
            <div class="actions rise">
              <RouterLink class="btn btn-solid" to="/register">免费开始</RouterLink>
              <a class="btn btn-ghost" href="#flow">看它怎么工作</a>
            </div>
            <p class="fact rise">
              <b>302</b> 跳转 <span class="sep" /> <b>300s</b> 缓存 <span class="sep" />
              <b>6</b> 个服务 <span class="sep" /> <b>73</b> 个接口
            </p>
          </div>

          <div class="app rise" aria-label="控制台界面预览">
            <div class="app-bar">
              <i /><i /><i />
              <span>app.aislp.local / 数据总览</span>
            </div>
            <div class="app-body">
              <aside class="app-side">
                <p>工作台</p>
                <div class="app-nav on"><i />数据总览</div>
                <div class="app-nav"><i />短链接</div>
                <div class="app-nav"><i />AI 助手</div>
                <p style="margin-top: 14px">治理</p>
                <div class="app-nav"><i />审计日志</div>
              </aside>
              <div class="app-main">
                <div class="kpis">
                  <div class="kpi"><span>PV</span><strong>12,480</strong></div>
                  <div class="kpi"><span>UV</span><strong>3,912</strong></div>
                  <div class="kpi"><span>活跃链接</span><strong>42</strong></div>
                </div>
                <div class="app-chart">
                  <span>近 7 天</span>
                  <svg viewBox="0 0 320 88" preserveAspectRatio="none" role="img" aria-label="访问趋势">
                    <path
                      d="M0,68 C40,60 60,72 90,52 C120,32 150,56 180,38 C210,20 240,44 270,24 C290,10 305,16 320,8"
                      fill="none" stroke="#0d9488" stroke-width="2.2" stroke-linecap="round"
                    />
                    <path
                      d="M0,68 C40,60 60,72 90,52 C120,32 150,56 180,38 C210,20 240,44 270,24 C290,10 305,16 320,8 L320,88 L0,88 Z"
                      fill="rgba(13,148,136,0.10)"
                    />
                    <path
                      d="M0,80 C50,76 70,82 100,70 C130,58 160,72 190,60 C220,48 250,64 280,52 C300,44 312,48 320,44"
                      fill="none" stroke="#b45309" stroke-width="1.6" stroke-dasharray="4 4"
                    />
                  </svg>
                </div>
                <div class="app-rows">
                  <div class="app-row"><b>aB3xY9z</b> example.com/docs <em>ACTIVE</em></div>
                  <div class="app-row"><b>k7mQ2pL</b> example.com/launch <em>ACTIVE</em></div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </section>

      <!-- 屏幕 2：三步链路 -->
      <section class="section section-tint" id="flow">
        <div class="wrap">
          <p class="eyebrow">工作方式</p>
          <h2 class="h2">一次点击，三步落账</h2>
          <p class="sub">
            跳转与统计是两条路径：访问者先拿到 302，统计在后台异步完成，互不等待。
          </p>

          <div class="flow">
            <span class="pulse" aria-hidden="true" />
            <article class="step">
              <span class="step-idx">01 / 跳转</span>
              <h3>缓存命中直接返回</h3>
              <p>短码在 Redis 命中即返回 302，未命中才回源 Link 服务；TTL 300s 并带 0–30s 抖动，避免同一秒集体失效。</p>
              <code>GET /{code} → 302</code>
            </article>
            <article class="step">
              <span class="step-idx">02 / 投递</span>
              <h3>访问事件异步入队</h3>
              <p>跳转线程只把事件放进有界队列（容量 10,000），由固定线程投递到 MQ；队列满则丢弃并计数，绝不阻塞 302。</p>
              <code>link.visit</code>
            </article>
            <article class="step">
              <span class="step-idx">03 / 归集</span>
              <h3>按自然日去重</h3>
              <p>消费端以 eventId 幂等写明细，再累加 PV、按 visitorHash 去重 UV，跨日重新计数，时区固定 UTC+08:00。</p>
              <code>stat_date</code>
            </article>
          </div>

          <!-- 链路示意：请求 → 网关 → 缓存/回源 → 事件队列 → 统计库 -->
          <div class="lanes" aria-label="请求链路示意">
            <svg viewBox="0 0 1200 150" preserveAspectRatio="none" role="img">
              <g stroke="#e0e2e8" stroke-width="1.4" fill="none">
                <path d="M60 76 H240" />
                <path d="M340 76 H520" />
                <path d="M620 76 H800" />
                <path d="M900 76 H1140" />
                <path d="M280 76 V28 H520" stroke-dasharray="4 4" />
                <path d="M860 76 V124 H1060" stroke-dasharray="4 4" />
              </g>
              <g font-size="12" fill="#585f6d" font-family="inherit">
                <text x="60" y="58">浏览器</text>
                <text x="250" y="58">Gateway</text>
                <text x="530" y="58">Redis</text>
                <text x="810" y="58">MQ</text>
                <text x="1050" y="58">Analytics</text>
                <text x="300" y="22">回源（未命中）</text>
                <text x="880" y="140">消费入队</text>
              </g>
              <g fill="#0d9488">
                <circle cx="70" cy="76" r="5" />
                <circle cx="250" cy="76" r="5" />
                <circle cx="530" cy="76" r="5" />
                <circle cx="810" cy="76" r="5" />
                <circle cx="1050" cy="76" r="5" opacity="0.45" />
              </g>
            </svg>
          </div>
        </div>
      </section>

      <!-- 屏幕 3：能力边界 -->
      <section class="section" id="capabilities">
        <div class="wrap">
          <p class="eyebrow">能力边界</p>
          <h2 class="h2">四个不能省的地方</h2>
          <p class="sub">这四项决定了数据能不能被信任，也决定了出问题时能不能解释清楚。</p>

          <div class="cards">
            <article class="card">
              <span class="card-ico" aria-hidden="true">
                <svg width="16" height="16" viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="1.4">
                  <rect x="4" y="7" width="8" height="6" rx="1.5" />
                  <path d="M6 7V5.2a2 2 0 0 1 4 0V7" />
                </svg>
              </span>
              <div>
                <h3>创建请求可重放</h3>
                <p>带 <code>Idempotency-Key</code> 的创建请求，24 小时内重复提交返回同一个短码，网络重试不会产生重复链接。</p>
              </div>
            </article>

            <article class="card">
              <span class="card-ico" aria-hidden="true">
                <svg width="16" height="16" viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="1.4">
                  <path d="M3 8.5 6.2 12 13 4.5" />
                </svg>
              </span>
              <div>
                <h3>并发编辑有版本号</h3>
                <p>更新必须带 <code>version</code>，落后版本返回 409 而不是静默覆盖，两个人的修改不会互相吃掉。</p>
              </div>
            </article>

            <article class="card">
              <span class="card-ico" aria-hidden="true">
                <svg width="16" height="16" viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="1.4">
                  <circle cx="8" cy="8" r="5.5" />
                  <path d="M8 5v3.2l2.2 1.3" />
                </svg>
              </span>
              <div>
                <h3>审计三域聚合</h3>
                <p>用户、短链、AI 三处审计扇出后归并分页；任一域不可用时返回已取到的部分，并标注 <code>partial</code> 与失败域。</p>
              </div>
            </article>

            <article class="card">
              <span class="card-ico" aria-hidden="true">
                <svg width="16" height="16" viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="1.4">
                  <path d="M8 2.5 13 5v3.4c0 2.6-2 4.6-5 5.6-3-1-5-3-5-5.6V5z" />
                  <path d="M6 8l1.5 1.4L10.5 6.5" />
                </svg>
              </span>
              <div>
                <h3>AI 只做建议</h3>
                <p>模型生成标题与建链建议，写入必须由用户确认；未配置模型时相关接口返回 503，其余功能照常。</p>
              </div>
            </article>

            <article class="card">
              <span class="card-ico" aria-hidden="true">
                <svg width="16" height="16" viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="1.4">
                  <path d="M2.5 4.5h11M2.5 8h7M2.5 11.5h9" />
                </svg>
              </span>
              <div>
                <h3>审计写入不阻塞业务</h3>
                <p>审计落库失败只记录告警，不影响登录与建链；审计查询按时间与操作人过滤，单页最多 100 条。</p>
              </div>
            </article>

            <article class="card">
              <span class="card-ico" aria-hidden="true">
                <svg width="16" height="16" viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="1.4">
                  <circle cx="8" cy="8" r="5.5" />
                  <path d="M8 2.5v11M2.5 8h11" />
                </svg>
              </span>
              <div>
                <h3>单域故障可降级</h3>
                <p>统计、AI、短链各自独立部署；某域不可用时其余功能照常，网关按域返回 503 而不是整站不可用。</p>
              </div>
            </article>
          </div>
        </div>
      </section>
    </main>

    <!-- 屏幕 4：收尾 + 页脚（同一屏） -->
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

          <div class="closing-note">
            <div>
              <h3>三步开始</h3>
              <p>创建账号 → 新建一条短链 → 打开短链看跳转与统计。</p>
            </div>
            <div>
              <h3>两条路径</h3>
              <p>跳转只读缓存；统计异步消费，互不阻塞。</p>
            </div>
            <div>
              <h3>一个入口</h3>
              <p>控制台 / 管理后台 / 审计日志都在同一域名下。</p>
            </div>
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
