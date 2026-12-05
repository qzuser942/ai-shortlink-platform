<script setup lang="ts">
defineProps<{ open: boolean; title: string; width?: string }>()
const emit = defineEmits<{ (e: 'close'): void }>()
</script>

<template>
  <Teleport to="body">
    <div v-if="open" class="overlay" @click.self="emit('close')">
      <div class="dialog card" :style="{ width: width || '520px' }">
        <div class="dialog-head">
          <h2>{{ title }}</h2>
          <button class="close" type="button" aria-label="关闭" @click="emit('close')">×</button>
        </div>
        <div class="dialog-body">
          <slot />
        </div>
        <div v-if="$slots.footer" class="dialog-foot">
          <slot name="footer" />
        </div>
      </div>
    </div>
  </Teleport>
</template>

<style scoped>
.overlay {
  position: fixed;
  inset: 0;
  background: rgba(16, 22, 40, 0.45);
  display: grid;
  place-items: center;
  z-index: 50;
  padding: 20px;
}

.dialog {
  max-width: 100%;
  max-height: 88vh;
  display: flex;
  flex-direction: column;
}

.dialog-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 20px;
  border-bottom: 1px solid var(--border);
}

.close {
  border: none;
  background: transparent;
  font-size: 22px;
  line-height: 1;
  color: var(--text-muted);
}

.dialog-body {
  padding: 18px 20px;
  overflow: auto;
}

.dialog-foot {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  padding: 14px 20px;
  border-top: 1px solid var(--border);
}
</style>
