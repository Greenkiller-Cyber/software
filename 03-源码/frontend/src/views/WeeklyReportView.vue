<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { fetchWeeklyReport } from '@/api/endpoints'
import type { WeeklyReportVO } from '@/api/types'

/**
 * 周报页。默认看"上一周"（已结束，结论稳定），也可往前翻。
 *
 * 设计取舍：本周（未结束）也能看，但页面会明确标注"数据还会变" ——
 * 周报是结论性产物，用户不该把进行中的数字当成最终结果。
 */
const MUSCLE_LABEL: Record<string, string> = {
  CHEST: '胸',
  BACK: '背',
  LEGS: '腿',
  SHOULDER: '肩',
  ARMS: '手臂',
  CORE: '核心',
}

const loading = ref(false)
const report = ref<WeeklyReportVO | null>(null)
const weekStart = ref('')

/** 最近的周一（今天所在周），用于生成可选周列表 */
function mondayOf(date: Date): Date {
  const d = new Date(date)
  const day = d.getDay() === 0 ? 7 : d.getDay()
  d.setDate(d.getDate() - (day - 1))
  return d
}

function fmt(date: Date): string {
  const y = date.getFullYear()
  const m = `${date.getMonth() + 1}`.padStart(2, '0')
  const dd = `${date.getDate()}`.padStart(2, '0')
  return `${y}-${m}-${dd}`
}

const weekOptions = computed(() => {
  const base = mondayOf(new Date())
  return Array.from({ length: 8 }, (_, i) => {
    const d = new Date(base)
    d.setDate(d.getDate() - i * 7)
    const value = fmt(d)
    return { value, label: value === fmt(base) ? `本周（${value}）` : value }
  })
})

async function load() {
  loading.value = true
  try {
    report.value = await fetchWeeklyReport(weekStart.value)
  } catch (e) {
    report.value = null
  } finally {
    loading.value = false
  }
}

function changeWeek() {
  load()
}

onMounted(() => {
  const base = mondayOf(new Date())
  const last = new Date(base)
  last.setDate(last.getDate() - 7)
  weekStart.value = fmt(last)
  load()
})

const deltaClass = computed(() => {
  const d = report.value?.tonnageDelta ?? 0
  return d > 0 ? 'delta--up' : d < 0 ? 'delta--down' : ''
})

/** 肌群柱状条的宽度：按最大容量归一，避免 0 容量时除零 */
const maxMuscleTonnage = computed(() =>
  Math.max(1, ...(report.value?.muscles ?? []).map((m) => Number(m.tonnage))),
)

function percentOf(muscle: { tonnage: number }): number {
  return Math.round((Number(muscle.tonnage) / maxMuscleTonnage.value) * 100)
}
</script>

