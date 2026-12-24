<script setup lang="ts">
import { onMounted, ref, onUnmounted, watch } from 'vue'
import { init, use, type ECharts } from 'echarts/core'
import { CalendarComponent, TooltipComponent, VisualMapComponent } from 'echarts/components'
import { HeatmapChart } from 'echarts/charts'
import { CanvasRenderer } from 'echarts/renderers'
import type { Row } from '@/types'
use([CalendarComponent, TooltipComponent, VisualMapComponent, HeatmapChart, CanvasRenderer])
const props = defineProps<{ rows: Row[] }>(),
  el = ref<HTMLDivElement>()
let chart: ECharts, observer: ResizeObserver
function draw() {
  const data = props.rows.map((r) => [String(r.dayDate).slice(0, 10), Number(r.total)])
  const today = new Date(),
    begin = new Date()
  begin.setDate(today.getDate() - (el.value!.clientWidth < 500 ? 90 : 182))
  const day = (d: Date) => d.toLocaleDateString('sv-SE')
  chart.setOption({
    tooltip: { formatter: (p: any) => p.value[0] + ' · 提交 ' + p.value[1] + ' 次' },
    visualMap: {
      show: false,
      min: 0,
      max: Math.max(3, ...props.rows.map((r) => Number(r.total))),
      inRange: { color: ['#c5e1ff', '#3896fb', '#0054bb'] },
    },
    calendar: {
      range: [day(begin), day(today)],
      top: 36,
      bottom: 8,
      left: 32,
      right: 6,
      splitLine: { show: false },
      yearLabel: { show: false },
      monthLabel: { nameMap: 'cn' },
      dayLabel: { nameMap: 'cn' },
      itemStyle: { color: '#edf3fa', borderWidth: 2, borderColor: '#fff' },
    },
    series: { type: 'heatmap', coordinateSystem: 'calendar', data },
  })
}
onMounted(() => {
  chart = init(el.value!)
  observer = new ResizeObserver(() => {
    chart.resize()
    draw()
  })
  observer.observe(el.value!)
  draw()
})
watch(() => props.rows, draw)
onUnmounted(() => {
  observer?.disconnect()
  chart?.dispose()
})
</script>
<template><div ref="el" style="height: 200px; width: 100%" aria-label="每日提交热力图" /></template>
