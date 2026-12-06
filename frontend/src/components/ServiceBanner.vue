<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'

/**
 * 全局降级提示：任何接口出现网络错误或 5xx 时由 http 层广播，
 * 这里统一展示「服务不可用 / 数据可能不完整」，并给出重试入口。
 */
const visible = ref(false)
const message = ref('')
const at = ref('')

function onDegraded(event: Event) {
  const detail = (event as CustomEvent<{ code: string; message: string }>).detail
  message.value = `${detail.code} · ${detail.message}`
  at.value = new Date().toLocaleTimeString('zh-CN', { hour12: false })
  visible.value = true
}

function retry() {
  visible.value = false
  location.reload()
}

onMounted(() => window.addEventListener('aislp:degraded', onDegraded as EventListener))
onBeforeUnmount(() => window.removeEventListener('aislp:degraded', onDegraded as EventListener))
</script>

<template>
  <div v-if="visible" class="svc" role="status">
    <span class="bar" aria-hidden="true" />
    <div class="text">
      <strong>服务暂不可用，页面已降级</strong>
      <span>{{ message }}<template v-if="at"> · {{ at }}</template>；数值将显示为「—」，操作可能失败</span>
    </div>
    <el-button size="small" @click="retry">重试</el-button>
    <el-button size="small" text @click="visible = false">忽略</el-button>
  </div>
</template>

<style scoped>
.svc {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 14px;
  padding: 10px 14px;
  border: 1px solid #f0d9b5;
  border-radius: 10px;
  background: #fdf8ee;
  color: #6b4a12;
}

.bar {
  width: 3px;
  align-self: stretch;
  border-radius: 2px;
  background: #b45309;
}

.text {
  display: flex;
  flex-direction: column;
  gap: 2px;
  flex: 1;
  min-width: 0;
}

.text strong {
  font-size: 13px;
  font-weight: 600;
}

.text span {
  font-size: 12px;
  opacity: 0.86;
}
</style>
