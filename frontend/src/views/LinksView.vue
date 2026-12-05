<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { ElMessage, ElMessageBox } from 'element-plus'
import { CopyDocument, Plus, Refresh, Search } from '@element-plus/icons-vue'
import { linkApi } from '@/api'
import { formatDateTime, uuid } from '@/utils/date'
import type { LinkDetail, LinkSummary } from '@/types'

const rows = ref<LinkSummary[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const keyword = ref('')
const status = ref('')
const loading = ref(false)

const statusMeta: Record<string, { label: string; type: 'success' | 'warning' | 'info' | 'danger' }> = {
  ACTIVE: { label: '生效中', type: 'success' },
  DISABLED: { label: '已禁用', type: 'warning' },
  EXPIRED: { label: '已过期', type: 'info' },
  BLOCKED: { label: '已封禁', type: 'danger' }
}

// ---------- 新建 ----------
const createVisible = ref(false)
const creating = ref(false)
const createRef = ref<FormInstance>()
const createForm = reactive({ originalUrl: '', title: '', customCode: '', expireAt: '' })
const createRules: FormRules = {
  originalUrl: [
    { required: true, message: '请输入原始地址', trigger: 'blur' },
    { pattern: /^https?:\/\/.+/, message: '必须以 http(s):// 开头', trigger: 'blur' }
  ],
  customCode: [
    { pattern: /^([A-Za-z0-9]{4,16})?$/, message: '4–16 位字母或数字，可留空', trigger: 'blur' }
  ]
}

// ---------- 编辑 ----------
const editVisible = ref(false)
const saving = ref(false)
const editRef = ref<FormInstance>()
const editTarget = ref<LinkDetail | null>(null)
const editForm = reactive({ originalUrl: '', title: '', expireAt: '', version: 0 })

async function load() {
  loading.value = true
  try {
    const data = await linkApi.list({
      page: page.value,
      size: size.value,
      keyword: keyword.value || undefined,
      status: status.value || undefined
    })
    rows.value = data.records
    total.value = data.total
  } catch (err) {
    ElMessage.error((err as Error).message)
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  load()
}

function openCreate() {
  createForm.originalUrl = ''
  createForm.title = ''
  createForm.customCode = ''
  createForm.expireAt = ''
  createVisible.value = true
}

async function submitCreate() {
  if (!createRef.value) {
    return
  }
  const valid = await createRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  creating.value = true
  try {
    await linkApi.create(
      {
        originalUrl: createForm.originalUrl.trim(),
        title: createForm.title || undefined,
        customCode: createForm.customCode || undefined,
        expireAt: createForm.expireAt || undefined
      },
      uuid()
    )
    ElMessage.success('创建成功')
    createVisible.value = false
    await load()
  } catch (err) {
    ElMessage.error((err as Error).message)
  } finally {
    creating.value = false
  }
}

async function openEdit(row: LinkSummary) {
  try {
    const detail = await linkApi.detail(row.linkId)
    editTarget.value = detail
    editForm.originalUrl = detail.originalUrl
    editForm.title = detail.title || ''
    editForm.expireAt = detail.expireAt ? detail.expireAt.slice(0, 19) : ''
    editForm.version = detail.version
    editVisible.value = true
  } catch (err) {
    ElMessage.error((err as Error).message)
  }
}

async function submitEdit() {
  if (!editTarget.value) {
    return
  }
  saving.value = true
  try {
    await linkApi.update(editTarget.value.linkId, {
      originalUrl: editForm.originalUrl,
      title: editForm.title,
      expireAt: editForm.expireAt || null,
      version: editForm.version
    })
    ElMessage.success('保存成功')
    editVisible.value = false
    await load()
  } catch (err) {
    ElMessage.error((err as Error).message)
  } finally {
    saving.value = false
  }
}

async function toggle(row: LinkSummary) {
  try {
    if (row.status === 'ACTIVE') {
      await linkApi.disable(row.linkId)
      ElMessage.success('已禁用')
    } else if (row.status === 'DISABLED') {
      await linkApi.enable(row.linkId)
      ElMessage.success('已启用')
    } else {
      ElMessage.warning('当前状态不可切换')
      return
    }
    await load()
  } catch (err) {
    ElMessage.error((err as Error).message)
  }
}

async function remove(row: LinkSummary) {
  try {
    await ElMessageBox.confirm(`确认删除短链接 ${row.shortCode}？删除后不可恢复。`, '删除确认', {
      type: 'warning',
      confirmButtonText: '删除',
      confirmButtonClass: 'el-button--danger'
    })
  } catch {
    return
  }
  try {
    await linkApi.remove(row.linkId)
    ElMessage.success('已删除')
    await load()
  } catch (err) {
    ElMessage.error((err as Error).message)
  }
}

async function copy(text: string) {
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('已复制')
  } catch {
    ElMessage.error('复制失败，请手动选择')
  }
}

onMounted(load)
</script>

<template>
  <div class="page">
    <div class="page-toolbar">
      <div class="filters">
        <el-input
          v-model="keyword"
          placeholder="搜索短码 / 标题 / 原地址"
          clearable
          style="width: 260px"
          :prefix-icon="Search"
          @keyup.enter="search"
          @clear="search"
        />
        <el-select v-model="status" placeholder="全部状态" clearable style="width: 140px" @change="search">
          <el-option label="生效中" value="ACTIVE" />
          <el-option label="已禁用" value="DISABLED" />
          <el-option label="已过期" value="EXPIRED" />
          <el-option label="已封禁" value="BLOCKED" />
        </el-select>
        <el-button :icon="Refresh" @click="search">查询</el-button>
      </div>
      <el-button type="primary" :icon="Plus" @click="openCreate">新建短链接</el-button>
    </div>

    <el-card shadow="never" body-style="padding: 0">
      <el-table v-loading="loading" :data="rows" style="width: 100%" empty-text="还没有短链接，点击右上角新建">
        <el-table-column label="短链接" width="220">
          <template #default="{ row }">
            <div class="mono">{{ row.shortCode }}</div>
            <el-button link type="primary" size="small" :icon="CopyDocument" @click="copy(row.shortUrl)">
              {{ row.shortUrl }}
            </el-button>
          </template>
        </el-table-column>
        <el-table-column label="原始地址" min-width="260">
          <template #default="{ row }">
            <el-tooltip :content="row.originalUrl" placement="top" :show-after="400">
              <div class="ellipsis">{{ row.originalUrl }}</div>
            </el-tooltip>
          </template>
        </el-table-column>
        <el-table-column prop="title" label="标题" width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.title || '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusMeta[row.status]?.type || 'info'" effect="light" size="small">
              {{ statusMeta[row.status]?.label || row.status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="170">
          <template #default="{ row }">
            <span class="muted">{{ formatDateTime(row.createdAt) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="210" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
            <el-button link type="primary" size="small" @click="toggle(row)">
              {{ row.status === 'ACTIVE' ? '禁用' : row.status === 'DISABLED' ? '启用' : '—' }}
            </el-button>
            <el-button link type="danger" size="small" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="size"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          background
          @current-change="load"
          @size-change="search"
        />
      </div>
    </el-card>

    <el-dialog v-model="createVisible" title="新建短链接" width="520px" destroy-on-close>
      <el-form ref="createRef" :model="createForm" :rules="createRules" label-position="top">
        <el-form-item label="原始地址" prop="originalUrl">
          <el-input v-model="createForm.originalUrl" placeholder="https://example.com/very/long/path" />
        </el-form-item>
        <el-form-item label="标题">
          <el-input v-model="createForm.title" maxlength="128" show-word-limit placeholder="便于识别的名称" />
        </el-form-item>
        <el-form-item label="自定义短码（留空自动生成 7 位）" prop="customCode">
          <el-input v-model="createForm.customCode" placeholder="myLink01" />
        </el-form-item>
        <el-form-item label="过期时间（可选）">
          <el-date-picker
            v-model="createForm.expireAt"
            type="datetime"
            value-format="YYYY-MM-DDTHH:mm:ss"
            placeholder="不填则永久有效"
            style="width: 100%"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="submitCreate">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editVisible" title="编辑短链接" width="520px" destroy-on-close>
      <el-form ref="editRef" :model="editForm" label-position="top">
        <el-form-item label="原始地址">
          <el-input v-model="editForm.originalUrl" />
        </el-form-item>
        <el-form-item label="标题">
          <el-input v-model="editForm.title" maxlength="128" show-word-limit />
        </el-form-item>
        <el-form-item label="过期时间">
          <el-date-picker
            v-model="editForm.expireAt"
            type="datetime"
            value-format="YYYY-MM-DDTHH:mm:ss"
            placeholder="不填则永久有效"
            style="width: 100%"
          />
        </el-form-item>
        <el-alert type="info" :closable="false" show-icon>
          乐观锁版本 v{{ editForm.version }}，保存时自动 +1；若他人已修改会提示冲突。
        </el-alert>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitEdit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.filters {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.pager {
  display: flex;
  justify-content: flex-end;
  padding: 14px 16px;
  border-top: 1px solid var(--el-border-color-lighter);
}
</style>
