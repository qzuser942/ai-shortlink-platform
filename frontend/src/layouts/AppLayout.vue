<script setup lang="ts">
import '@/styles/element-plus'
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import ServiceBanner from '@/components/ServiceBanner.vue'
import { RouterView, useRoute, useRouter } from 'vue-router'
import {
  ArrowDown,
  DataLine,
  Link,
  MagicStick,
  Search,
  Setting,
  TrendCharts
} from '@element-plus/icons-vue'
import { ElMessageBox } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const collapsed = ref(false)
const paletteOpen = ref(false)
const paletteQuery = ref('')

const navGroups = computed(() => {
  const groups = [
    {
      title: '工作台',
      items: [
        { path: '/app/dashboard', label: '数据总览', desc: 'PV / UV / 趋势', icon: TrendCharts },
        { path: '/app/links', label: '短链接', desc: '创建与管理', icon: Link }
      ]
    },
    {
      title: '智能',
      items: [
        { path: '/app/ai', label: 'AI 助手', desc: '对话与建链建议', icon: MagicStick },
        { path: '/app/reports', label: '运营报告', desc: '周期复盘', icon: DataLine }
      ]
    }
  ]
  if (auth.isAdmin) {
    groups.push({
      title: '治理',
      items: [{ path: '/app/admin', label: '管理后台', desc: '用户 / 角色 / 审计', icon: Setting }]
    })
  }
  return groups
})

const allItems = computed(() => navGroups.value.flatMap((g) => g.items))

const filteredItems = computed(() => {
  const keyword = paletteQuery.value.trim().toLowerCase()
  if (!keyword) {
    return allItems.value
  }
  return allItems.value.filter(
    (item) =>
      item.label.toLowerCase().includes(keyword) || item.path.toLowerCase().includes(keyword)
  )
})

const currentTitle = computed(() => (route.meta.title as string) || '控制台')
const currentDesc = computed(
  () => allItems.value.find((item) => route.path.startsWith(item.path))?.desc || ''
)

function isActive(path: string) {
  return route.path === path || route.path.startsWith(`${path}/`)
}

function openPalette() {
  paletteOpen.value = true
  paletteQuery.value = ''
}

function go(path: string) {
  paletteOpen.value = false
  router.push(path)
}

function onKeydown(event: KeyboardEvent) {
  if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === 'k') {
    event.preventDefault()
    paletteOpen.value = !paletteOpen.value
    paletteQuery.value = ''
  }
}

async function handleCommand(command: string) {
  if (command === 'logout') {
    await ElMessageBox.confirm('确认退出当前账号？', '退出登录', {
      type: 'warning',
      confirmButtonText: '退出'
    })
    await auth.logout()
    router.push({ name: 'login' })
  }
}

onMounted(() => window.addEventListener('keydown', onKeydown))
onBeforeUnmount(() => window.removeEventListener('keydown', onKeydown))
</script>

