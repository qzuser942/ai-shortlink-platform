<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts/core'
import { LineChart } from 'echarts/charts'
import {
  GridComponent,
  LegendComponent,
  TooltipComponent
} from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import type { TrendPoint } from '@/types'

echarts.use([LineChart, GridComponent, TooltipComponent, LegendComponent, CanvasRenderer])

const props = defineProps<{ points: TrendPoint[] }>()
const el = ref<HTMLDivElement | null>(null)
let chart: echarts.ECharts | null = null
let observer: ResizeObserver | null = null

function option(): echarts.EChartsCoreOption {
  const dates = props.points.map((p) => p.statDate.slice(5))
  return {
    color: ['#3b5bfd', '#12a150'],
    grid: { left: 12, right: 18, top: 44, bottom: 8, containLabel: true },
    tooltip: {
      trigger: 'axis',
      backgroundColor: 'rgba(17,22,42,0.92)',
      borderWidth: 0,
      textStyle: { color: '#fff', fontSize: 12 }
    },
    legend: {
      right: 8,
      top: 6,
      itemWidth: 10,
      itemHeight: 10,
      textStyle: { color: '#6b7385', fontSize: 12 }
    },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: dates,
      axisLine: { lineStyle: { color: '#e4e7f0' } },
      axisTick: { show: false },
      axisLabel: { color: '#98a0b3', fontSize: 11 }
    },
    yAxis: {
      type: 'value',
      splitLine: { lineStyle: { color: '#eef0f6' } },
      axisLabel: { color: '#98a0b3', fontSize: 11 }
    },
    series: [
      {
        name: 'PV',
        type: 'line',
        smooth: true,
        symbol: 'circle',
        symbolSize: 5,
        showSymbol: false,
        lineStyle: { width: 2.4 },
        areaStyle: { opacity: 0.12 },
        data: props.points.map((p) => p.pv)
      },
      {
        name: 'UV',
        type: 'line',
        smooth: true,
        symbol: 'circle',
        symbolSize: 5,
        showSymbol: false,
        lineStyle: { width: 2, type: 'dashed' },
        data: props.points.map((p) => p.uv)
      }
    ]
  }
}

function render() {
  if (!chart) {
    return
  }
  chart.setOption(option(), true)
}

onMounted(() => {
  if (!el.value) {
    return
  }
  chart = echarts.init(el.value)
  render()
  observer = new ResizeObserver(() => chart?.resize())
  observer.observe(el.value)
})

watch(() => props.points, render, { deep: true })

onBeforeUnmount(() => {
  observer?.disconnect()
  chart?.dispose()
  chart = null
})
</script>

<template>
  <div ref="el" class="chart-box" />
</template>
