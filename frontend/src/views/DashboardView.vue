<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { analyticsApi } from '@/api'
import DegradedBanner from '@/components/DegradedBanner.vue'
import SparkLine from '@/components/SparkLine.vue'
import StatValue from '@/components/StatValue.vue'
import TrendChart from '@/components/TrendChart.vue'
import { daysAgo, formatDateTime, today } from '@/utils/date'
import type { DimensionItem, Overview, TrendPoint } from '@/types'

const range = ref<'7' | '30'>('7')
const loading = ref(false)
const failed = ref<string[]>([])
const lastSuccess = ref<string | null>(null)

// 未取到就是 null，不用 0 冒充真实值
const overview = ref<Overview | null>(null)
const trend = ref<TrendPoint[]>([])
const source = ref<DimensionItem[]>([])
const device = ref<DimensionItem[]>([])

const startDate = computed(() => daysAgo(Number(range.value) - 1))
const endDate = computed(() => today())

const hasAny = computed(() => overview.value !== null || trend.value.length > 0)
const degraded = computed(() => failed.value.length > 0)
const stale = computed(() => degraded.value && hasAny.value)

const avgPv = computed(() => {
  if (!overview.value || !overview.value.linkCount) return null
  return Math.round(overview.value.pv / overview.value.linkCount)
})
const avgDaily = computed(() => {
  if (!overview.value || !trend.value.length) return null
  return Math.round(overview.value.pv / trend.value.length)
})
const peak = computed<TrendPoint | null>(() => {
  if (!trend.value.length) return null
  return trend.value.reduce((best, item) => (item.pv > best.pv ? item : best), trend.value[0])
})
const pvSeries = computed(() => trend.value.map((p) => p.pv))
const uvSeries = computed(() => trend.value.map((p) => p.uv))

const sourceTotal = computed(() => source.value.reduce((sum, i) => sum + i.pv, 0) || 1)
const deviceTotal = computed(() => device.value.reduce((sum, i) => sum + i.pv, 0) || 1)

const sourceLabel: Record<string, string> = {
  DIRECT: '直接访问',
  SEARCH: '搜索引擎',
  SOCIAL: '社交媒体',
  REFERRAL: '外部推荐',
  OTHER: '其他'
}
const deviceLabel: Record<string, string> = {
  DESKTOP: '桌面端',
  MOBILE: '移动端',
  TABLET: '平板',
  BOT: '爬虫',
  UNKNOWN: '未知'
}
const deviceTone: Record<string, string> = {
  DESKTOP: '#0d9488',
  MOBILE: '#0f766e',
  TABLET: '#14b8a6',
  BOT: '#d97706',
  UNKNOWN: '#94a3b8'
}

function pct(value: number, total: number) {
  return Math.max(2, Math.round((value / total) * 100))
}

/** 单个请求的独立降级：任一失败只影响对应卡片 */
async function settle<T>(promise: Promise<T>): Promise<{ ok: true; value: T } | { ok: false }> {
  try {
    return { ok: true, value: await promise }
  } catch {
    return { ok: false }
  }
}

async function load() {
  loading.value = true
  const [o, t, s, d] = await Promise.all([
    settle(analyticsApi.overview(startDate.value, endDate.value)),
    settle(analyticsApi.trend(startDate.value, endDate.value)),
    settle(analyticsApi.source(startDate.value, endDate.value)),
    settle(analyticsApi.device(startDate.value, endDate.value))
  ])
  const errors: string[] = []
  if (o.ok) overview.value = o.value
  else errors.push('总览')
  if (t.ok) trend.value = t.value
  else errors.push('趋势')
  if (s.ok) source.value = s.value
  else errors.push('来源')
  if (d.ok) device.value = d.value
  else errors.push('设备')

  failed.value = errors
  if (!errors.length) lastSuccess.value = formatDateTime(new Date().toISOString())
  loading.value = false
}

onMounted(load)
watch(range, load)
</script>

