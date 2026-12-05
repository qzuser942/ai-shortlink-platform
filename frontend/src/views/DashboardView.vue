<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { analyticsApi } from '@/api'
import TrendChart from '@/components/TrendChart.vue'
import { daysAgo, today } from '@/utils/date'
import type { DimensionItem, Overview, TrendPoint } from '@/types'

const range = ref<'7' | '30'>('7')
const loading = ref(false)

const overview = ref<Overview>({ pv: 0, uv: 0, linkCount: 0 })
const trend = ref<TrendPoint[]>([])
const source = ref<DimensionItem[]>([])
const device = ref<DimensionItem[]>([])

const startDate = computed(() => daysAgo(Number(range.value) - 1))
const endDate = computed(() => today())
const avgPv = computed(() =>
  overview.value.linkCount ? Math.round(overview.value.pv / overview.value.linkCount) : 0
)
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

async function load() {
  loading.value = true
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
    ElMessage.error((err as Error).message || '统计数据加载失败')
  } finally {
    loading.value = false
  }
}

onMounted(load)
watch(range, load)
</script>

<template>
  <div class="page">
    <div class="page-toolbar">
      <div class="toolbar-left">
        <el-radio-group v-model="range" size="default">
          <el-radio-button value="7">近 7 天</el-radio-button>
          <el-radio-button value="30">近 30 天</el-radio-button>
        </el-radio-group>
        <span class="muted">{{ startDate }} ~ {{ endDate }}</span>
      </div>
      <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
    </div>

    <el-row :gutter="16">
      <el-col :xs="12" :sm="12" :md="6">
        <el-card class="stat-card" shadow="never">
          <el-statistic title="总访问量 PV" :value="overview.pv" />
        </el-card>
      </el-col>
      <el-col :xs="12" :sm="12" :md="6">
        <el-card class="stat-card" shadow="never">
          <el-statistic title="独立访客 UV" :value="overview.uv" />
        </el-card>
      </el-col>
      <el-col :xs="12" :sm="12" :md="6">
        <el-card class="stat-card" shadow="never">
          <el-statistic title="活跃短链" :value="overview.linkCount" />
        </el-card>
      </el-col>
      <el-col :xs="12" :sm="12" :md="6">
        <el-card class="stat-card" shadow="never">
          <el-statistic title="平均 PV / 链接" :value="avgPv" />
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never">
      <template #header>
        <div class="card-head">
          <span>访问趋势</span>
          <span class="muted">{{ trend.length }} 天有数据</span>
        </div>
      </template>
      <el-skeleton v-if="loading && !trend.length" :rows="6" animated />
      <TrendChart v-else-if="trend.length" :points="trend" />
      <el-empty v-else description="暂无数据，先去创建一条短链接" :image-size="90" />
    </el-card>

    <el-row :gutter="16">
      <el-col :xs="24" :md="12">
        <el-card shadow="never">
          <template #header><span>来源分布</span></template>
          <el-empty v-if="!source.length" description="暂无来源数据" :image-size="70" />
          <div v-for="item in source" :key="item.dimension" class="dim-row">
            <div class="dim-head">
              <span>{{ sourceLabel[item.dimension] || item.dimension }}</span>
              <span class="muted">{{ item.pv }} PV · {{ item.uv }} UV</span>
            </div>
            <el-progress
              :percentage="Math.round((item.pv / sourceTotal) * 100)"
              :stroke-width="8"
              :show-text="false"
              color="#3b5bfd"
            />
          </div>
        </el-card>
      </el-col>
      <el-col :xs="24" :md="12">
        <el-card shadow="never">
          <template #header><span>设备分布</span></template>
          <el-empty v-if="!device.length" description="暂无设备数据" :image-size="70" />
          <div v-for="item in device" :key="item.dimension" class="dim-row">
            <div class="dim-head">
              <span>{{ deviceLabel[item.dimension] || item.dimension }}</span>
              <span class="muted">{{ item.pv }} PV · {{ item.uv }} UV</span>
            </div>
            <el-progress
              :percentage="Math.round((item.pv / deviceTotal) * 100)"
              :stroke-width="8"
              :show-text="false"
              color="#12a150"
            />
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<style scoped>
.toolbar-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.dim-row {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin-bottom: 14px;
}

.dim-row:last-child {
  margin-bottom: 0;
}

.dim-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 13px;
}
</style>
