<script setup lang="ts">
import '@/styles/element-plus'
import { reactive, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import type { FormInstance, FormRules } from 'element-plus'
import { ElMessage } from 'element-plus'
import BrandPanel from '@/components/BrandPanel.vue'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()

const formRef = ref<FormInstance>()
const loading = ref(false)
const form = reactive({ username: '', email: '', password: '', confirm: '' })

const rules: FormRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 4, max: 32, message: '用户名 4–32 位', trigger: 'blur' }
  ],
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '邮箱格式不正确', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 8, max: 64, message: '密码 8–64 位', trigger: 'blur' }
  ],
  confirm: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        callback(value === form.password ? undefined : new Error('两次输入的密码不一致'))
      },
      trigger: 'blur'
    }
  ]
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
    await auth.register(form.username.trim(), form.email.trim(), form.password)
    ElMessage.success('注册成功，已自动登录')
    await router.push({ name: 'dashboard' })
  } catch (err) {
    ElMessage.error((err as Error).message || '注册失败')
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
        <h2>创建账号</h2>
        <p class="muted form-sub">注册后自动分配 ROLE_USER，可随时升级为管理员</p>

        <el-form
          ref="formRef"
          :model="form"
          :rules="rules"
          label-position="top"
          size="large"
          @submit.prevent="submit"
        >
          <el-form-item label="用户名" prop="username">
            <el-input v-model="form.username" placeholder="4–32 位" />
          </el-form-item>
          <el-form-item label="邮箱" prop="email">
            <el-input v-model="form.email" placeholder="you@example.com" />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input v-model="form.password" type="password" show-password placeholder="8–64 位" />
          </el-form-item>
          <el-form-item label="确认密码" prop="confirm">
            <el-input v-model="form.confirm" type="password" show-password @keyup.enter="submit" />
          </el-form-item>
          <el-button type="primary" class="submit" :loading="loading" @click="submit">
            注册并进入
          </el-button>
        </el-form>

        <p class="foot muted">
          已有账号？<RouterLink to="/login">返回登录</RouterLink>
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
  margin: 6px 0 24px;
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