<template>
  <div class="page">
    <header class="head">
      <div>
        <h1>数据总览</h1>
        <p class="muted sub">{{ startDate }} — {{ endDate }} · 按 UTC+08:00 自然日归集</p>
      </div>
      <div class="head-actions">
        <div class="segmented">
          <button :class="{ on: range === '7' }" type="button" @click="range = '7'">7 天</button>
          <button :class="{ on: range === '30' }" type="button" @click="range = '30'">30 天</button>
        </div>
        <el-button :icon="Refresh" :loading="loading" circle @click="load" />
      </div>
    </header>

    <DegradedBanner
      v-if="degraded"
      :reason="`以下部分未取到：${failed.join('、')}`"
      :stale="stale"
      :updated-at="stale ? lastSuccess : null"
      @retry="load"
    />

    <div class="kpi-grid stagger">
      <article class="kpi" :style="{ '--i': 0 }">
        <div class="kpi-top">
          <span class="kpi-label">PAGE VIEWS</span>
          <span class="kpi-chip">PV</span>
        </div>
        <strong class="kpi-value"><StatValue :value="overview?.pv ?? null" reason="统计数据未取到" /></strong>
        <div class="kpi-bottom">
          <span class="muted">日均 <StatValue :value="avgDaily" reason="趋势数据未取到" /></span>
          <div class="kpi-spark"><SparkLine :values="pvSeries" color="#0d9488" /></div>
        </div>
      </article>

      <article class="kpi" :style="{ '--i': 1 }">
        <div class="kpi-top">
          <span class="kpi-label">UNIQUE VISITORS</span>
          <span class="kpi-chip">UV</span>
        </div>
        <strong class="kpi-value"><StatValue :value="overview?.uv ?? null" reason="统计数据未取到" /></strong>
        <div class="kpi-bottom">
          <span class="muted">按 visitorHash 去重</span>
          <div class="kpi-spark"><SparkLine :values="uvSeries" color="#d97706" /></div>
        </div>
      </article>

      <article class="kpi" :style="{ '--i': 2 }">
        <div class="kpi-top">
          <span class="kpi-label">ACTIVE LINKS</span>
          <span class="kpi-chip">LINK</span>
        </div>
        <strong class="kpi-value"><StatValue :value="overview?.linkCount ?? null" reason="统计数据未取到" /></strong>
        <div class="kpi-bottom">
          <span class="muted">区间内产生访问</span>
          <div class="kpi-spark"><SparkLine :values="pvSeries" color="#0f766e" /></div>
        </div>
      </article>

      <article class="kpi" :style="{ '--i': 3 }">
        <div class="kpi-top">
          <span class="kpi-label">AVG PER LINK</span>
          <span class="kpi-chip">AVG</span>
        </div>
        <strong class="kpi-value"><StatValue :value="avgPv" reason="统计数据未取到" /></strong>
        <div class="kpi-bottom">
          <span class="muted">
            峰值
            <template v-if="peak">{{ peak.statDate.slice(5) }} · {{ peak.pv.toLocaleString() }}</template>
            <template v-else>—</template>
          </span>
          <div class="kpi-spark"><SparkLine :values="pvSeries" color="#64748b" /></div>
        </div>
      </article>
    </div>

    <el-card shadow="never" body-style="padding: 8px 16px 12px">
      <template #header>
        <div class="card-head">
          <div>
            <h3>访问趋势</h3>
            <p class="muted">PV 实线 · UV 虚线，按 UTC+08:00 自然日归集</p>
          </div>
          <div class="chips">
            <span class="mini-chip"><i class="dot teal" />PV {{ overview ? overview.pv.toLocaleString() : '—' }}</span>
            <span class="mini-chip"><i class="dot amber" />UV {{ overview ? overview.uv.toLocaleString() : '—' }}</span>
          </div>
        </div>
      </template>
      <el-skeleton v-if="loading && !trend.length" :rows="6" animated />
      <TrendChart v-else-if="trend.length" :points="trend" />
      <el-empty v-else :description="degraded ? '趋势数据未取到（降级展示）' : '暂无数据，先创建一条短链接'" :image-size="88" />
    </el-card>

    <div class="split">
      <el-card shadow="never">
        <template #header><h3>来源分布</h3></template>
        <el-empty v-if="!source.length" :description="degraded ? '来源数据未取到（降级展示）' : '暂无来源数据'" :image-size="64" />
        <ul v-else class="bars">
          <li v-for="item in source" :key="item.dimension">
            <div class="bar-head">
              <span class="bar-name">{{ sourceLabel[item.dimension] || item.dimension }}</span>
              <span class="bar-num">{{ item.pv.toLocaleString() }} <em>PV</em></span>
            </div>
            <div class="bar-track"><i :style="{ width: `${pct(item.pv, sourceTotal)}%` }" /></div>
            <span class="bar-sub">UV {{ item.uv.toLocaleString() }}</span>
          </li>
        </ul>
      </el-card>

      <el-card shadow="never">
        <template #header><h3>设备分布</h3></template>
        <el-empty v-if="!device.length" :description="degraded ? '设备数据未取到（降级展示）' : '暂无设备数据'" :image-size="64" />
        <ul v-else class="bars">
          <li v-for="item in device" :key="item.dimension">
            <div class="bar-head">
              <span class="bar-name">{{ deviceLabel[item.dimension] || item.dimension }}</span>
              <span class="bar-num">{{ item.pv.toLocaleString() }} <em>PV</em></span>
            </div>
            <div class="bar-track">
              <i :style="{ width: `${pct(item.pv, deviceTotal)}%`, background: deviceTone[item.dimension] }" />
            </div>
            <span class="bar-sub">UV {{ item.uv.toLocaleString() }}</span>
          </li>
        </ul>
      </el-card>
    </div>
  </div>
