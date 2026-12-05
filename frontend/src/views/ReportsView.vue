<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { ElMessage } from 'element-plus'
import { Document, Plus, Refresh } from '@element-plus/icons-vue'
import { aiApi } from '@/api'
import { daysAgo, formatDateTime, today } from '@/utils/date'
import type { Report } from '@/types'

const rows = ref<Report[]>([])
const total = ref(0)
const loading = ref(false)

const generateVisible = ref(false)
const generating = ref(false)
const formRef = ref<FormInstance>()
const form = reactive({
  reportType: 'DAILY',
  range: [daysAgo(6), today()] as [string, string]
})
const rules: FormRules = {
  reportType: [{ required: true, message: '请选择报告类型', trigger: 'change' }],
  range: [{ required: true, message: '请选择统计区间', trigger: 'change' }]
}

const detailVisible = ref(false)
const detail = ref<Report | null>(null)

const typeLabel: Record<string, string> = {
  DAILY: '日报',
  WEEKLY: '周报',
  MONTHLY: '月报',
  CUSTOM: '自定义'
}

async function load() {
  loading.value = true
  try {
    const data = await aiApi.reports(1, 30)
    rows.value = data.records
    total.value = data.total
  } catch (err) {
    ElMessage.error((err as Error).message)
  } finally {
    loading.value = false
  }
}

async function generate() {
  if (!formRef.value) {
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  generating.value = true
  try {
    const report = await aiApi.createReport({
      reportType: form.reportType,
      startDate: form.range[0],
      endDate: form.range[1]
    })
    ElMessage.success('报告已生成')
    generateVisible.value = false
    detail.value = report
    detailVisible.value = true
    await load()
  } catch (err) {
    ElMessage.error((err as Error).message)
  } finally {
    generating.value = false
  }
}

function openDetail(report: Report) {
  detail.value = report
  detailVisible.value = true
}

onMounted(load)
</script>

<template>
  <div class="page">
    <header class="head">
      <div>
        <h1>运营报告</h1>
        <p class="muted sub">共 {{ total }} 份 · 同步生成，含统计事实与建议</p>
      </div>
      <div class="row">
        <el-button :icon="Refresh" :loading="loading" circle @click="load" />
        <el-button type="primary" :icon="Plus" @click="generateVisible = true">生成报告</el-button>
      </div>
    </header>

    <el-card shadow="never" body-style="padding: 0">
      <el-table v-loading="loading" :data="rows" empty-text="暂无报告，点击右上角生成">
        <el-table-column label="类型" width="110">
          <template #default="{ row }">
            <el-tag type="primary" effect="plain" size="small">{{ typeLabel[row.reportType] || row.reportType }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="title" label="标题" min-width="260" show-overflow-tooltip />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'SUCCESS' ? 'success' : 'warning'" size="small" effect="light">
              {{ row.status === 'SUCCESS' ? '成功' : row.status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="180">
          <template #default="{ row }"><span class="muted">{{ formatDateTime(row.createdAt) }}</span></template>
        </el-table-column>
        <el-table-column label="操作" width="90">
          <template #default="{ row }">
            <el-button link type="primary" size="small" :icon="Document" @click="openDetail(row)">查看</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="generateVisible" title="生成运营报告" width="520px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <el-form-item label="报告类型" prop="reportType">
          <el-select v-model="form.reportType" style="width: 100%">
            <el-option label="日报" value="DAILY" />
            <el-option label="周报" value="WEEKLY" />
            <el-option label="月报" value="MONTHLY" />
            <el-option label="自定义" value="CUSTOM" />
          </el-select>
        </el-form-item>
        <el-form-item label="统计区间" prop="range">
          <el-date-picker
            v-model="form.range"
            type="daterange"
            value-format="YYYY-MM-DD"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="width: 100%"
          />
        </el-form-item>
        <el-alert
          type="info"
          :closable="false"
          show-icon
          title="报告会先取 Analytics 的真实统计，再由模型生成解读；未配置 AI Key 时降级为统计概览。"
        />
      </el-form>
      <template #footer>
        <el-button @click="generateVisible = false">取消</el-button>
        <el-button type="primary" :loading="generating" @click="generate">生成</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="detailVisible" title="报告详情" width="760px">
      <template v-if="detail">
        <div class="detail-head">
          <h3>{{ detail.title }}</h3>
          <el-tag :type="detail.status === 'SUCCESS' ? 'success' : 'warning'" size="small">{{ detail.status }}</el-tag>
        </div>
        <p class="muted">{{ formatDateTime(detail.createdAt) }}</p>
        <pre class="report-body">{{ detail.content }}</pre>
      </template>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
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

.row {
  display: flex;
  gap: 8px;
  align-items: center;
}

.detail-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.detail-head h3 {
  margin: 0;
  font-size: 17px;
}

.report-body {
  margin: 8px 0 0;
  padding: 14px;
  background: var(--el-fill-color-light);
  border-radius: 10px;
  white-space: pre-wrap;
  word-break: break-word;
  font-family: inherit;
  font-size: 13.5px;
  line-height: 1.75;
}
</style>
