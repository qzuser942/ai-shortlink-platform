<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts/core'
import { LineChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import type { TrendPoint } from '@/types'

echarts.use([LineChart, GridComponent, TooltipComponent, LegendComponent, CanvasRenderer])

const props = defineProps<{ points: TrendPoint[] }>()
const el = ref<HTMLDivElement | null>(null)
let chart: echarts.ECharts | null = null
let observer: ResizeObserver | null = null

const PV = '#0d9488'
const UV = '#d97706'

function option(): echarts.EChartsCoreOption {
  return {
    color: [PV, UV],
    animationDuration: 520,
    animationEasing: 'cubicOut',
    grid: { left: 6, right: 14, top: 40, bottom: 4, containLabel: true },
    tooltip: {
      trigger: 'axis',
      backgroundColor: 'rgba(18,20,26,0.94)',
      borderWidth: 0,
      padding: [10, 12],
      textStyle: { color: '#fff', fontSize: 12 },
      axisPointer: {
        type: 'line',
        lineStyle: { color: '#c9ccd4', type: 'dashed' }
      },
      valueFormatter: (value: unknown) => Number(value).toLocaleString()
    },
    legend: {
      right: 4,
      top: 4,
      itemWidth: 8,
      itemHeight: 8,
      itemGap: 16,
      icon: 'roundRect',
      textStyle: { color: '#7b8494', fontSize: 12 }
    },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: props.points.map((p) => p.statDate.slice(5)),
      axisLine: { lineStyle: { color: '#e7e8ec' } },
      axisTick: { show: false },
      axisLabel: { color: '#98a0ae', fontSize: 11, margin: 12 }
    },
    yAxis: {
      type: 'value',
      splitNumber: 4,
      splitLine: { lineStyle: { color: '#f0f1f4', type: 'dashed' } },
      axisLabel: { color: '#98a0ae', fontSize: 11 }
    },
    series: [
      {
        name: 'PV',
        type: 'line',
        smooth: 0.35,
        showSymbol: false,
        symbol: 'circle',
        symbolSize: 6,
        lineStyle: { width: 2.4, color: PV },
        itemStyle: { color: PV, borderWidth: 2, borderColor: '#fff' },
        emphasis: { focus: 'series', scale: 1.4 },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(13,148,136,0.18)' },
            { offset: 1, color: 'rgba(13,148,136,0.01)' }
          ])
        },
        data: props.points.map((p) => p.pv)
      },
      {
        name: 'UV',
        type: 'line',
        smooth: 0.35,
        showSymbol: false,
        symbol: 'circle',
        symbolSize: 6,
        lineStyle: { width: 2, color: UV, type: 'dashed' },
        itemStyle: { color: UV, borderWidth: 2, borderColor: '#fff' },
        emphasis: { focus: 'series', scale: 1.4 },
        data: props.points.map((p) => p.uv)
      }
    ]
  }
}

function render() {
  chart?.setOption(option(), true)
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

<style scoped>
.chart-box {
  width: 100%;
  height: 300px;
}
</style>
