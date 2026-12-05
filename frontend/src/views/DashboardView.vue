<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { analyticsApi } from '@/api'
import StatCard from '@/components/StatCard.vue'
import TrendChart from '@/components/TrendChart.vue'
import { daysAgo, today } from '@/utils/date'
import type { DimensionItem, Overview, TrendPoint } from '@/types'

const range = ref<'7' | '30'>('7')
const loading = ref(false)
const error = ref('')

const overview = ref<Overview>({ pv: 0, uv: 0, linkCount: 0 })
const trend = ref<TrendPoint[]>([])
const source = ref<DimensionItem[]>([])
const device = ref<DimensionItem[]>([])

const startDate = computed(() => daysAgo(Number(range.value) - 1))
const endDate = computed(() => today())

const sourceTotal = computed(() => source.value.reduce((sum, item) => sum + item.pv, 0) || 1)
const deviceTotal = computed(() => device.value.reduce((sum, item) => sum + item.pv, 0) || 1)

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

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [o, t, s, d] = await Promise.all([
      analyticsApi.overview(startDate.value, endDate.value),
      analyticsApi.trend(startDate.value, endDate.value),
      analyticsApi.source(startDate.value, endDate.value),
      analyticsApi.device(startDate.value, endDate.value)
    ])
    overview.value = o
    trend.value = t
    source.value = s
    device.value = d
  } catch (err) {
    error.value = (err as Error).message || '统计数据加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(load)
watch(range, load)
</script>

<template>
  <section class="stack">
    <div class="row-between">
      <div class="row">
        <div class="segmented">
          <button :class="{ active: range === '7' }" type="button" @click="range = '7'">近 7 天</button>
          <button :class="{ active: range === '30' }" type="button" @click="range = '30'">近 30 天</button>
        </div>
        <span class="muted">{{ startDate }} ~ {{ endDate }}</span>
      </div>
      <button class="btn btn-ghost btn-sm" type="button" :disabled="loading" @click="load">刷新</button>
    </div>

    <div v-if="error" class="alert alert-error">{{ error }}</div>

    <div class="grid grid-4">
      <StatCard label="总访问量 PV" :value="overview.pv.toLocaleString()" tone="primary" hint="区间内页面访问" />
      <StatCard label="独立访客 UV" :value="overview.uv.toLocaleString()" tone="success" hint="按 visitorHash 去重" />
      <StatCard label="活跃短链" :value="overview.linkCount" hint="区间内产生访问的链接数" />
      <StatCard label="平均 PV/链接" :value="overview.linkCount ? Math.round(overview.pv / overview.linkCount) : 0" tone="warning" />
    </div>

    <div class="card">
      <div class="card-title">
        <h2>访问趋势</h2>
        <span class="muted">{{ trend.length }} 天有数据</span>
      </div>
      <div class="card-body">
        <TrendChart v-if="trend.length" :points="trend" />
        <div v-else class="empty">暂无数据，先去创建一条短链接</div>
      </div>
    </div>

    <div class="grid grid-2">
      <div class="card">
        <div class="card-title"><h2>来源分布</h2></div>
        <div class="card-body stack">
          <div v-if="!source.length" class="empty">暂无来源数据</div>
          <div v-for="item in source" :key="item.dimension" class="bar-row">
            <div class="row-between">
              <span>{{ sourceLabel[item.dimension] || item.dimension }}</span>
              <span class="muted">{{ item.pv.toLocaleString() }} PV · {{ item.uv.toLocaleString() }} UV</span>
            </div>
            <div class="bar"><i :style="{ width: `${Math.max(4, (item.pv / sourceTotal) * 100)}%` }" /></div>
          </div>
        </div>
      </div>

      <div class="card">
        <div class="card-title"><h2>设备分布</h2></div>
        <div class="card-body stack">
          <div v-if="!device.length" class="empty">暂无设备数据</div>
          <div v-for="item in device" :key="item.dimension" class="bar-row">
            <div class="row-between">
              <span>{{ deviceLabel[item.dimension] || item.dimension }}</span>
              <span class="muted">{{ item.pv.toLocaleString() }} PV · {{ item.uv.toLocaleString() }} UV</span>
            </div>
            <div class="bar"><i :style="{ width: `${Math.max(4, (item.pv / deviceTotal) * 100)}%` }" /></div>
          </div>
        </div>
      </div>
    </div>
  </section>
</template>

<style scoped>
.segmented {
  display: inline-flex;
  padding: 3px;
  gap: 2px;
  background: var(--surface-2);
  border-radius: 9px;
}

.segmented button {
  border: none;
  background: transparent;
  padding: 6px 12px;
  border-radius: 7px;
  color: var(--text-muted);
}

.segmented button.active {
  background: var(--surface);
  color: var(--text);
  box-shadow: 0 1px 2px rgba(16, 24, 40, 0.08);
}

.bar-row {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.bar {
  height: 8px;
  background: var(--surface-2);
  border-radius: 999px;
  overflow: hidden;
}

.bar i {
  display: block;
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #4f6bff, #8a5bff);
}
</style>