<template>
  <el-container class="shell">
    <el-aside :width="collapsed ? '76px' : '236px'" class="aside">
      <div class="brand" :class="{ mini: collapsed }">
        <span class="mark">SL</span>
        <span v-show="!collapsed" class="brand-text">
          <strong>ShortLink</strong>
          <small>AI Console</small>
        </span>
      </div>

      <nav class="nav">
        <div v-for="group in navGroups" :key="group.title" class="nav-group">
          <p v-show="!collapsed" class="nav-title">{{ group.title }}</p>
          <el-tooltip
            v-for="item in group.items"
            :key="item.path"
            :content="item.label"
            placement="right"
            :disabled="!collapsed"
          >
            <RouterLink :to="item.path" class="nav-item" :class="{ active: isActive(item.path) }">
              <el-icon class="nav-icon"><component :is="item.icon" /></el-icon>
              <span v-show="!collapsed" class="nav-label">{{ item.label }}</span>
              <span v-show="!collapsed && isActive(item.path)" class="nav-marker" />
            </RouterLink>
          </el-tooltip>
        </div>
      </nav>

      <div class="aside-foot">
        <button v-show="!collapsed" class="search-trigger" type="button" @click="openPalette">
          <el-icon><Search /></el-icon>
          <span>快速跳转</span>
          <kbd>⌘K</kbd>
        </button>
        <el-button class="collapse" text @click="collapsed = !collapsed">
          {{ collapsed ? '»' : '«' }}
        </el-button>
      </div>
    </el-aside>

    <el-container class="body">
      <el-header class="header">
        <div class="crumb">
          <span class="crumb-root">控制台</span>
          <span class="crumb-sep">/</span>
          <span class="crumb-current">{{ currentTitle }}</span>
          <span v-if="currentDesc" class="crumb-desc">{{ currentDesc }}</span>
        </div>

        <div class="header-right">
          <el-button class="search-btn" text @click="openPalette">
            <el-icon><Search /></el-icon>
            <span class="hide-sm">搜索</span>
            <kbd>⌘K</kbd>
          </el-button>

          <el-dropdown trigger="click" @command="handleCommand">
            <span class="user">
              <el-avatar :size="28" class="avatar">
                {{ auth.displayName.slice(0, 1).toUpperCase() }}
              </el-avatar>
              <span class="user-meta">
                <strong>{{ auth.displayName }}</strong>
                <small>{{ auth.isAdmin ? '管理员' : '普通用户' }}</small>
              </span>
              <el-icon class="chev"><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled>{{ auth.profile?.email || '未绑定邮箱' }}</el-dropdown-item>
                <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <el-main class="main">
        <ServiceBanner />
        <RouterView v-slot="{ Component }">
          <Transition name="page" mode="out-in">
            <component :is="Component" />
          </Transition>
        </RouterView>
      </el-main>
    </el-container>

    <!-- 命令面板 -->
    <el-dialog v-model="paletteOpen" width="520px" :show-close="false" class="palette" append-to-body>
      <el-input
        v-model="paletteQuery"
        size="large"
        placeholder="搜索页面或功能…"
        :prefix-icon="Search"
        autofocus
        @keyup.esc="paletteOpen = false"
      />
      <div class="palette-list">
        <button
          v-for="item in filteredItems"
          :key="item.path"
          type="button"
          class="palette-item"
          @click="go(item.path)"
        >
          <el-icon><component :is="item.icon" /></el-icon>
          <span class="palette-label">{{ item.label }}</span>
          <span class="palette-desc">{{ item.desc }}</span>
          <kbd>↵</kbd>
        </button>
        <p v-if="!filteredItems.length" class="palette-empty">没有匹配项</p>
      </div>
    </el-dialog>
  </el-container>
</template>

<style scoped>
.shell {
  min-height: 100vh;
  background: var(--paper);
}

.aside {
  display: flex;
  flex-direction: column;
  background: var(--surface);
  border-right: 1px solid var(--line);
  transition: width var(--dur-2) var(--ease-out);
  overflow: hidden;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 18px 16px 14px;
}

.brand.mini {
  justify-content: center;
  padding-inline: 0;
}

.mark {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  flex: 0 0 32px;
  border-radius: 9px;
  background: var(--ink);
  color: #fff;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.04em;
  position: relative;
}

.mark::after {
  content: "";
  position: absolute;
  right: -2px;
  bottom: -2px;
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: var(--accent);
  border: 2px solid var(--surface);
}

.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
}

.brand-text strong {
  font-size: 14.5px;
  letter-spacing: -0.01em;
}

.brand-text small {
  font-size: 11px;
  color: var(--muted);
  letter-spacing: 0.06em;
  text-transform: uppercase;
}

.nav {
  flex: 1;
  padding: 4px 10px;
  overflow-y: auto;
}

.nav-group + .nav-group {
  margin-top: 14px;
}

.nav-title {
  margin: 0 0 6px;
  padding: 0 10px;
  font-size: 11px;
  color: var(--muted);
  letter-spacing: 0.08em;
  text-transform: uppercase;
}

.nav-item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  height: 38px;
  padding: 0 10px;
  margin-bottom: 2px;
  border-radius: 9px;
  color: var(--ink-2);
  font-size: 13.5px;
  transition: background var(--dur-1) var(--ease-out),
    color var(--dur-1) var(--ease-out);
}

