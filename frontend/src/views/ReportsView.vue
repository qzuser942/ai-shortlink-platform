<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { aiApi } from '@/api'
import ModalDialog from '@/components/ModalDialog.vue'
import { daysAgo, formatDateTime, today } from '@/utils/date'
import type { Report } from '@/types'

const rows = ref<Report[]>([])
const total = ref(0)
const loading = ref(false)
const error = ref('')
const notice = ref('')

const generateOpen = ref(false)
const generating = ref(false)
const form = reactive({ reportType: 'DAILY', startDate: daysAgo(6), endDate: today() })

const detailOpen = ref(false)
const detail = ref<Report | null>(null)

async function load() {
  loading.value = true
  error.value = ''
  try {
    const data = await aiApi.reports(1, 30)
    rows.value = data.records
    total.value = data.total
  } catch (err) {
    error.value = (err as Error).message
  } finally {
    loading.value = false
  }
}

async function generate() {
  generating.value = true
  error.value = ''
  try {
    const report = await aiApi.createReport({ ...form })
    notice.value = '报告已生成'
    generateOpen.value = false
    detail.value = report
    detailOpen.value = true
    await load()
  } catch (err) {
    error.value = (err as Error).message
  } finally {
    generating.value = false
  }
}

function openDetail(report: Report) {
  detail.value = report
  detailOpen.value = true
}

const typeLabel: Record<string, string> = {
  DAILY: '日报',
  WEEKLY: '周报',
  MONTHLY: '月报',
  CUSTOM: '自定义'
}

onMounted(load)
</script>

<template>
  <section class="stack">
    <div class="row-between">
      <span class="muted">共 {{ total }} 份报告 · 报告为同步生成，含统计事实与建议</span>
      <button class="btn" type="button" @click="generateOpen = true">+ 生成报告</button>
    </div>

    <div v-if="error" class="alert alert-error">{{ error }}</div>
    <div v-if="notice" class="alert alert-ok" @click="notice = ''">{{ notice }}</div>

    <div class="card">
      <div v-if="loading" class="empty">加载中…</div>
      <div v-else-if="!rows.length" class="empty">暂无报告，点击右上角生成</div>
      <table v-else>
        <thead>
          <tr>
            <th style="width: 120px">类型</th>
            <th>标题</th>
            <th style="width: 100px">状态</th>
            <th style="width: 170px">创建时间</th>
            <th style="width: 90px">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in rows" :key="row.reportId">
            <td><span class="badge badge-primary">{{ typeLabel[row.reportType] || row.reportType }}</span></td>
            <td class="ellipsis">{{ row.title }}</td>
            <td>
              <span class="badge" :class="row.status === 'SUCCESS' ? 'badge-success' : 'badge-warning'">
                {{ row.status === 'SUCCESS' ? '成功' : row.status }}
              </span>
            </td>
            <td class="muted">{{ formatDateTime(row.createdAt) }}</td>
            <td><button class="btn btn-ghost btn-sm" type="button" @click="openDetail(row)">查看</button></td>
          </tr>
        </tbody>
      </table>
    </div>

    <ModalDialog :open="generateOpen" title="生成运营报告" @close="generateOpen = false">
      <div class="stack">
        <div class="field">
          <label>报告类型</label>
          <select v-model="form.reportType">
            <option value="DAILY">日报</option>
            <option value="WEEKLY">周报</option>
            <option value="MONTHLY">月报</option>
            <option value="CUSTOM">自定义</option>
          </select>
        </div>
        <div class="field">
          <label>统计区间</label>
          <div class="row">
            <input v-model="form.startDate" type="date" />
            <span class="muted">至</span>
            <input v-model="form.endDate" type="date" />
          </div>
        </div>
        <p class="muted">报告会先取 Analytics 的真实统计，再由模型生成解读；未配置 AI Key 时降级为统计概览。</p>
      </div>
      <template #footer>
        <button class="btn btn-ghost" type="button" @click="generateOpen = false">取消</button>
        <button class="btn" type="button" :disabled="generating" @click="generate">
          {{ generating ? '生成中…' : '生成' }}
        </button>
      </template>
    </ModalDialog>

    <ModalDialog :open="detailOpen" title="报告详情" width="720px" @close="detailOpen = false">
      <div v-if="detail" class="stack">
        <div class="row-between">
          <h2>{{ detail.title }}</h2>
          <span class="badge" :class="detail.status === 'SUCCESS' ? 'badge-success' : 'badge-warning'">{{ detail.status }}</span>
        </div>
        <span class="muted">{{ formatDateTime(detail.createdAt) }}</span>
        <pre class="report-body">{{ detail.content }}</pre>
      </div>
    </ModalDialog>
  </section>
</template>

<style scoped>
.ellipsis {
  max-width: 460px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.report-body {
  margin: 0;
  padding: 14px;
  background: var(--surface-2);
  border-radius: 10px;
  white-space: pre-wrap;
  word-break: break-word;
  font-family: var(--font);
  font-size: 13.5px;
  line-height: 1.7;
}
</style>
