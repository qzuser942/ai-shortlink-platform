<script setup lang="ts">
import { computed, ref } from 'vue'
import { RouterView, useRoute, useRouter } from 'vue-router'
import { ArrowDown, DataLine, Link, MagicStick, Setting, TrendCharts } from '@element-plus/icons-vue'
import { ElMessageBox } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const collapsed = ref(false)

const menus = computed(() => {
  const items = [
    { path: '/dashboard', label: '数据总览', icon: TrendCharts },
    { path: '/links', label: '短链接', icon: Link },
    { path: '/ai', label: 'AI 助手', icon: MagicStick },
    { path: '/reports', label: '运营报告', icon: DataLine }
  ]
  if (auth.isAdmin) {
    items.push({ path: '/admin', label: '管理后台', icon: Setting })
  }
  return items
})

const pageTitle = computed(() => (route.meta.title as string) || '控制台')

async function handleCommand(command: string) {
  if (command === 'logout') {
    await ElMessageBox.confirm('确认退出登录？', '提示', { type: 'warning' })
    await auth.logout()
    router.push({ name: 'login' })
  }
}
</script>

<template>
  <el-container class="shell">
    <el-aside :width="collapsed ? '72px' : '220px'" class="aside">
      <div class="brand" :class="{ mini: collapsed }">
        <span class="logo">SL</span>
        <span v-show="!collapsed" class="brand-text">
          <strong>AI ShortLink</strong>
          <small>控制台</small>
        </span>
      </div>

      <el-menu
        :default-active="route.path"
        :collapse="collapsed"
        :collapse-transition="false"
        router
        class="menu"
        background-color="transparent"
        text-color="#c3cae3"
        active-text-color="#ffffff"
      >
        <el-menu-item v-for="item in menus" :key="item.path" :index="item.path">
          <el-icon><component :is="item.icon" /></el-icon>
          <template #title>{{ item.label }}</template>
        </el-menu-item>
      </el-menu>

      <el-button class="collapse" text @click="collapsed = !collapsed">
        {{ collapsed ? '»' : '«' }}
      </el-button>
    </el-aside>

    <el-container>
      <el-header class="header">
        <div class="header-title">
          <h2>{{ pageTitle }}</h2>
          <el-tag :type="auth.isAdmin ? 'primary' : 'info'" size="small" effect="light">
            {{ auth.isAdmin ? '管理员' : '普通用户' }}
          </el-tag>
        </div>

        <el-dropdown trigger="click" @command="handleCommand">
          <span class="user">
            <el-avatar :size="28">{{ auth.displayName.slice(0, 1).toUpperCase() }}</el-avatar>
            <span class="user-name">{{ auth.displayName }}</span>
            <el-icon><ArrowDown /></el-icon>
          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item disabled>{{ auth.profile?.email || '未绑定邮箱' }}</el-dropdown-item>
              <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </el-header>

      <el-main class="main">
        <RouterView />
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.shell {
  min-height: 100vh;
}

.aside {
  position: relative;
  display: flex;
  flex-direction: column;
  background: var(--app-sidebar);
  transition: width 0.18s ease;
  overflow: hidden;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 18px 16px 12px;
  color: #fff;
}

.brand.mini {
  justify-content: center;
  padding-left: 0;
  padding-right: 0;
}

.logo {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  flex: 0 0 34px;
  border-radius: 10px;
  background: linear-gradient(135deg, #4f6bff, #8a5bff);
  font-size: 13px;
  font-weight: 700;
  letter-spacing: 0.5px;
}

.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
}

.brand-text small {
  color: #9aa3c0;
  font-size: 11.5px;
}

.menu {
  flex: 1;
  border-right: none;
}

.menu :deep(.el-menu-item) {
  margin: 4px 10px;
  border-radius: 9px;
  height: 42px;
}

.menu :deep(.el-menu-item:hover) {
  background: rgba(255, 255, 255, 0.06);
}

.menu :deep(.el-menu-item.is-active) {
  background: rgba(79, 107, 255, 0.24);
}

.collapse {
  color: #9aa3c0;
  margin: 8px 12px 14px;
}

.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 62px;
  background: #fff;
  border-bottom: 1px solid var(--el-border-color-lighter);
}

.header-title {
  display: flex;
  align-items: center;
  gap: 10px;
}

.header-title h2 {
  margin: 0;
  font-size: 18px;
  font-weight: 600;
  letter-spacing: -0.01em;
}

.user {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  color: var(--el-text-color-regular);
  outline: none;
}

.user-name {
  font-size: 13.5px;
}

.main {
  padding: 20px 22px 32px;
}
</style>