.nav-item:hover {
  background: var(--paper-2);
  color: var(--ink);
}

.nav-item.active {
  background: var(--accent-weak);
  color: var(--accent-ink);
  font-weight: 600;
}

.nav-icon {
  width: 18px;
  font-size: 16px;
}

.nav-marker {
  position: absolute;
  right: 10px;
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--accent);
}

.aside-foot {
  padding: 10px 12px 14px;
  display: flex;
  flex-direction: column;
  gap: 6px;
  border-top: 1px solid var(--line);
}

.search-trigger {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  height: 34px;
  padding: 0 10px;
  border: 1px solid var(--line);
  border-radius: 8px;
  background: var(--paper);
  color: var(--muted);
  font-size: 12.5px;
  cursor: pointer;
  transition: border-color var(--dur-1) var(--ease-out),
    background var(--dur-1) var(--ease-out);
}

.search-trigger:hover {
  background: var(--surface);
  border-color: var(--line-strong);
}

kbd {
  margin-left: auto;
  padding: 1px 5px;
  border: 1px solid var(--line);
  border-bottom-width: 2px;
  border-radius: 5px;
  background: var(--surface);
  font-family: inherit;
  font-size: 10.5px;
  color: var(--muted);
}

.collapse {
  color: var(--muted);
  align-self: flex-end;
}

.body {
  min-width: 0;
}

.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 58px;
  padding: 0 24px;
  background: rgba(255, 255, 255, 0.86);
  backdrop-filter: saturate(180%) blur(8px);
  border-bottom: 1px solid var(--line);
  position: sticky;
  top: 0;
  z-index: 10;
}

.crumb {
  display: flex;
  align-items: baseline;
  gap: 8px;
  font-size: 13px;
  min-width: 0;
}

.crumb-root {
  color: var(--muted);
}

.crumb-sep {
  color: var(--line-strong);
}

.crumb-current {
  font-size: 15px;
  font-weight: 600;
  color: var(--ink);
  letter-spacing: -0.01em;
}

.crumb-desc {
  color: var(--muted);
  font-size: 12.5px;
  padding-left: 8px;
  border-left: 1px solid var(--line);
  margin-left: 2px;
  white-space: nowrap;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 8px;
}

.search-btn {
  color: var(--muted);
  gap: 6px;
}

.user {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 8px 4px 4px;
  border-radius: 999px;
  cursor: pointer;
  outline: none;
  transition: background var(--dur-1) var(--ease-out);
}

.user:hover {
  background: var(--paper-2);
}

.avatar {
  background: var(--ink);
  color: #fff;
  font-size: 12px;
  font-weight: 600;
}

.user-meta {
  display: flex;
  flex-direction: column;
  line-height: 1.15;
}

.user-meta strong {
  font-size: 13px;
  font-weight: 600;
}

.user-meta small {
  font-size: 11px;
  color: var(--muted);
}

.chev {
  color: var(--muted);
  font-size: 12px;
}

.main {
  padding: 22px 24px 40px;
  max-width: 1440px;
  width: 100%;
  margin: 0 auto;
}

.palette :deep(.el-dialog__header) {
  display: none;
}

.palette :deep(.el-dialog__body) {
  padding: 14px 14px 8px !important;
}

.palette-list {
  margin-top: 10px;
  max-height: 320px;
  overflow: auto;
}

.palette-item {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 10px 12px;
  border: none;
  border-radius: 9px;
  background: transparent;
  color: var(--ink-2);
  font-size: 13.5px;
  text-align: left;
  cursor: pointer;
}

.palette-item:hover {
  background: var(--accent-weak);
  color: var(--accent-ink);
}

.palette-label {
  font-weight: 500;
}

.palette-desc {
  color: var(--muted);
  font-size: 12px;
}

.palette-item kbd {
  margin-left: auto;
}

.palette-empty {
  padding: 18px;
  text-align: center;
  color: var(--muted);
  font-size: 13px;
}

@media (max-width: 720px) {
  .hide-sm,
  .user-meta {
    display: none;
  }

  .main {
    padding: 16px 14px 28px;
  }
}
</style>
