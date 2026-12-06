<script setup lang="ts">
import { computed } from 'vue'

const props = withDefaults(
  defineProps<{
    value: number | null | undefined
    reason?: string
    suffix?: string
  }>(),
  { reason: '数据未取到', suffix: '' }
)

const text = computed(() => {
  if (props.value === null || props.value === undefined || Number.isNaN(props.value)) {
    return '—'
  }
  return `${props.value.toLocaleString()}${props.suffix}`
})
</script>

<template>
  <span class="stat-value" :class="{ missing: text === '—' }" :title="text === '—' ? reason : undefined">
    {{ text }}
  </span>
</template>

<style scoped>
.stat-value {
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.02em;
}

.stat-value.missing {
  color: var(--el-text-color-placeholder, #a2a9b6);
}
</style>
