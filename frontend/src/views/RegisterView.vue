<script setup lang="ts">
import { ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()

const username = ref('')
const email = ref('')
const password = ref('')
const confirm = ref('')
const error = ref('')
const loading = ref(false)

async function submit() {
  error.value = ''
  if (username.value.trim().length < 4) {
    error.value = '用户名至少 4 位'
    return
  }
  if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email.value)) {
    error.value = '邮箱格式不正确'
    return
  }
  if (password.value.length < 8) {
    error.value = '密码至少 8 位'
    return
  }
  if (password.value !== confirm.value) {
    error.value = '两次输入的密码不一致'
    return
  }
  loading.value = true
  try {
    await auth.register(username.value.trim(), email.value.trim(), password.value)
    await router.push({ name: 'dashboard' })
  } catch (err) {
    error.value = (err as Error).message || '注册失败'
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
        <h1>创建账号</h1>
        <p class="muted">注册后自动分配 ROLE_USER</p>
      </div>

      <form class="stack" @submit.prevent="submit">
        <div class="field">
          <label for="username">用户名</label>
          <input id="username" v-model="username" autocomplete="username" placeholder="4–32 位" />
        </div>
        <div class="field">
          <label for="email">邮箱</label>
          <input id="email" v-model="email" type="email" autocomplete="email" placeholder="you@example.com" />
        </div>
        <div class="field">
          <label for="password">密码</label>
          <input id="password" v-model="password" type="password" autocomplete="new-password" placeholder="8–64 位" />
        </div>
        <div class="field">
          <label for="confirm">确认密码</label>
          <input id="confirm" v-model="confirm" type="password" autocomplete="new-password" />
        </div>

        <div v-if="error" class="alert alert-error">{{ error }}</div>

        <button class="btn" type="submit" :disabled="loading">
          <span v-if="loading" class="spinner" />
          {{ loading ? '注册中…' : '注册并登录' }}
        </button>
      </form>

      <p class="auth-foot muted">
        已有账号？<RouterLink to="/login">返回登录</RouterLink>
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
