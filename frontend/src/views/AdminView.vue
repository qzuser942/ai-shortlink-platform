<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import { adminApi } from '@/api'
import { daysAgo, formatDateTime, today } from '@/utils/date'
import type { AdminUser, AuditRecord, PermissionItem, RoleItem } from '@/types'

type Tab = 'users' | 'roles' | 'audit'
const tab = ref<Tab>('users')

// ---------------- 用户 ----------------
const users = ref<AdminUser[]>([])
const userTotal = ref(0)
const userPage = ref(1)
const userSize = ref(10)
const userKeyword = ref('')
const userStatus = ref('')
const usersLoading = ref(false)

const roles = ref<RoleItem[]>([])
const permissions = ref<PermissionItem[]>([])

const roleVisible = ref(false)
const roleTarget = ref<AdminUser | null>(null)
const selectedRoleCodes = ref<string[]>([])
const savingRole = ref(false)

// ---------------- 角色权限 ----------------
const permVisible = ref(false)
const permTarget = ref<RoleItem | null>(null)
const selectedPermIds = ref<number[]>([])
const savingPerm = ref(false)

// ---------------- 审计 ----------------
const auditRows = ref<AuditRecord[]>([])
const auditTotal = ref(0)
const auditPartial = ref(false)
const auditFailed = ref<string[]>([])
const auditLoading = ref(false)
const auditFilter = reactive({
  service: '',
  operationType: '',
  range: [daysAgo(6), today()] as [string, string]
})

const serviceLabel: Record<string, string> = { USER: '用户域', LINK: '短链域', AI: 'AI 域' }

async function loadUsers() {
  usersLoading.value = true
  try {
    const data = await adminApi.users({
      page: userPage.value,
      size: userSize.value,
      keyword: userKeyword.value || undefined,
      status: userStatus.value || undefined
    })
    users.value = data.records
    userTotal.value = data.total
  } catch (err) {
    ElMessage.error((err as Error).message)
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
    ElMessage.error((err as Error).message)
  }
}

async function toggleStatus(user: AdminUser, next: 'NORMAL' | 'DISABLED') {
  try {
    await ElMessageBox.confirm(
      next === 'DISABLED'
        ? `禁用后 ${user.username} 将立即失去登录态，确认？`
        : `确认恢复 ${user.username} 的账号？`,
      '状态变更',
      { type: 'warning' }
    )
  } catch {
    return
  }
  try {
    await adminApi.updateStatus(user.userId, next)
    ElMessage.success('状态已更新')
    await loadUsers()
  } catch (err) {
    ElMessage.error((err as Error).message)
    await loadUsers()
  }
}

function openRoles(user: AdminUser) {
  roleTarget.value = user
  selectedRoleCodes.value = [...user.roles]
  roleVisible.value = true
}

async function saveRoles() {
  if (!roleTarget.value) {
    return
  }
  savingRole.value = true
  try {
    const ids = roles.value
      .filter((role) => selectedRoleCodes.value.includes(role.roleCode))
      .map((role) => role.roleId)
    await adminApi.assignRoles(roleTarget.value.userId, ids)
    ElMessage.success('角色已更新')
    roleVisible.value = false
    await loadUsers()
    await loadRolesAndPermissions()
  } catch (err) {
    ElMessage.error((err as Error).message)
  } finally {
    savingRole.value = false
  }
}

function openPerms(role: RoleItem) {
  permTarget.value = role
  selectedPermIds.value = [...role.permissionIds]
  permVisible.value = true
}

async function savePerms() {
  if (!permTarget.value) {
    return
  }
  savingPerm.value = true
  try {
    await adminApi.assignPermissions(permTarget.value.roleId, selectedPermIds.value)
    ElMessage.success('权限已更新')
    permVisible.value = false
    await loadRolesAndPermissions()
  } catch (err) {
    ElMessage.error((err as Error).message)
  } finally {
    savingPerm.value = false
  }
}

