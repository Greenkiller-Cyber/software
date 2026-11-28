<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts/core'
import { BarChart, LineChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import type { EChartsType } from 'echarts/core'
import type { TonnagePoint } from '@/api/types'

echarts.use([BarChart, LineChart, GridComponent, TooltipComponent, LegendComponent, CanvasRenderer])

const props = defineProps<{ points: TonnagePoint[] }>()

const el = ref<HTMLDivElement | null>(null)
let chart: EChartsType | null = null

function render() {
  if (!chart) return
  const dates = props.points.map((p) => p.statDate.slice(5))
  const tonnage = props.points.map((p) => Number(p.tonnage))
  const sets = props.points.map((p) => p.sets)

  chart.setOption(
    {
      tooltip: {
        trigger: 'axis',
        axisPointer: { type: 'shadow' },
        valueFormatter: (v: number) => `${v}`,
      },
      legend: { right: 0, top: 0, itemWidth: 10, itemHeight: 10 },
      grid: { left: 8, right: 8, top: 36, bottom: 4, containLabel: true },
      xAxis: {
        type: 'category',
        data: dates,
        axisTick: { show: false },
        axisLine: { lineStyle: { color: '#e5e8ef' } },
        axisLabel: { color: '#6b7688' },
      },
      yAxis: [
        {
          type: 'value',
          name: '容量 (kg)',
          nameTextStyle: { color: '#6b7688', padding: [0, 0, 0, 8] },
          splitLine: { lineStyle: { color: '#eef1f6' } },
          axisLabel: { color: '#6b7688' },
        },
        {
          type: 'value',
          name: '组数',
          nameTextStyle: { color: '#6b7688' },
          splitLine: { show: false },
          axisLabel: { color: '#6b7688' },
        },
      ],
      series: [
        {
          name: '容量',
          type: 'bar',
          data: tonnage,
          barMaxWidth: 22,
          itemStyle: { color: '#2f6fed', borderRadius: [4, 4, 0, 0] },
        },
        {
          name: '组数',
          type: 'line',
          yAxisIndex: 1,
          data: sets,
          smooth: true,
          symbolSize: 6,
          lineStyle: { width: 2, color: '#f2994a' },
          itemStyle: { color: '#f2994a' },
        },
      ],
    },
    true,
  )
}

function handleResize() {
  chart?.resize()
}

onMounted(() => {
  if (!el.value) return
  chart = echarts.init(el.value)
  render()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  chart?.dispose()
  chart = null
})

watch(() => props.points, render, { deep: true })
</script>

<template>
  <div ref="el" class="chart"></div>
</template>

<style scoped>
.chart {
  width: 100%;
  height: 320px;
}
</style>