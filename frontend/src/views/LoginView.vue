<script setup lang="ts">
import { reactive, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import type { FormInstance, FormRules } from 'element-plus'
import { ElMessage } from 'element-plus'
import { Lock, User } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

const formRef = ref<FormInstance>()
const loading = ref(false)
const form = reactive({ account: '', password: '' })

const rules: FormRules = {
  account: [{ required: true, message: '请输入用户名或邮箱', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function submit() {
  if (!formRef.value) {
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  loading.value = true
  try {
    await auth.login(form.account.trim(), form.password)
    ElMessage.success('登录成功')
    await router.push((route.query.redirect as string) || { name: 'dashboard' })
  } catch (err) {
    ElMessage.error((err as Error).message || '登录失败')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth-bg">
    <el-card class="auth-card" shadow="always">
      <div class="head">
        <span class="logo">SL</span>
        <h2>登录 AI ShortLink</h2>
        <p class="muted">短链接管理 · 访问分析 · AI 助手</p>
      </div>

      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="submit">
        <el-form-item label="用户名或邮箱" prop="account">
          <el-input v-model="form.account" size="large" placeholder="tester" :prefix-icon="User" clearable />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            size="large"
            type="password"
            show-password
            placeholder="至少 8 位"
            :prefix-icon="Lock"
            @keyup.enter="submit"
          />
        </el-form-item>
        <el-button type="primary" size="large" class="submit" :loading="loading" @click="submit">
          登录
        </el-button>
      </el-form>

      <p class="foot muted">
        还没有账号？<RouterLink to="/register">立即注册</RouterLink>
      </p>
    </el-card>
  </div>
</template>

<style scoped>
.auth-card {
  width: 100%;
  max-width: 400px;
}

.head {
  display: flex;
  flex-direction: column;
  gap: 4px;
  margin-bottom: 18px;
}

.logo {
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  border-radius: 11px;
  background: linear-gradient(135deg, #4f6bff, #8a5bff);
  color: #fff;
  font-weight: 700;
  font-size: 13px;
  margin-bottom: 8px;
}

.head h2 {
  margin: 0;
  font-size: 20px;
}

.head p {
  margin: 0;
  font-size: 13px;
}

.submit {
  width: 100%;
  margin-top: 4px;
}

.foot {
  margin: 16px 0 0;
  text-align: center;
  font-size: 13px;
}
</style>