<template>
  <div class="page">
    <div class="page__head">
      <div>
        <h2>训练周报</h2>
        <p class="page__sub">按周一 00:00 至周日 23:59 统计；已结束的周为快照，不会被补录改写。</p>
      </div>
      <div class="page__actions">
        <el-select v-model="weekStart" style="width: 190px" @change="changeWeek">
          <el-option v-for="w in weekOptions" :key="w.value" :label="w.label" :value="w.value" />
        </el-select>
        <el-button :loading="loading" @click="load">刷新</el-button>
      </div>
    </div>

    <el-empty v-if="!report && !loading" description="这一周还没有数据" />

    <template v-if="report">
      <el-alert
        v-if="!report.finalWeek"
        type="warning"
        show-icon
        :closable="false"
        title="本周还没结束"
        description="当前数字会随后续训练变化，周日之后再回来看才是最终结论。"
        style="margin-bottom: 16px"
      />

      <div class="stats">
        <el-card shadow="never" class="stat">
          <div class="stat__label">总容量</div>
          <div class="stat__value">{{ Number(report.totalTonnage).toFixed(0) }} <span>kg</span></div>
          <div class="stat__hint" :class="deltaClass">
            较上周 {{ report.tonnageDelta >= 0 ? '+' : '' }}{{ Number(report.tonnageDelta).toFixed(0) }} kg
          </div>
        </el-card>
        <el-card shadow="never" class="stat">
          <div class="stat__label">训练天数</div>
          <div class="stat__value">{{ report.trainingDays }} <span>天</span></div>
          <div class="stat__hint">共 {{ report.totalSets }} 组</div>
        </el-card>
        <el-card shadow="never" class="stat">
          <div class="stat__label">计划完成率</div>
          <div class="stat__value">
            {{ report.completionRate === null ? '—' : report.completionRate + '%' }}
          </div>
          <div class="stat__hint">
            {{ report.plannedDays > 0 ? `${report.doneDays} / ${report.plannedDays} 个训练日` : '本周没有进行中的计划' }}
          </div>
        </el-card>
        <el-card shadow="never" class="stat">
          <div class="stat__label">最佳训练日</div>
          <div class="stat__value stat__value--sm">{{ report.bestDate ?? '—' }}</div>
          <div class="stat__hint">
            {{ report.bestDate ? Number(report.bestTonnage).toFixed(0) + ' kg' : '本周还没有训练记录' }}
          </div>
        </el-card>
      </div>

      <el-card shadow="never" class="block">
        <template #header>肌群分布</template>
        <el-empty v-if="report.muscles.length === 0" description="本周没有训练记录" :image-size="60" />
        <div v-for="m in report.muscles" :key="m.muscle" class="muscle">
          <span class="muscle__name">{{ MUSCLE_LABEL[m.muscle] ?? m.muscle }}</span>
          <div class="muscle__bar">
            <div class="muscle__fill" :style="{ width: percentOf(m) + '%' }" />
          </div>
          <span class="muscle__num">{{ Number(m.tonnage).toFixed(0) }} kg · {{ m.sets }} 组</span>
        </div>
      </el-card>

      <el-card shadow="never" class="block">
        <template #header>本周建议</template>
        <ul class="advice">
          <li v-for="(a, i) in report.advice" :key="i">{{ a }}</li>
        </ul>
        <p class="hint">
          建议由规则生成（训练天数、容量环比、缺练肌群、计划完成率），不是固定文案 ——
          数字变了，建议就跟着变。
        </p>
      </el-card>
    </template>
  </div>
</template>

<style scoped>
.page__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
}
.page__head h2 {
  margin: 0 0 4px;
  font-size: 20px;
}
.page__sub {
  margin: 0;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}
.page__actions {
  display: flex;
  gap: 8px;
}
.stats {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
  gap: 12px;
  margin-bottom: 16px;
}
.stat__label {
  color: var(--el-text-color-secondary);
  font-size: 13px;
}
.stat__value {
  font-size: 26px;
  font-weight: 600;
  margin: 6px 0 2px;
}
.stat__value--sm {
  font-size: 18px;
}
.stat__value span {
  font-size: 13px;
  font-weight: 400;
  color: var(--el-text-color-secondary);
}
.stat__hint {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.delta--up {
  color: var(--el-color-success);
}
.delta--down {
  color: var(--el-color-danger);
}
.block {
  margin-bottom: 16px;
}
.muscle {
  display: grid;
  grid-template-columns: 48px 1fr 140px;
  align-items: center;
  gap: 12px;
  margin-bottom: 10px;
}
.muscle__name {
  font-size: 13px;
}
.muscle__bar {
  height: 10px;
  background: var(--el-fill-color-light);
  border-radius: 5px;
  overflow: hidden;
}
.muscle__fill {
  height: 100%;
  background: linear-gradient(90deg, var(--el-color-primary-light-3), var(--el-color-primary));
}
.muscle__num {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  text-align: right;
}
.advice {
  margin: 0;
  padding-left: 18px;
  line-height: 1.9;
}
.hint {
  margin: 12px 0 0;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>