</template>

<style scoped>
.head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
}

.head h1 {
  margin: 0;
  font-size: 26px;
  letter-spacing: -0.03em;
  font-weight: 650;
}

.sub {
  margin: 4px 0 0;
  font-size: 13px;
}

.head-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.segmented {
  display: inline-flex;
  padding: 3px;
  gap: 2px;
  background: var(--paper-2);
  border-radius: 9px;
}

.segmented button {
  border: none;
  background: transparent;
  padding: 5px 13px;
  border-radius: 7px;
  color: var(--muted);
  font-size: 13px;
  cursor: pointer;
}

.segmented button.on {
  background: var(--surface);
  color: var(--ink);
  box-shadow: var(--shadow-1);
  font-weight: 500;
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.kpi {
  background: var(--surface);
  border: 1px solid var(--line);
  border-radius: var(--radius);
  padding: 16px 18px 14px;
  box-shadow: var(--shadow-1);
  transition: transform var(--dur-2) var(--ease-out), box-shadow var(--dur-2) var(--ease-out);
}

.kpi:hover {
  transform: translateY(-2px);
  box-shadow: var(--shadow-2);
}

.kpi-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.kpi-label {
  font-size: 10.5px;
  letter-spacing: 0.1em;
  color: var(--muted);
  font-weight: 500;
}

.kpi-chip {
  font-size: 10.5px;
  padding: 1px 7px;
  border-radius: 5px;
  background: var(--paper-2);
  color: var(--ink-3);
}

.kpi-value {
  display: block;
  margin: 8px 0 10px;
  font-size: 32px;
  font-weight: 660;
  line-height: 1.05;
}

.kpi-bottom {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 10px;
  font-size: 12px;
}

.kpi-spark {
  width: 92px;
  height: 30px;
  flex: 0 0 92px;
}

.card-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.card-head h3 {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
}

.card-head p {
  margin: 3px 0 0;
  font-size: 12px;
}

.chips {
  display: flex;
  gap: 8px;
}

.mini-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: var(--ink-3);
  background: var(--paper);
  border: 1px solid var(--line);
  padding: 4px 10px;
  border-radius: 999px;
  font-variant-numeric: tabular-nums;
}

.dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
}

.dot.teal {
  background: #0d9488;
}

.dot.amber {
  background: #d97706;
}

.split {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}

.bars {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.bar-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
}

.bar-name {
  font-size: 13px;
  color: var(--ink-2);
}

.bar-num {
  font-size: 13px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.bar-num em {
  font-style: normal;
  font-size: 10.5px;
  color: var(--muted);
}

.bar-track {
  height: 6px;
  margin: 6px 0 5px;
  border-radius: 999px;
  background: var(--paper-2);
  overflow: hidden;
}

.bar-track i {
  display: block;
  height: 100%;
  border-radius: 999px;
  background: var(--accent);
}

.bar-sub {
  font-size: 11.5px;
  color: var(--muted);
}

@media (max-width: 1180px) {
  .kpi-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 860px) {
  .split {
    grid-template-columns: 1fr;
  }

  .head {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