async function loadAudit() {
  auditLoading.value = true
  try {
    const data = await adminApi.auditLogs({
      service: auditFilter.service || undefined,
      operationType: auditFilter.operationType || undefined,
      startTime: `${auditFilter.range[0]}T00:00:00Z`,
      endTime: `${auditFilter.range[1]}T23:59:59Z`,
      page: 1,
      size: 50
    })
    auditRows.value = data.records
    auditTotal.value = data.total
    auditPartial.value = Boolean(data.partial)
    auditFailed.value = data.failedServices || []
  } catch (err) {
    ElMessage.error((err as Error).message)
  } finally {
    auditLoading.value = false
  }
}

function onTabChange(name: string | number) {
  if (name === 'users') {
    loadUsers()
  } else if (name === 'roles') {
    loadRolesAndPermissions()
  } else {
    loadAudit()
  }
}

onMounted(async () => {
  await Promise.all([loadRolesAndPermissions(), loadUsers()])
})
</script>

<template>
  <div class="page">
    <header class="head">
      <div>
        <h1>管理后台</h1>
        <p class="muted sub">用户状态与角色权限 · 三域审计聚合（局部失败会标注）</p>
      </div>
    </header>

    <el-tabs v-model="tab" @tab-change="onTabChange">
      <el-tab-pane label="用户管理" name="users">
        <div class="page">
          <div class="page-toolbar">
            <div class="filters">
              <el-input
                v-model="userKeyword"
                placeholder="搜索用户名 / 邮箱"
                clearable
                style="width: 240px"
                :prefix-icon="Search"
                @keyup.enter="loadUsers"
                @clear="loadUsers"
              />
              <el-select v-model="userStatus" placeholder="全部状态" clearable style="width: 140px" @change="loadUsers">
                <el-option label="正常" value="NORMAL" />
                <el-option label="已禁用" value="DISABLED" />
              </el-select>
              <el-button :icon="Refresh" @click="loadUsers">查询</el-button>
            </div>
            <span class="muted">共 {{ userTotal }} 个用户</span>
          </div>

          <el-card shadow="never" body-style="padding: 0">
            <el-table v-loading="usersLoading" :data="users">
              <el-table-column prop="userId" label="ID" width="80" />
              <el-table-column prop="username" label="用户名" width="150" show-overflow-tooltip />
              <el-table-column prop="email" label="邮箱" min-width="200" show-overflow-tooltip />
              <el-table-column label="角色" min-width="180">
                <template #default="{ row }">
                  <el-tag v-for="role in row.roles" :key="role" size="small" effect="plain" class="role-tag">
                    {{ role }}
                  </el-tag>
                  <span v-if="!row.roles.length" class="muted">-</span>
                </template>
              </el-table-column>
              <el-table-column label="状态" width="100">
                <template #default="{ row }">
                  <el-tag :type="row.status === 'NORMAL' ? 'success' : 'danger'" size="small" effect="light">
                    {{ row.status === 'NORMAL' ? '正常' : '禁用' }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="注册时间" width="170">
                <template #default="{ row }"><span class="muted">{{ formatDateTime(row.createdAt) }}</span></template>
              </el-table-column>
              <el-table-column label="操作" width="180" fixed="right">
                <template #default="{ row }">
                  <el-button link type="primary" size="small" @click="openRoles(row)">角色</el-button>
                  <el-button
                    link
                    :type="row.status === 'NORMAL' ? 'danger' : 'success'"
                    size="small"
                    @click="toggleStatus(row, row.status === 'NORMAL' ? 'DISABLED' : 'NORMAL')"
                  >
                    {{ row.status === 'NORMAL' ? '禁用' : '启用' }}
                  </el-button>
                </template>
              </el-table-column>
            </el-table>
            <div class="pager">
              <el-pagination
                v-model:current-page="userPage"
                v-model:page-size="userSize"
                :total="userTotal"
                :page-sizes="[10, 20, 50]"
                layout="total, sizes, prev, pager, next"
                background
                @current-change="loadUsers"
                @size-change="loadUsers"
              />
            </div>
          </el-card>
        </div>
      </el-tab-pane>

      <el-tab-pane label="角色权限" name="roles">
        <el-card shadow="never" body-style="padding: 0">
          <el-table :data="roles" empty-text="暂无角色">
            <el-table-column prop="roleCode" label="角色编码" width="200" />
            <el-table-column prop="roleName" label="名称" width="160" />
            <el-table-column prop="description" label="描述" min-width="220" show-overflow-tooltip>
              <template #default="{ row }">{{ row.description || '-' }}</template>
            </el-table-column>
            <el-table-column label="权限数" width="100">
              <template #default="{ row }">
                <el-tag size="small" effect="light">{{ row.permissionIds.length }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="110">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="openPerms(row)">配置权限</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-tab-pane>

      <el-tab-pane label="审计日志" name="audit">
        <div class="page">
          <div class="page-toolbar">
            <div class="filters">
              <el-select v-model="auditFilter.service" placeholder="全部服务" clearable style="width: 140px">
                <el-option label="用户域" value="USER" />
                <el-option label="短链域" value="LINK" />
                <el-option label="AI 域" value="AI" />
              </el-select>
              <el-input v-model="auditFilter.operationType" placeholder="操作类型（可选）" clearable style="width: 180px" />
              <el-date-picker
                v-model="auditFilter.range"
                type="daterange"
                value-format="YYYY-MM-DD"
                start-placeholder="开始日期"
                end-placeholder="结束日期"
                style="width: 260px"
              />
              <el-button :icon="Refresh" @click="loadAudit">查询</el-button>
            </div>
            <span class="muted">共 {{ auditTotal }} 条</span>
          </div>

          <el-alert
            v-if="auditPartial"
            type="warning"
            show-icon
            :closable="false"
            :title="`部分服务不可用：${auditFailed.join('、')}，以下为已返回的部分结果`"
          />

          <el-card shadow="never" body-style="padding: 0">
            <el-table v-loading="auditLoading" :data="auditRows" empty-text="该区间内没有审计记录">
              <el-table-column label="服务" width="110">
                <template #default="{ row }">
                  <el-tag size="small" effect="plain">{{ serviceLabel[row.service] || row.service }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="操作人" width="100">
                <template #default="{ row }"><span class="mono">{{ row.operatorId || '-' }}</span></template>
              </el-table-column>
              <el-table-column prop="operationType" label="操作类型" min-width="180" show-overflow-tooltip />
              <el-table-column label="结果" width="100">
                <template #default="{ row }">
                  <el-tag :type="row.result === 'SUCCESS' ? 'success' : 'danger'" size="small" effect="light">
                    {{ row.result }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="时间" width="180">
                <template #default="{ row }"><span class="muted">{{ formatDateTime(row.createdAt) }}</span></template>
              </el-table-column>
              <el-table-column label="TraceId" min-width="240">
                <template #default="{ row }">
                  <span class="mono muted ellipsis">{{ row.traceId || '-' }}</span>
                </template>
              </el-table-column>
            </el-table>
          </el-card>
        </div>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="roleVisible" title="分配角色" width="480px">
      <p class="muted">用户：{{ roleTarget?.username }}</p>
      <el-checkbox-group v-model="selectedRoleCodes" class="stack">
        <el-checkbox v-for="role in roles" :key="role.roleId" :value="role.roleCode">
          <span class="mono">{{ role.roleCode }}</span>
          <span class="muted"> · {{ role.roleName }}</span>
        </el-checkbox>
      </el-checkbox-group>
      <template #footer>
        <el-button @click="roleVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingRole" @click="saveRoles">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="permVisible" title="配置角色权限" width="640px">
      <p class="muted">{{ permTarget?.roleCode }} · {{ permTarget?.roleName }}</p>
      <el-checkbox-group v-model="selectedPermIds" class="perm-grid">
        <el-checkbox v-for="perm in permissions" :key="perm.permissionId" :value="perm.permissionId">
          <span class="mono">{{ perm.permissionCode }}</span>
        </el-checkbox>
      </el-checkbox-group>
      <template #footer>
        <el-button @click="permVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingPerm" @click="savePerms">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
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

.role-tag {
  margin-right: 4px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  padding: 14px 16px;
  border-top: 1px solid var(--el-border-color-lighter);
}

.stack {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.perm-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  max-height: 420px;
  overflow: auto;
  gap: 2px 12px;
}

.ellipsis {
  display: inline-block;
  max-width: 220px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
