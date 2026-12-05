<script setup lang="ts">
import { computed, ref } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const collapsed = ref(false)

const navItems = computed(() => {
  const items = [
    { name: 'dashboard', label: '数据总览', icon: '◧' },
    { name: 'links', label: '短链接', icon: '🔗' },
    { name: 'ai', label: 'AI 助手', icon: '✦' },
    { name: 'reports', label: '运营报告', icon: '▤' }
  ]
  if (auth.isAdmin) {
    items.push({ name: 'admin', label: '管理后台', icon: '⚙' })
  }
  return items
})

const pageTitle = computed(() => (route.meta.title as string) || '控制台')

async function handleLogout() {
  await auth.logout()
  router.push({ name: 'login' })
}
</script>

<template>
  <div class="shell" :class="{ collapsed }">
    <aside class="sidebar">
      <div class="brand">
        <span class="logo">SL</span>
        <div v-show="!collapsed" class="brand-text">
          <strong>AI ShortLink</strong>
          <span class="muted">控制台</span>
        </div>
      </div>

      <nav class="nav">
        <RouterLink
          v-for="item in navItems"
          :key="item.name"
          :to="{ name: item.name }"
          class="nav-item"
          active-class="active"
        >
          <span class="nav-icon">{{ item.icon }}</span>
          <span v-show="!collapsed">{{ item.label }}</span>
        </RouterLink>
      </nav>

      <button class="collapse-btn" type="button" @click="collapsed = !collapsed">
        {{ collapsed ? '»' : '«' }}
      </button>
    </aside>

    <div class="main">
      <header class="topbar">
        <h1>{{ pageTitle }}</h1>
        <div class="row">
          <span class="badge" :class="auth.isAdmin ? 'badge-primary' : ''">
            {{ auth.isAdmin ? '管理员' : '用户' }}
          </span>
          <span class="muted">{{ auth.displayName }}</span>
          <button class="btn btn-ghost btn-sm" type="button" @click="handleLogout">退出</button>
        </div>
      </header>

      <main class="content">
        <RouterView />
      </main>
    </div>
  </div>
</template>

<style scoped>
.shell {
  display: grid;
  grid-template-columns: 216px 1fr;
  min-height: 100vh;
  transition: grid-template-columns 0.18s ease;
}

.shell.collapsed {
  grid-template-columns: 76px 1fr;
}

.sidebar {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 18px;
  padding: 18px 14px;
  background: #11162a;
  color: #e7eaf6;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 4px 6px;
}

.logo {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: linear-gradient(135deg, #4f6bff, #8a5bff);
  font-weight: 700;
  font-size: 13px;
  letter-spacing: 0.5px;
}

.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.25;
}

.brand-text .muted {
  color: #9aa3c0;
  font-size: 12px;
}

.nav {
  display: flex;
  flex-direction: column;
  gap: 4px;
  flex: 1;
}

.nav-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 9px;
  color: #c3cae3;
  font-size: 13.5px;
  transition: background 0.15s, color 0.15s;
}

.nav-item:hover {
  background: rgba(255, 255, 255, 0.06);
  color: #fff;
}

.nav-item.active {
  background: rgba(79, 107, 255, 0.22);
  color: #fff;
}

.nav-icon {
  width: 18px;
  text-align: center;
}

.collapse-btn {
  align-self: flex-end;
  width: 28px;
  height: 28px;
  border-radius: 8px;
  border: 1px solid rgba(255, 255, 255, 0.16);
  background: transparent;
  color: #c3cae3;
}

.main {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 16px 26px;
  background: var(--surface);
  border-bottom: 1px solid var(--border);
}

.content {
  padding: 22px 26px 40px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}
</style>
