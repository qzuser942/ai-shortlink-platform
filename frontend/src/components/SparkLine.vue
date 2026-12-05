<script setup lang="ts">
import { computed } from 'vue'

const props = defineProps<{
  values: number[]
  color?: string
  height?: number
}>()

const width = 120
const h = computed(() => props.height || 32)
const stroke = computed(() => props.color || 'var(--accent)')

const points = computed(() => {
  const data = props.values.length ? props.values : [0, 0]
  const max = Math.max(...data)
  const min = Math.min(...data)
  const span = max - min || 1
  const step = width / Math.max(1, data.length - 1)
  return data
    .map((value, index) => {
      const x = index * step
      const y = h.value - 3 - ((value - min) / span) * (h.value - 6)
      return `${x.toFixed(1)},${y.toFixed(1)}`
    })
    .join(' ')
})

const area = computed(() => `0,${h.value} ${points.value} ${width},${h.value}`)
</script>

<template>
  <svg :viewBox="`0 0 ${width} ${h}`" class="spark" preserveAspectRatio="none" aria-hidden="true">
    <polygon :points="area" :fill="stroke" opacity="0.08" />
    <polyline
      :points="points"
      fill="none"
      :stroke="stroke"
      stroke-width="1.6"
      stroke-linecap="round"
      stroke-linejoin="round"
    />
  </svg>
</template>

<style scoped>
.spark {
  width: 100%;
  height: 100%;
  display: block;
  overflow: visible;
}
</style>
