<script setup lang="ts">
import { ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

const account = ref('')
const password = ref('')
const error = ref('')
const loading = ref(false)

async function submit() {
  error.value = ''
  if (!account.value.trim() || !password.value) {
    error.value = '请输入账号与密码'
    return
  }
  loading.value = true
  try {
    await auth.login(account.value.trim(), password.value)
    const redirect = route.query.redirect as string | undefined
    await router.push(redirect || { name: 'dashboard' })
  } catch (err) {
    error.value = (err as Error).message || '登录失败'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth">
    <div class="auth-card card">
      <div class="auth-head">
        <span class="logo">SL</span>
        <h1>登录 AI ShortLink</h1>
        <p class="muted">短链接管理 · 访问分析 · AI 助手</p>
      </div>

      <form class="stack" @submit.prevent="submit">
        <div class="field">
          <label for="account">用户名或邮箱</label>
          <input id="account" v-model="account" autocomplete="username" placeholder="tester" />
        </div>
        <div class="field">
          <label for="password">密码</label>
          <input id="password" v-model="password" type="password" autocomplete="current-password" placeholder="至少 8 位" />
        </div>

        <div v-if="error" class="alert alert-error">{{ error }}</div>

        <button class="btn" type="submit" :disabled="loading">
          <span v-if="loading" class="spinner" />
          {{ loading ? '登录中…' : '登录' }}
        </button>
      </form>

      <p class="auth-foot muted">
        还没有账号？<RouterLink to="/register">立即注册</RouterLink>
      </p>
    </div>
  </div>
</template>

<style scoped>
.auth {
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: 24px;
  background: radial-gradient(circle at 20% 10%, #eef2ff 0, transparent 45%),
    radial-gradient(circle at 80% 90%, #e9fbf2 0, transparent 45%), var(--bg);
}

.auth-card {
  width: 100%;
  max-width: 380px;
  padding: 28px;
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.auth-head {
  display: flex;
  flex-direction: column;
  gap: 6px;
  align-items: flex-start;
}

.logo {
  display: grid;
  place-items: center;
  width: 38px;
  height: 38px;
  border-radius: 11px;
  background: linear-gradient(135deg, #4f6bff, #8a5bff);
  color: #fff;
  font-weight: 700;
  font-size: 13px;
  margin-bottom: 6px;
}

.auth-head p {
  margin: 0;
  font-size: 13px;
}

.auth-foot {
  margin: 0;
  font-size: 13px;
  text-align: center;
}
</style>
