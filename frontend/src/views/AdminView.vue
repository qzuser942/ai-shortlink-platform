<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { adminApi } from '@/api'
import ModalDialog from '@/components/ModalDialog.vue'
import { daysAgo, formatDateTime, today } from '@/utils/date'
import type { AdminUser, AuditRecord, PermissionItem, RoleItem } from '@/types'

type Tab = 'users' | 'roles' | 'audit'
const tab = ref<Tab>('users')

const error = ref('')
const notice = ref('')

// ---------------- 用户 ----------------
const users = ref<AdminUser[]>([])
const userTotal = ref(0)
const userPage = ref(1)
const userKeyword = ref('')
const userStatus = ref('')
const usersLoading = ref(false)

const roles = ref<RoleItem[]>([])
const permissions = ref<PermissionItem[]>([])

const roleModalOpen = ref(false)
const roleModalUser = ref<AdminUser | null>(null)
const selectedRoleCodes = ref<string[]>([])
const savingRoles = ref(false)

// ---------------- 角色 ----------------
const permModalOpen = ref(false)
const permModalRole = ref<RoleItem | null>(null)
const selectedPermIds = ref<number[]>([])
const savingPerms = ref(false)

// ---------------- 审计 ----------------
const auditRows = ref<AuditRecord[]>([])
const auditTotal = ref(0)
const auditPartial = ref(false)
const auditFailed = ref<string[]>([])
const auditLoading = ref(false)
const auditFilter = reactive({
  service: '',
  operationType: '',
  startDate: daysAgo(6),
  endDate: today()
})

const tabList = computed(() => [
  { key: 'users' as Tab, label: '用户管理' },
  { key: 'roles' as Tab, label: '角色权限' },
  { key: 'audit' as Tab, label: '审计日志' }
])

async function loadUsers() {
  usersLoading.value = true
  error.value = ''
  try {
    const data = await adminApi.users({
      page: userPage.value,
      size: 10,
      keyword: userKeyword.value || undefined,
      status: userStatus.value || undefined
    })
    users.value = data.records
    userTotal.value = data.total
  } catch (err) {
    error.value = (err as Error).message
  } finally {
    usersLoading.value = false
  }
}

async function loadRolesAndPermissions() {
  try {
    const [roleList, permissionList] = await Promise.all([adminApi.roles(), adminApi.permissions()])
    roles.value = roleList
    permissions.value = permissionList
  } catch (err) {
    error.value = (err as Error).message
  }
}

async function toggleStatus(user: AdminUser) {
  const next = user.status === 'NORMAL' ? 'DISABLED' : 'NORMAL'
  if (!confirm(`确认将用户 ${user.username} 置为 ${next}？`)) {
    return
  }
  try {
    await adminApi.updateStatus(user.userId, next)
    notice.value = '状态已更新'
    await loadUsers()
  } catch (err) {
    error.value = (err as Error).message
  }
}

function openRoleModal(user: AdminUser) {
  roleModalUser.value = user
  selectedRoleCodes.value = [...user.roles]
  roleModalOpen.value = true
}

async function saveRoles() {
  if (!roleModalUser.value) {
    return
  }
  savingRoles.value = true
  try {
    const ids = roles.value
      .filter((role) => selectedRoleCodes.value.includes(role.roleCode))
      .map((role) => role.roleId)
    await adminApi.assignRoles(roleModalUser.value.userId, ids)
    roleModalOpen.value = false
    notice.value = '角色已更新'
    await loadUsers()
    await loadRolesAndPermissions()
  } catch (err) {
    error.value = (err as Error).message
  } finally {
    savingRoles.value = false
  }
}

function openPermModal(role: RoleItem) {
  permModalRole.value = role
  selectedPermIds.value = [...role.permissionIds]
  permModalOpen.value = true
}

async function savePerms() {
  if (!permModalRole.value) {
    return
  }
  savingPerms.value = true
  try {
    await adminApi.assignPermissions(permModalRole.value.roleId, selectedPermIds.value)
    permModalOpen.value = false
    notice.value = '权限已更新'
    await loadRolesAndPermissions()
  } catch (err) {
    error.value = (err as Error).message
  } finally {
    savingPerms.value = false
  }
}

