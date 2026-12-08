<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { fetchMyComments, fetchTonnage } from '@/api/endpoints'
import type { CoachCommentVO, TonnageSeries } from '@/api/types'
import TonnageChart from '@/components/TonnageChart.vue'

const router = useRouter()
const loading = ref(false)
const range = ref(14)
const series = ref<TonnageSeries | null>(null)
const comments = ref<CoachCommentVO[]>([])

function toDate(d: Date): string {
  const y = d.getFullYear()
  const m = `${d.getMonth() + 1}`.padStart(2, '0')
  const day = `${d.getDate()}`.padStart(2, '0')
  return `${y}-${m}-${day}`
}

async function load() {
  loading.value = true
  try {
    const to = new Date()
    const from = new Date()
    from.setDate(to.getDate() - (range.value - 1))
    series.value = await fetchTonnage(toDate(from), toDate(to))
  } finally {
    loading.value = false
  }
  // 点评失败不影响概览：这里单独兜住，避免一个 403 把整页打成空
  try {
    comments.value = (await fetchMyComments()).slice(0, 3)
  } catch {
    comments.value = []
  }
}

const points = computed(() => series.value?.points ?? [])
const totalTonnage = computed(() => Number(series.value?.total ?? 0))
const totalSets = computed(() => series.value?.totalSets ?? 0)
const trainedDays = computed(() => points.value.length)
const avgPerDay = computed(() =>
  trainedDays.value ? Math.round(totalTonnage.value / trainedDays.value) : 0,
)

onMounted(load)
</script>

<template>
  <div class="fm-page">
    <div class="fm-page__head">
      <div>
        <h2 class="fm-page__title">训练概览</h2>
        <p class="fm-page__desc">容量 = 重量 × 次数，按天聚合（来自 t_daily_stat）</p>
      </div>
      <el-radio-group v-model="range" @change="load">
        <el-radio-button :value="7">近 7 天</el-radio-button>
        <el-radio-button :value="14">近 14 天</el-radio-button>
        <el-radio-button :value="30">近 30 天</el-radio-button>
      </el-radio-group>
    </div>

    <div class="fm-stats">
      <div class="fm-stat">
        <div class="fm-stat__label">区间总容量</div>
        <div class="fm-stat__value">
          {{ totalTonnage.toLocaleString() }}<span class="fm-stat__unit">kg</span>
        </div>
        <div class="fm-stat__hint">近 {{ range }} 天累计</div>
      </div>
      <div class="fm-stat">
        <div class="fm-stat__label">总组数</div>
        <div class="fm-stat__value">{{ totalSets }}<span class="fm-stat__unit">组</span></div>
        <div class="fm-stat__hint">每记录一组计 1</div>
      </div>
      <div class="fm-stat">
        <div class="fm-stat__label">训练天数</div>
        <div class="fm-stat__value">{{ trainedDays }}<span class="fm-stat__unit">天</span></div>
        <div class="fm-stat__hint">区间内有记录的天数</div>
      </div>
      <div class="fm-stat">
        <div class="fm-stat__label">日均容量</div>
        <div class="fm-stat__value">
          {{ avgPerDay.toLocaleString() }}<span class="fm-stat__unit">kg</span>
        </div>
        <div class="fm-stat__hint">按有训练的天数平均</div>
      </div>
    </div>

    <div v-if="comments.length" class="fm-card">
      <div class="fm-card__head">
        教练点评
        <span class="fm-card__hint">最近 {{ comments.length }} 条</span>
      </div>
      <div class="fm-card__body">
        <div v-for="c in comments" :key="c.id" class="dash-comment">
          <div class="dash-comment__meta">
            <strong>{{ c.coachName ?? '教练' }}</strong>
            <el-tag size="small" effect="plain">{{ c.targetLabel }} #{{ c.targetId }}</el-tag>
            <el-rate
              v-if="c.rating"
              :model-value="c.rating"
              disabled
              size="small"
              class="dash-comment__rate"
            />
            <span class="dash-comment__time">{{ c.createdAt?.slice(0, 10) }}</span>
          </div>
          <p class="dash-comment__text">{{ c.content }}</p>
        </div>
      </div>
    </div>

    <div class="fm-card">
      <div class="fm-card__head">容量与组数趋势</div>
      <div v-loading="loading" class="fm-card__body">
        <TonnageChart v-if="points.length" :points="points" />
        <div v-else class="fm-empty">
          <p>这段时间还没有训练记录</p>
          <el-button type="primary" plain @click="router.push('/checkin')">去打卡</el-button>
        </div>
      </div>
    </div>
  </div>
</template>