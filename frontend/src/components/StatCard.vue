<script setup lang="ts">
defineProps<{
  label: string
  value: string | number
  hint?: string
  tone?: 'primary' | 'success' | 'warning' | 'default'
}>()
</script>

<template>
  <div class="stat card">
    <span class="stat-label">{{ label }}</span>
    <strong class="stat-value" :class="`tone-${tone || 'default'}`">{{ value }}</strong>
    <span v-if="hint" class="stat-hint muted">{{ hint }}</span>
  </div>
</template>

<style scoped>
.stat {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 16px 18px;
}

.stat-label {
  font-size: 13px;
  color: var(--text-muted);
}

.stat-value {
  font-size: 26px;
  font-weight: 650;
  letter-spacing: -0.02em;
}

.tone-primary {
  color: var(--primary);
}
.tone-success {
  color: var(--success);
}
.tone-warning {
  color: var(--warning);
}

.stat-hint {
  font-size: 12px;
}
</style>