async function loadAudit() {
  auditLoading.value = true
  error.value = ''
  try {
    const data = await adminApi.auditLogs({
      service: auditFilter.service || undefined,
      operationType: auditFilter.operationType || undefined,
      startTime: `${auditFilter.startDate}T00:00:00Z`,
      endTime: `${auditFilter.endDate}T23:59:59Z`,
      page: 1,
      size: 50
    })
    auditRows.value = data.records
    auditTotal.value = data.total
    auditPartial.value = Boolean(data.partial)
    auditFailed.value = data.failedServices || []
  } catch (err) {
    error.value = (err as Error).message
  } finally {
    auditLoading.value = false
  }
}

const serviceLabel: Record<string, string> = { USER: '用户域', LINK: '短链域', AI: 'AI 域' }

function switchTab(next: Tab) {
  tab.value = next
  if (next === 'users') {
    loadUsers()
  } else if (next === 'roles') {
    loadRolesAndPermissions()
    loadUsers()
  } else {
    loadAudit()
  }
}

onMounted(async () => {
  await Promise.all([loadRolesAndPermissions(), loadUsers()])
})
</script>

<template>
  <section class="stack">
    <div class="tabs">
      <button
        v-for="item in tabList"
        :key="item.key"
        type="button"
        :class="{ active: tab === item.key }"
        @click="switchTab(item.key)"
      >
        {{ item.label }}
      </button>
    </div>

    <div v-if="error" class="alert alert-error">{{ error }}</div>
    <div v-if="notice" class="alert alert-ok" @click="notice = ''">{{ notice }}</div>

    <!-- 用户 -->
    <template v-if="tab === 'users'">
      <div class="row-between">
        <div class="row">
          <input v-model="userKeyword" class="search" placeholder="搜索用户名 / 邮箱" @keyup.enter="loadUsers" />
          <select v-model="userStatus" class="filter" @change="loadUsers">
            <option value="">全部状态</option>
            <option value="NORMAL">正常</option>
            <option value="DISABLED">已禁用</option>
          </select>
          <button class="btn btn-ghost btn-sm" type="button" @click="loadUsers">查询</button>
        </div>
        <span class="muted">共 {{ userTotal }} 个用户</span>
      </div>

      <div class="card">
        <div v-if="usersLoading" class="empty">加载中…</div>
        <table v-else>
          <thead>
            <tr>
              <th style="width: 80px">ID</th>
              <th>用户名</th>
              <th>邮箱</th>
              <th style="width: 150px">角色</th>
              <th style="width: 90px">状态</th>
              <th style="width: 160px">注册时间</th>
              <th style="width: 180px">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="user in users" :key="user.userId">
              <td class="mono">{{ user.userId }}</td>
              <td>{{ user.username }}</td>
              <td class="muted">{{ user.email }}</td>
              <td>
                <span v-for="role in user.roles" :key="role" class="badge badge-primary role-chip">{{ role }}</span>
              </td>
              <td>
                <span class="badge" :class="user.status === 'NORMAL' ? 'badge-success' : 'badge-danger'">
                  {{ user.status === 'NORMAL' ? '正常' : '禁用' }}
                </span>
              </td>
              <td class="muted">{{ formatDateTime(user.createdAt) }}</td>
              <td>
                <div class="row">
                  <button class="btn btn-ghost btn-sm" type="button" @click="openRoleModal(user)">角色</button>
                  <button class="btn btn-ghost btn-sm" type="button" @click="toggleStatus(user)">
                    {{ user.status === 'NORMAL' ? '禁用' : '启用' }}
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </template>

    <!-- 角色权限 -->
    <template v-else-if="tab === 'roles'">
      <div class="card">
        <div class="card-title"><h2>角色</h2><span class="muted">{{ roles.length }} 个角色 · {{ permissions.length }} 项权限</span></div>
        <table>
          <thead>
            <tr>
              <th style="width: 180px">角色编码</th>
              <th style="width: 140px">名称</th>
              <th>描述</th>
              <th style="width: 110px">权限数</th>
              <th style="width: 110px">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="role in roles" :key="role.roleId">
              <td class="mono">{{ role.roleCode }}</td>
              <td>{{ role.roleName }}</td>
              <td class="muted">{{ role.description || '-' }}</td>
              <td>{{ role.permissionIds.length }}</td>
              <td><button class="btn btn-ghost btn-sm" type="button" @click="openPermModal(role)">配置</button></td>
            </tr>
          </tbody>
        </table>
      </div>
    </template>

    <!-- 审计日志 -->
    <template v-else>
      <div class="row-between">
        <div class="row">
          <select v-model="auditFilter.service" class="filter">
            <option value="">全部服务</option>
            <option value="USER">用户域</option>
            <option value="LINK">短链域</option>
            <option value="AI">AI 域</option>
          </select>
          <input v-model="auditFilter.operationType" class="filter" placeholder="操作类型（可选）" />
          <input v-model="auditFilter.startDate" type="date" class="date" />
          <span class="muted">至</span>
          <input v-model="auditFilter.endDate" type="date" class="date" />
          <button class="btn btn-ghost btn-sm" type="button" @click="loadAudit">查询</button>
        </div>
        <span class="muted">共 {{ auditTotal }} 条</span>
      </div>

      <div v-if="auditPartial" class="alert alert-error">
        部分服务不可用：{{ auditFailed.join('、') }}，以下为已返回的部分结果。
      </div>

      <div class="card">
        <div v-if="auditLoading" class="empty">加载中…</div>
        <div v-else-if="!auditRows.length" class="empty">该区间内没有审计记录</div>
        <table v-else>
          <thead>
            <tr>
              <th style="width: 100px">服务</th>
              <th style="width: 90px">操作人</th>
              <th>操作类型</th>
              <th style="width: 100px">结果</th>
              <th style="width: 170px">时间</th>
              <th style="width: 220px">TraceId</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(row, index) in auditRows" :key="`${row.traceId}-${index}`">
              <td><span class="badge">{{ serviceLabel[row.service] || row.service }}</span></td>
              <td class="mono">{{ row.operatorId || '-' }}</td>
              <td>{{ row.operationType }}</td>
              <td>
                <span class="badge" :class="row.result === 'SUCCESS' ? 'badge-success' : 'badge-danger'">{{ row.result }}</span>
              </td>
              <td class="muted">{{ formatDateTime(row.createdAt) }}</td>
              <td class="mono muted ellipsis">{{ row.traceId || '-' }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </template>

    <!-- 用户角色弹窗 -->
    <ModalDialog :open="roleModalOpen" title="分配角色" @close="roleModalOpen = false">
      <div class="stack">
        <p class="muted">用户：{{ roleModalUser?.username }}</p>
        <label v-for="role in roles" :key="role.roleId" class="check">
          <input v-model="selectedRoleCodes" type="checkbox" :value="role.roleCode" />
          <span class="mono">{{ role.roleCode }}</span>
          <span class="muted">{{ role.roleName }}</span>
        </label>
      </div>
      <template #footer>
        <button class="btn btn-ghost" type="button" @click="roleModalOpen = false">取消</button>
        <button class="btn" type="button" :disabled="savingRoles" @click="saveRoles">保存</button>
      </template>
    </ModalDialog>

    <!-- 角色权限弹窗 -->
    <ModalDialog :open="permModalOpen" title="配置角色权限" width="620px" @close="permModalOpen = false">
      <div class="stack">
        <p class="muted">{{ permModalRole?.roleCode }} · {{ permModalRole?.roleName }}</p>
        <div class="perm-grid">
          <label v-for="perm in permissions" :key="perm.permissionId" class="check">
            <input v-model="selectedPermIds" type="checkbox" :value="perm.permissionId" />
            <span class="mono">{{ perm.permissionCode }}</span>
          </label>
        </div>
      </div>
      <template #footer>
        <button class="btn btn-ghost" type="button" @click="permModalOpen = false">取消</button>
        <button class="btn" type="button" :disabled="savingPerms" @click="savePerms">保存</button>
      </template>
    </ModalDialog>
  </section>
</template>

<style scoped>
.tabs {
  display: inline-flex;
  gap: 4px;
  padding: 4px;
  background: var(--surface-2);
  border-radius: 10px;
  align-self: flex-start;
}

.tabs button {
  border: none;
  background: transparent;
  padding: 7px 16px;
  border-radius: 8px;
  color: var(--text-muted);
}

.tabs button.active {
  background: var(--surface);
  color: var(--text);
  box-shadow: 0 1px 2px rgba(16, 24, 40, 0.08);
}

.search {
  width: 220px;
}

.filter {
  width: 150px;
}

.date {
  width: 150px;
}

.role-chip {
  margin-right: 4px;
}

.check {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 8px;
  border-radius: 8px;
}

.check:hover {
  background: var(--surface-2);
}

.check input {
  width: 16px;
  height: 16px;
}

.perm-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 2px 12px;
  max-height: 420px;
  overflow: auto;
}

.ellipsis {
  max-width: 200px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
