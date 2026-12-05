<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { ElMessage, ElMessageBox } from 'element-plus'
import { CopyDocument, Plus, Search } from '@element-plus/icons-vue'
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

const statusMeta: Record<string, { label: string; cls: string }> = {
  ACTIVE: { label: '生效中', cls: 'active' },
  DISABLED: { label: '已禁用', cls: 'paused' },
  EXPIRED: { label: '已过期', cls: 'closed' },
  BLOCKED: { label: '已封禁', cls: 'blocked' },
  DELETED: { label: '已删除', cls: 'closed' }
}

const createVisible = ref(false)
const creating = ref(false)
const createRef = ref<FormInstance>()
const createForm = reactive({ originalUrl: '', title: '', customCode: '', expireAt: '' })
const createRules: FormRules = {
  originalUrl: [
    { required: true, message: '请输入原始地址', trigger: 'blur' },
    { pattern: /^https?:\/\/.+/, message: '必须以 http(s):// 开头', trigger: 'blur' }
  ],
  customCode: [{ pattern: /^([A-Za-z0-9]{4,16})?$/, message: '4–16 位字母或数字，可留空', trigger: 'blur' }]
}

const editVisible = ref(false)
const saving = ref(false)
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
  if (!(await createRef.value.validate().catch(() => false))) {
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
    ElMessage.success('短链接已创建')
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
    ElMessage.success('已保存')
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
    await ElMessageBox.confirm(
      `删除后 ${row.shortCode} 将立即失效且不可恢复。`,
      `删除短链接「${row.title || row.shortCode}」`,
      { type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' }
    )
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
    ElMessage.success('链接已复制')
  } catch {
    ElMessage.error('复制失败，请手动选择')
  }
}

onMounted(load)
</script>

