<template>
  <section class="brand-panel">
    <div class="grid-bg" />

    <header class="panel-head">
      <span class="mark">SL</span>
      <span class="panel-name">AI ShortLink</span>
    </header>

    <div class="panel-body">
      <h1>
        把长链接<br />
        变成可度量的资产
      </h1>
      <p class="panel-sub">创建、分发、追踪与复盘，一条链路闭环。</p>

      <ul class="panel-points">
        <li>
          <span class="num">01</span>
          <div>
            <strong>毫秒级跳转</strong>
            <p>多级缓存 + 异步统计，跳转链路不阻塞。</p>
          </div>
        </li>
        <li>
          <span class="num">02</span>
          <div>
            <strong>可信数据口径</strong>
            <p>PV / UV 按 UTC+08:00 归集，来源与设备可下钻。</p>
          </div>
        </li>
        <li>
          <span class="num">03</span>
          <div>
            <strong>AI 只做建议</strong>
            <p>模型给出文案与建链建议，落库必须人工确认。</p>
          </div>
        </li>
      </ul>
    </div>

    <footer class="panel-foot">
      <span class="pulse" />
      <span>Gateway · 6 个服务 · 23 张表</span>
    </footer>
  </section>
</template>

<style scoped>
.brand-panel {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: 34px 46px;
  background: var(--ink);
  color: #eef0f4;
  overflow: hidden;
}

.grid-bg {
  position: absolute;
  inset: 0;
  background-image: linear-gradient(rgba(255, 255, 255, 0.045) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.045) 1px, transparent 1px);
  background-size: 44px 44px;
  mask-image: radial-gradient(circle at 30% 20%, #000 0, transparent 72%);
}

.brand-panel::after {
  content: "";
  position: absolute;
  width: 420px;
  height: 420px;
  right: -140px;
  bottom: -160px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(13, 148, 136, 0.34), transparent 68%);
  filter: blur(6px);
}

.panel-head {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
}

.mark {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border-radius: 9px;
  background: #fff;
  color: var(--ink);
  font-size: 12px;
  font-weight: 700;
}

.panel-name {
  font-size: 13.5px;
  letter-spacing: 0.04em;
  color: #b9c0cc;
}

.panel-body {
  position: relative;
  max-width: 460px;
}

.panel-body h1 {
  margin: 0;
  font-size: 40px;
  line-height: 1.18;
  letter-spacing: -0.03em;
  font-weight: 650;
}

.panel-sub {
  margin: 14px 0 30px;
  color: #98a0ae;
  font-size: 14px;
}

.panel-points {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.panel-points li {
  display: flex;
  gap: 14px;
  padding-top: 16px;
  border-top: 1px solid rgba(255, 255, 255, 0.08);
}

.panel-points .num {
  font-size: 11px;
  color: #5c6675;
  letter-spacing: 0.08em;
  padding-top: 3px;
}

.panel-points strong {
  display: block;
  font-size: 14px;
  font-weight: 600;
}

.panel-points p {
  margin: 4px 0 0;
  font-size: 12.5px;
  color: #8d95a4;
  line-height: 1.6;
}

.panel-foot {
  position: relative;
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 11.5px;
  color: #6f7887;
  letter-spacing: 0.04em;
}

.pulse {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--accent);
  animation: pulse 2.4s var(--ease-out) infinite;
}

@keyframes pulse {
  0% {
    box-shadow: 0 0 0 0 rgba(13, 148, 136, 0.46);
  }
  70% {
    box-shadow: 0 0 0 8px rgba(13, 148, 136, 0);
  }
  100% {
    box-shadow: 0 0 0 0 rgba(13, 148, 136, 0);
  }
}

@media (max-width: 960px) {
  .brand-panel {
    display: none;
  }
}
</style>
