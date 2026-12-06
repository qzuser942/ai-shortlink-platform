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

onMounted(async () => {
  document.title = 'AI ShortLink：短链接管理与访问分析平台'
  document.documentElement.setAttribute('data-type', 'software')
  setMeta('page-type', 'software')
  setMeta('site-kind', 'software')
  setMeta('description', '创建、跳转、统计与审计在同一条链路完成，跳转命中缓存不查库。')

  // taste-skill 的 moment 加载器：原样文件，放在 public/assets 下（运行时 URL，不参与打包解析）
  const momentLoader: string = '/assets/moments/moments.js'
  try {
    await import(/* @vite-ignore */ momentLoader)
  } catch (err) {
    console.warn('moments 未加载', err)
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
      <!-- 屏幕 1：hero -->
      <section class="section" id="hero" data-enter>
        <div class="wrap hero" data-enter>
          <div class="hero-text rise">
            <p class="eyebrow">短链接基础设施</p>
            <h1 class="h1">把每一次点击，记成一笔可查的账</h1>
            <p class="lead">
              短链接创建、302 跳转、访问统计与操作审计由一个平台完成。跳转命中缓存时不查数据库，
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

          <div class="app rise" data-ui aria-label="控制台界面预览">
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
                  <svg viewBox="0 0 520 70" preserveAspectRatio="none" role="img" aria-label="访问趋势">
                    <path
                      d="M0,56 C50,50 80,60 120,42 C160,24 200,46 240,32 C280,18 320,38 360,24 C400,10 450,22 520,8"
                      fill="none" stroke="#0d9488" stroke-width="2" stroke-linecap="round"
                    />
                    <path
                      d="M0,56 C50,50 80,60 120,42 C160,24 200,46 240,32 C280,18 320,38 360,24 C400,10 450,22 520,8 L520,70 L0,70 Z"
                      fill="rgba(13,148,136,0.10)"
                    />
                    <path
                      d="M0,64 C60,60 90,66 130,56 C170,46 210,58 250,48 C290,38 330,50 370,40 C410,32 460,38 520,30"
                      fill="none" stroke="#b45309" stroke-width="1.5" stroke-dasharray="4 4"
                    />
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
          <p class="preview-note">界面结构示意：登录后显示你的真实短链与统计数据</p>
        </div>
      </section>

      <!-- 屏幕 2：三步链路 -->
      <section class="section section-tint" id="flow">
        <div class="wrap">
          <p class="eyebrow">工作方式</p>
          <h2 class="h2">一次点击，三步落账</h2>
          <p class="sub">跳转与统计是两条路径：访问者先拿到 302，统计在后台异步完成，互不等待。</p>

          <div class="flow">
            <article class="step">
              <span class="step-idx">01 / 跳转</span>
              <h3>缓存命中直接返回</h3>
              <p>Redis 命中即 302，未命中才回源 Link 服务；TTL 300s 带 0–30s 抖动。</p>
              <div class="frag"><span class="k">GET</span><span>/{code}</span><span class="ok">302</span></div>
            </article>
            <article class="step">
              <span class="step-idx">02 / 投递</span>
              <h3>访问事件异步入队</h3>
              <p>事件进入容量 10,000 的有界队列，固定线程投递 MQ；队列满则丢弃并计数。</p>
              <div class="frag"><span class="k">PUB</span><span>link.visit</span><span class="warn">drop 0</span></div>
            </article>
            <article class="step">
              <span class="step-idx">03 / 归集</span>
              <h3>按自然日去重</h3>
              <p>eventId 幂等写明细，累加 PV 并按 visitorHash 去重 UV，跨日重新计数。</p>
              <div class="frag"><span class="k">SQL</span><span>stat_date</span><span class="ok">UTC+08</span></div>
            </article>
          </div>

          <div class="ui-panel" data-ui aria-label="事件队列表">
            <div class="ui-head">
              <strong>事件队列</strong>
              <span>consumer group · analytics</span>
              <span class="spacer" />
              <span>depth — / 10,000</span>
            </div>
            <div class="ui-rows">
              <div class="ui-row"><b class="dash">—</b><span>link.visit · 302</span><span class="tag">consumed</span><span class="num dash">—</span></div>
              <div class="ui-row"><b class="dash">—</b><span>link.visit · 302</span><span class="tag">consumed</span><span class="num dash">—</span></div>
              <div class="ui-row"><b class="dash">—</b><span>link.visit · 410</span><span class="tag amber">retry ×1</span><span class="num dash">—</span></div>
            </div>
          </div>
        </div>
      </section>

      <!-- 屏幕 3：能力边界 -->
      <section class="section" id="capabilities">
        <div class="wrap">
          <p class="eyebrow">能力边界</p>
          <h2 class="h2">四个不能省的地方</h2>
          <p class="sub">这四项决定了数据能不能被信任，也决定了出问题时能不能解释清楚。</p>

          <div class="ui-panel" data-ui aria-label="审计日志">
            <div class="ui-head">
              <strong>审计日志</strong>
              <span>三域聚合 · 归并排序</span>
              <span class="spacer" />
              <span>partial = false</span>
            </div>
            <div class="ui-rows">
              <div class="ui-row"><b>LINK</b><span>LINK_DISABLE · 短码字段</span><span class="tag">success</span><span class="num dash">—</span></div>
              <div class="ui-row"><b>USER</b><span>USER_LOGIN · 操作人字段</span><span class="tag">success</span><span class="num dash">—</span></div>
              <div class="ui-row"><b>AI</b><span>AI_SUGGEST · pending confirm</span><span class="tag amber">review</span><span class="num dash">—</span></div>
            </div>
          </div>

          <div class="cards">
            <article class="card">
              <h3>创建请求可重放</h3>
              <p>带 <code>Idempotency-Key</code> 的创建请求，24 小时内重复提交返回同一个短码，网络重试不会产生重复链接。</p>
            </article>
            <article class="card">
              <h3>并发编辑有版本号</h3>
              <p>更新必须带 <code>version</code>，落后版本返回 409 而不是静默覆盖，两个人的修改不会互相吃掉。</p>
            </article>
          </div>

          <div class="cards">
            <div class="feature-row">
              <span class="dot">AI</span>
              <div>
                <h3>AI 只做建议</h3>
                <p>模型生成标题与建链建议，写入必须由用户确认；未配置模型时相关接口返回 503，其余功能照常。</p>
              </div>
            </div>
            <div class="feature-row">
              <span class="dot">SLA</span>
              <div>
                <h3>单域故障可降级</h3>
                <p>统计、AI、短链独立部署；某域不可用时其余功能照常，网关按域返回 503 而不是整站不可用。</p>
              </div>
            </div>
          </div>
        </div>
      </section>
      <!-- 屏幕：主张（taste-skill kit moment：word-highlight，原样挂载） -->
      <section class="section note" data-moment="word-highlight">
        <div class="wrap">
          <p class="mo-wh__text">
            短链接 不只是 一次 跳转， 它 是 一条 可 复核 的 记录： 谁 点 了、 何时 点 的、 落到 哪里， 都 留在 同 一条 链路 里。
          </p>
        </div>
      </section>
    </main>

    <!-- 屏幕 4：收尾 + 页脚 -->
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

          <div class="ui-panel" data-ui aria-label="开始三步" style="grid-column: 1 / -1; margin-top: 4px">
            <div class="ui-head">
              <strong>快速开始</strong>
              <span>三步完成</span>
              <span class="spacer" />
              <RouterLink class="btn btn-solid" style="min-height: 30px; padding: 0 12px; font-size: 12px" to="/register">
                创建账号
              </RouterLink>
            </div>
            <div class="ui-rows">
              <div class="ui-row" style="grid-template-columns: 28px 1fr 120px">
                <b>01</b><span>注册账号，自动分配 ROLE_USER</span><span class="tag">已开放</span>
              </div>
              <div class="ui-row" style="grid-template-columns: 28px 1fr 120px">
                <b>02</b><span>新建短链，获取 7 位短码</span><span class="tag">已开放</span>
              </div>
              <div class="ui-row" style="grid-template-columns: 28px 1fr 120px">
                <b>03</b><span>打开短链，查看跳转与统计</span><span class="tag amber">含审计</span>
              </div>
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