<template>
  <div class="page">
    <header class="head">
      <div>
        <h1>短链接</h1>
        <p class="muted sub">共 {{ total }} 条 · 支持自定义短码、过期时间与幂等创建</p>
      </div>
      <el-button type="primary" :icon="Plus" @click="openCreate">新建短链接</el-button>
    </header>

    <div class="filters">
      <el-input
        v-model="keyword"
        placeholder="搜索短码 / 标题 / 原地址"
        clearable
        class="filter-search"
        :prefix-icon="Search"
        @keyup.enter="search"
        @clear="search"
      />
      <el-select v-model="status" placeholder="全部状态" clearable class="filter-status" @change="search">
        <el-option label="生效中" value="ACTIVE" />
        <el-option label="已禁用" value="DISABLED" />
        <el-option label="已过期" value="EXPIRED" />
        <el-option label="已封禁" value="BLOCKED" />
      </el-select>
      <el-button text @click="search">查询</el-button>
    </div>

    <el-card shadow="never" body-style="padding: 0">
      <el-table
        v-loading="loading"
        :data="rows"
        style="width: 100%"
        empty-text=" "
        row-key="linkId"
      >
        <el-table-column label="短链接" width="230">
          <template #default="{ row }">
            <div class="code-cell">
              <span class="mono code">{{ row.shortCode }}</span>
              <el-button
                link
                type="primary"
                class="copy"
                :icon="CopyDocument"
                @click="copy(row.shortUrl)"
              />
            </div>
            <span class="muted short-url">{{ row.shortUrl }}</span>
          </template>
        </el-table-column>

        <el-table-column label="目标地址" min-width="280">
          <template #default="{ row }">
            <el-tooltip :content="row.originalUrl" placement="top" :show-after="420">
              <div class="ellipsis target">{{ row.originalUrl }}</div>
            </el-tooltip>
            <span v-if="row.title" class="muted title">{{ row.title }}</span>
          </template>
        </el-table-column>

        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <span class="status-dot" :class="statusMeta[row.status]?.cls">
              {{ statusMeta[row.status]?.label || row.status }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="创建时间" width="170">
          <template #default="{ row }">
            <span class="muted tnum">{{ formatDateTime(row.createdAt) }}</span>
          </template>
        </el-table-column>

        <el-table-column label="" width="200" align="right">
          <template #default="{ row }">
            <div class="actions">
              <el-button link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
              <el-button link type="primary" size="small" @click="toggle(row)">
                {{ row.status === 'ACTIVE' ? '禁用' : row.status === 'DISABLED' ? '启用' : '—' }}
              </el-button>
              <el-button link type="danger" size="small" @click="remove(row)">删除</el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <div v-if="!loading && !rows.length" class="empty">
        <p class="empty-title">还没有短链接</p>
        <p class="muted">创建第一条，立即获得可追踪的短地址。</p>
        <el-button type="primary" :icon="Plus" @click="openCreate">新建短链接</el-button>
      </div>

      <div v-if="rows.length" class="pager">
        <span class="muted">第 {{ page }} / {{ Math.max(1, Math.ceil(total / size)) }} 页</span>
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="size"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="sizes, prev, pager, next"
          background
          @current-change="load"
          @size-change="search"
        />
      </div>
    </el-card>

    <el-dialog v-model="createVisible" title="新建短链接" width="540px" destroy-on-close>
      <el-form ref="createRef" :model="createForm" :rules="createRules" label-position="top">
        <el-form-item label="目标地址" prop="originalUrl">
          <el-input v-model="createForm.originalUrl" placeholder="https://example.com/very/long/path" />
        </el-form-item>
        <el-form-item label="标题（可选）">
          <el-input v-model="createForm.title" maxlength="128" show-word-limit placeholder="便于识别的名称" />
        </el-form-item>
        <div class="form-grid">
          <el-form-item label="自定义短码" prop="customCode">
            <el-input v-model="createForm.customCode" placeholder="留空自动生成 7 位" />
          </el-form-item>
          <el-form-item label="过期时间">
            <el-date-picker
              v-model="createForm.expireAt"
              type="datetime"
              value-format="YYYY-MM-DDTHH:mm:ss"
              placeholder="永久有效"
              style="width: 100%"
            />
          </el-form-item>
        </div>
        <p class="hint muted">请求会携带一次性幂等键，重复提交不会产生重复链接。</p>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="submitCreate">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editVisible" title="编辑短链接" width="540px" destroy-on-close>
      <el-form :model="editForm" label-position="top">
        <el-form-item label="目标地址">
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
            placeholder="永久有效"
            style="width: 100%"
          />
        </el-form-item>
        <div class="version-note">
          <span class="mono">v{{ editForm.version }}</span>
          <span class="muted">乐观锁版本，保存后自动 +1；并发修改会提示冲突</span>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitEdit">保存</el-button>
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

.filters {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.filter-search {
  width: 300px;
}

.filter-status {
  width: 140px;
}

.code-cell {
  display: flex;
  align-items: center;
  gap: 2px;
}

.code {
  font-weight: 600;
  color: var(--ink);
  letter-spacing: 0.01em;
}

.copy {
  opacity: 0;
  transition: opacity var(--dur-1) var(--ease-out);
}

:deep(.el-table__row:hover) .copy {
  opacity: 1;
}

.short-url {
  display: block;
  font-size: 11.5px;
  max-width: 200px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.target {
  max-width: 420px;
  color: var(--ink-2);
}

.title {
  display: block;
  font-size: 11.5px;
  margin-top: 2px;
}

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 2px;
}

.empty {
  padding: 56px 20px 64px;
  text-align: center;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
}

.empty-title {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
}

.empty .muted {
  margin: 0 0 10px;
  font-size: 13px;
}

.pager {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 16px;
  border-top: 1px solid var(--line);
}

.pager .muted {
  font-size: 12.5px;
}

.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.hint {
  margin: 0;
  font-size: 12px;
}

.version-note {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  background: var(--paper);
  border: 1px solid var(--line);
  border-radius: 8px;
  font-size: 12px;
}

.version-note .mono {
  color: var(--accent-strong);
  font-weight: 600;
}

@media (max-width: 720px) {
  .filter-search {
    width: 100%;
  }

  .form-grid {
    grid-template-columns: 1fr;
  }
}
</style>
