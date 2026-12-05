<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { linkApi } from '@/api'
import ModalDialog from '@/components/ModalDialog.vue'
import { formatDateTime, uuid } from '@/utils/date'
import type { LinkDetail, LinkSummary } from '@/types'

const rows = ref<LinkSummary[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const keyword = ref('')
const status = ref('')
const loading = ref(false)
const error = ref('')
const notice = ref('')

const createOpen = ref(false)
const createForm = reactive({ originalUrl: '', title: '', customCode: '', expireAt: '' })
const createError = ref('')
const creating = ref(false)

const editOpen = ref(false)
const editTarget = ref<LinkDetail | null>(null)
const editForm = reactive({ originalUrl: '', title: '', expireAt: '', version: 0 })
const editError = ref('')
const saving = ref(false)

const pages = computed(() => Math.max(1, Math.ceil(total.value / size.value)))

const statusMeta: Record<string, { label: string; cls: string }> = {
  ACTIVE: { label: '生效中', cls: 'badge-success' },
  DISABLED: { label: '已禁用', cls: 'badge-warning' },
  EXPIRED: { label: '已过期', cls: 'badge' },
  BLOCKED: { label: '已封禁', cls: 'badge-danger' },
  DELETED: { label: '已删除', cls: 'badge' }
}

async function load() {
  loading.value = true
  error.value = ''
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
    error.value = (err as Error).message
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  load()
}

function go(delta: number) {
  const next = page.value + delta
  if (next < 1 || next > pages.value) {
    return
  }
  page.value = next
  load()
}

function openCreate() {
  createForm.originalUrl = ''
  createForm.title = ''
  createForm.customCode = ''
  createForm.expireAt = ''
  createError.value = ''
  createOpen.value = true
}

async function submitCreate() {
  if (!/^https?:\/\/.+/.test(createForm.originalUrl)) {
    createError.value = '请输入 http(s):// 开头的完整地址'
    return
  }
  creating.value = true
  createError.value = ''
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
    createOpen.value = false
    notice.value = '创建成功'
    await load()
  } catch (err) {
    createError.value = (err as Error).message
  } finally {
    creating.value = false
  }
}

async function openEdit(link: LinkSummary) {
  editError.value = ''
  try {
    const detail = await linkApi.detail(link.linkId)
    editTarget.value = detail
    editForm.originalUrl = detail.originalUrl
    editForm.title = detail.title || ''
    editForm.expireAt = detail.expireAt ? detail.expireAt.slice(0, 19) : ''
    editForm.version = detail.version
    editOpen.value = true
  } catch (err) {
    error.value = (err as Error).message
  }
}

async function submitEdit() {
  if (!editTarget.value) {
    return
  }
  saving.value = true
  editError.value = ''
  try {
    await linkApi.update(editTarget.value.linkId, {
      originalUrl: editForm.originalUrl,
      title: editForm.title,
      expireAt: editForm.expireAt || null,
      version: editForm.version
    })
    editOpen.value = false
    notice.value = '保存成功'
    await load()
  } catch (err) {
    editError.value = (err as Error).message
  } finally {
    saving.value = false
  }
}

async function toggle(link: LinkSummary) {
  try {
    if (link.status === 'ACTIVE') {
      await linkApi.disable(link.linkId)
      notice.value = '已禁用'
    } else if (link.status === 'DISABLED') {
      await linkApi.enable(link.linkId)
      notice.value = '已启用'
    } else {
      notice.value = '当前状态不可切换'
      return
    }
    await load()
  } catch (err) {
    error.value = (err as Error).message
  }
}

async function remove(link: LinkSummary) {
  if (!confirm(`确认删除短链接 ${link.shortCode}？删除后不可恢复。`)) {
    return
  }
  try {
    await linkApi.remove(link.linkId)
    notice.value = '已删除'
    await load()
  } catch (err) {
    error.value = (err as Error).message
  }
}

async function copy(text: string) {
  try {
    await navigator.clipboard.writeText(text)
    notice.value = '已复制到剪贴板'
  } catch {
    error.value = '复制失败，请手动选择'
  }
}

onMounted(load)
</script>

