<script setup lang="ts">
import { computed } from 'vue'
import type { TrendPoint } from '@/types'

const props = defineProps<{ points: TrendPoint[]; height?: number }>()

const height = computed(() => props.height || 180)
const width = 720
const padding = { top: 14, right: 12, bottom: 24, left: 34 }

const maxValue = computed(() => {
  const values = props.points.flatMap((p) => [p.pv, p.uv])
  return Math.max(1, ...values)
})

const plotWidth = computed(() => width - padding.left - padding.right)
const plotHeight = computed(() => height.value - padding.top - padding.bottom)

function x(index: number): number {
  if (props.points.length <= 1) {
    return padding.left + plotWidth.value / 2
  }
  return padding.left + (index / (props.points.length - 1)) * plotWidth.value
}

function y(value: number): number {
  return padding.top + plotHeight.value - (value / maxValue.value) * plotHeight.value
}

const pvPath = computed(() =>
  props.points.map((p, i) => `${i === 0 ? 'M' : 'L'}${x(i).toFixed(1)},${y(p.pv).toFixed(1)}`).join(' ')
)

const uvPath = computed(() =>
  props.points.map((p, i) => `${i === 0 ? 'M' : 'L'}${x(i).toFixed(1)},${y(p.uv).toFixed(1)}`).join(' ')
)

const labels = computed(() => {
  const step = Math.max(1, Math.ceil(props.points.length / 6))
  return props.points
    .map((p, i) => ({ text: p.statDate.slice(5), x: x(i), show: i % step === 0 }))
    .filter((item) => item.show)
})

const gridLines = computed(() => [0, 0.25, 0.5, 0.75, 1].map((ratio) => ({
  y: padding.top + plotHeight.value * ratio,
  value: Math.round(maxValue.value * (1 - ratio))
})))
</script>

<template>
  <div class="chart-wrap">
    <svg :viewBox="`0 0 ${width} ${height}`" preserveAspectRatio="none" class="chart">
      <g>
        <line
          v-for="line in gridLines"
          :key="line.y"
          :x1="padding.left"
          :x2="width - padding.right"
          :y1="line.y"
          :y2="line.y"
          stroke="#eef0f6"
          stroke-width="1"
        />
        <text
          v-for="line in gridLines"
          :key="`t-${line.y}`"
          :x="padding.left - 8"
          :y="line.y + 4"
          text-anchor="end"
          font-size="10"
          fill="#98a0b3"
        >
          {{ line.value }}
        </text>
      </g>

      <path v-if="points.length" :d="pvPath" fill="none" stroke="#3b5bfd" stroke-width="2.2" stroke-linejoin="round" />
      <path v-if="points.length" :d="uvPath" fill="none" stroke="#12a150" stroke-width="2.2" stroke-dasharray="5 4" stroke-linejoin="round" />

      <g v-for="(point, index) in points" :key="point.statDate">
        <circle :cx="x(index)" :cy="y(point.pv)" r="2.6" fill="#3b5bfd" />
        <circle :cx="x(index)" :cy="y(point.uv)" r="2.6" fill="#12a150" />
      </g>

      <text
        v-for="label in labels"
        :key="label.text"
        :x="label.x"
        :y="height - 6"
        text-anchor="middle"
        font-size="10"
        fill="#98a0b3"
      >
        {{ label.text }}
      </text>
    </svg>

    <div class="legend">
      <span><i class="dot pv" />PV</span>
      <span><i class="dot uv" />UV</span>
    </div>
  </div>
</template>

<style scoped>
.chart-wrap {
  position: relative;
  width: 100%;
}

.chart {
  width: 100%;
  height: auto;
  display: block;
}

.legend {
  position: absolute;
  top: 4px;
  right: 8px;
  display: flex;
  gap: 14px;
  font-size: 12px;
  color: var(--text-muted);
}

.legend span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  display: inline-block;
}

.dot.pv {
  background: #3b5bfd;
}

.dot.uv {
  background: #12a150;
}
</style>
