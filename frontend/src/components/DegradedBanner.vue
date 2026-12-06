<script setup lang="ts">
withDefaults(
  defineProps<{
    reason: string
    stale?: boolean
    updatedAt?: string | null
  }>(),
  { stale: false, updatedAt: null }
)

defineEmits<{ retry: [] }>()
</script>

<template>
  <div class="degraded" :class="{ stale }" role="status">
    <span class="bar" aria-hidden="true" />
    <div class="text">
      <strong>{{ stale ? '数据可能不是最新' : '服务暂不可用，以下为降级展示' }}</strong>
      <span>{{ reason }}<template v-if="updatedAt"> · 上次成功 {{ updatedAt }}</template></span>
    </div>
    <el-button size="small" @click="$emit('retry')">重试</el-button>
  </div>
</template>

<style scoped>
.degraded {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 14px;
  border: 1px solid #f0d9b5;
  border-radius: 10px;
  background: #fdf8ee;
  color: #6b4a12;
}

.degraded.stale {
  border-color: #e6e0cf;
  background: #fbfaf5;
  color: #6b5a34;
}

.bar {
  width: 3px;
  align-self: stretch;
  border-radius: 2px;
  background: #b45309;
}

.degraded.stale .bar {
  background: #a08a55;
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