<template>
  <section class="stack">
    <div class="row-between">
      <div class="row">
        <input v-model="keyword" class="search" placeholder="搜索短码 / 标题 / 原地址" @keyup.enter="search" />
        <select v-model="status" class="filter" @change="search">
          <option value="">全部状态</option>
          <option value="ACTIVE">生效中</option>
          <option value="DISABLED">已禁用</option>
          <option value="EXPIRED">已过期</option>
          <option value="BLOCKED">已封禁</option>
        </select>
        <button class="btn btn-ghost btn-sm" type="button" @click="search">查询</button>
      </div>
      <button class="btn" type="button" @click="openCreate">+ 新建短链接</button>
    </div>

    <div v-if="error" class="alert alert-error">{{ error }}</div>
    <div v-if="notice" class="alert alert-ok" @click="notice = ''">{{ notice }}</div>

    <div class="card">
      <div v-if="loading" class="empty">加载中…</div>
      <div v-else-if="!rows.length" class="empty">还没有短链接，点击右上角新建</div>
      <table v-else>
        <thead>
          <tr>
            <th style="width: 190px">短链接</th>
            <th>原始地址</th>
            <th style="width: 150px">标题</th>
            <th style="width: 90px">状态</th>
            <th style="width: 160px">创建时间</th>
            <th style="width: 220px">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in rows" :key="row.linkId">
            <td>
              <div class="mono">{{ row.shortCode }}</div>
              <button class="link-btn" type="button" @click="copy(row.shortUrl)">{{ row.shortUrl }}</button>
            </td>
            <td class="ellipsis" :title="row.originalUrl">{{ row.originalUrl }}</td>
            <td class="ellipsis">{{ row.title || '-' }}</td>
            <td>
              <span class="badge" :class="statusMeta[row.status]?.cls">{{ statusMeta[row.status]?.label || row.status }}</span>
            </td>
            <td class="muted">{{ formatDateTime(row.createdAt) }}</td>
            <td>
              <div class="row">
                <button class="btn btn-ghost btn-sm" type="button" @click="openEdit(row)">编辑</button>
                <button class="btn btn-ghost btn-sm" type="button" @click="toggle(row)">
                  {{ row.status === 'ACTIVE' ? '禁用' : row.status === 'DISABLED' ? '启用' : '—' }}
                </button>
                <button class="btn btn-danger btn-sm" type="button" @click="remove(row)">删除</button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>

      <div class="pager">
        <span class="muted">共 {{ total }} 条 · 第 {{ page }}/{{ pages }} 页</span>
        <div class="row">
          <button class="btn btn-ghost btn-sm" type="button" :disabled="page <= 1" @click="go(-1)">上一页</button>
          <button class="btn btn-ghost btn-sm" type="button" :disabled="page >= pages" @click="go(1)">下一页</button>
        </div>
      </div>
    </div>

    <ModalDialog :open="createOpen" title="新建短链接" @close="createOpen = false">
      <div class="stack">
        <div class="field">
          <label>原始地址 *</label>
          <input v-model="createForm.originalUrl" placeholder="https://example.com/very/long/path" />
        </div>
        <div class="field">
          <label>标题</label>
          <input v-model="createForm.title" maxlength="128" placeholder="便于识别的名称" />
        </div>
        <div class="field">
          <label>自定义短码（4–16 位字母数字，可留空自动生成 7 位）</label>
          <input v-model="createForm.customCode" placeholder="myLink01" />
        </div>
        <div class="field">
          <label>过期时间（可选）</label>
          <input v-model="createForm.expireAt" type="datetime-local" />
        </div>
        <div v-if="createError" class="alert alert-error">{{ createError }}</div>
      </div>
      <template #footer>
        <button class="btn btn-ghost" type="button" @click="createOpen = false">取消</button>
        <button class="btn" type="button" :disabled="creating" @click="submitCreate">
          {{ creating ? '创建中…' : '创建' }}
        </button>
      </template>
    </ModalDialog>

    <ModalDialog :open="editOpen" title="编辑短链接" @close="editOpen = false">
      <div class="stack">
        <div class="field">
          <label>原始地址</label>
          <input v-model="editForm.originalUrl" />
        </div>
        <div class="field">
          <label>标题</label>
          <input v-model="editForm.title" maxlength="128" />
        </div>
        <div class="field">
          <label>过期时间</label>
          <input v-model="editForm.expireAt" type="datetime-local" />
        </div>
        <p class="muted">乐观锁版本：v{{ editForm.version }}（保存时自动 +1）</p>
        <div v-if="editError" class="alert alert-error">{{ editError }}</div>
      </div>
      <template #footer>
        <button class="btn btn-ghost" type="button" @click="editOpen = false">取消</button>
        <button class="btn" type="button" :disabled="saving" @click="submitEdit">
          {{ saving ? '保存中…' : '保存' }}
        </button>
      </template>
    </ModalDialog>
  </section>
</template>

<style scoped>
.search {
  width: 260px;
}

.filter {
  width: 130px;
}

.ellipsis {
  max-width: 320px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.link-btn {
  border: none;
  background: transparent;
  padding: 0;
  font-size: 12.5px;
  color: var(--primary);
  max-width: 180px;
  overflow: hidden;
  text-overflow: ellipsis;
}

.pager {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 16px;
  border-top: 1px solid var(--border);
}
</style>
