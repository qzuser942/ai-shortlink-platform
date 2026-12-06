<script setup lang="ts">
import '@/styles/element-plus'
import { reactive, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import type { FormInstance, FormRules } from 'element-plus'
import { ElMessage } from 'element-plus'
import { Lock, User } from '@element-plus/icons-vue'
import BrandPanel from '@/components/BrandPanel.vue'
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
    ElMessage.success('欢迎回来')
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
    <BrandPanel />

    <section class="form-panel">
      <div class="form-wrap">
        <h2>登录控制台</h2>
        <p class="muted form-sub">使用注册邮箱或用户名继续</p>

        <el-form
          ref="formRef"
          :model="form"
          :rules="rules"
          label-position="top"
          size="large"
          @submit.prevent="submit"
        >
          <el-form-item label="账号" prop="account">
            <el-input v-model="form.account" placeholder="tester 或 you@example.com" :prefix-icon="User" clearable />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input
              v-model="form.password"
              type="password"
              show-password
              placeholder="至少 8 位"
              :prefix-icon="Lock"
              @keyup.enter="submit"
            />
          </el-form-item>
          <el-button type="primary" class="submit" :loading="loading" @click="submit">
            进入控制台
          </el-button>
        </el-form>

        <p class="foot muted">
          还没有账号？<RouterLink to="/register">创建账号</RouterLink>
        </p>
      </div>
    </section>
  </div>
</template>

<style scoped>
.auth-bg {
  grid-template-columns: minmax(0, 1.05fr) minmax(0, 0.95fr);
}

.form-panel {
  display: grid;
  place-items: center;
  padding: 32px 24px;
  background: var(--surface);
}

.form-wrap {
  width: 100%;
  max-width: 360px;
  animation: page-in var(--dur-3) var(--ease-out) both;
}

.form-wrap h2 {
  margin: 0;
  font-size: 24px;
  letter-spacing: -0.02em;
}

.form-sub {
  margin: 6px 0 26px;
  font-size: 13px;
}

.submit {
  width: 100%;
  height: 42px;
  margin-top: 4px;
}

.foot {
  margin: 20px 0 0;
  font-size: 13px;
}

@media (max-width: 960px) {
  .auth-bg {
    grid-template-columns: 1fr;
  }
}
</style>
