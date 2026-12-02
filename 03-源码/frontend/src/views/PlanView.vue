<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { abandonPlan, fetchCurrentPlan, fetchTemplates, generatePlan } from '@/api/endpoints'
import type { PlanDayVO, PlanVO, TemplateVO } from '@/api/types'

const loading = ref(false)
const generating = ref(false)
const plan = ref<PlanVO | null>(null)
const templates = ref<TemplateVO[]>([])
const activeWeek = ref(1)

const GOAL_LABEL: Record<string, string> = {
  HYPERTROPHY: '增肌',
  FAT_LOSS: '减脂',
  STRENGTH: '力量',
  ENDURANCE: '耐力',
  GENERAL: '综合',
}

const STATUS_LABEL: Record<string, string> = {
  DRAFT: '草稿',
  ACTIVE: '进行中',
  COMPLETED: '已完成',
  ABORTED: '已放弃',
}

const weeks = computed(() => {
  const total = plan.value?.totalWeeks ?? 0
  return Array.from({ length: total }, (_, i) => i + 1)
})

/** 只渲染当前选中的那一周：4 周 12 个训练日一次性铺开太长 */
const daysOfWeek = computed<PlanDayVO[]>(() =>
  (plan.value?.days ?? []).filter((d) => d.weekIndex === activeWeek.value),
)

const totalItems = computed(() =>
  (plan.value?.days ?? []).reduce((sum, d) => sum + d.items.length, 0),
)

async function load() {
  loading.value = true
  try {
    plan.value = await fetchCurrentPlan()
    activeWeek.value = plan.value.currentWeek || 1
  } catch {
    // 404 = 没有进行中的计划，这是正常状态，不是错误
    plan.value = null
  } finally {
    loading.value = false
  }
}

async function loadTemplates() {
  try {
    templates.value = await fetchTemplates()
  } catch {
    templates.value = []
  }
}

async function handleGenerate() {
  generating.value = true
  try {
    const created = await generatePlan()
    plan.value = created
    activeWeek.value = created.currentWeek || 1
    ElMessage.success(`计划已生成：${created.totalWeeks} 周 / ${created.days.length} 个训练日`)
  } catch {
    // 409（已有进行中的计划）等错误已由拦截器提示
    await load()
  } finally {
    generating.value = false
  }
}

async function handleAbandon() {
  if (!plan.value) return
  try {
    await ElMessageBox.confirm(
      '放弃后这份计划不再计入进度，历史打卡记录仍保留。确认放弃？',
      '放弃计划',
      { confirmButtonText: '放弃', cancelButtonText: '取消', type: 'warning' },
    )
  } catch {
    return
  }
  try {
    await abandonPlan(plan.value.id)
    ElMessage.success('已放弃，可以重新生成')
    await load()
  } catch {
    await load()
  }
}

function formatDate(value: string) {
  return value?.slice(5) ?? ''
}

onMounted(async () => {
  await Promise.all([load(), loadTemplates()])
})
</script>

<template>
  <div class="fm-page" v-loading="loading">
    <div class="fm-page__head">
      <div>
        <h2 class="fm-page__title">训练计划</h2>
        <p class="fm-page__desc">
          按训练目标与器械条件生成 4 周计划；计划内容在生成时快照，模板改版不影响已生成的计划
        </p>
      </div>
      <div v-if="plan" class="plan-actions">
        <el-button plain @click="handleAbandon">放弃计划</el-button>
      </div>
      <el-button v-else type="primary" :loading="generating" @click="handleGenerate">
        生成 4 周计划
      </el-button>
    </div>

    <!-- 有计划 -->
    <template v-if="plan">
      <div class="plan-head">
        <div class="plan-head__main">
          <span class="plan-head__goal">{{ GOAL_LABEL[plan.goal] ?? plan.goal }}</span>
          <el-tag :type="plan.status === 'ACTIVE' ? 'success' : 'info'" size="small">
            {{ STATUS_LABEL[plan.status] ?? plan.status }}
          </el-tag>
        </div>
        <div class="plan-head__meta">
          <span>开始 {{ plan.startDate }}</span>
          <span>·</span>
          <span>{{ plan.totalWeeks }} 周 / {{ plan.days.length }} 练 / {{ totalItems }} 个动作项</span>
          <span>·</span>
          <span>第 {{ plan.currentWeek }} 周</span>
        </div>
      </div>

      <el-tabs v-model="activeWeek" class="week-tabs">
        <el-tab-pane v-for="w in weeks" :key="w" :label="`第 ${w} 周`" :name="w">
          <div class="day-list">
            <div v-for="day in daysOfWeek" :key="day.planDate" class="fm-card day-card">
              <div class="day-card__head">
                <div>
                  <span class="day-card__date">{{ formatDate(day.planDate) }}</span>
                  <span class="day-card__focus">{{ day.focus }}</span>
                </div>
                <span class="day-card__count">{{ day.items.length }} 个动作</span>
              </div>
              <el-table :data="day.items" size="small" :show-header="true" class="day-table">
                <el-table-column prop="name" label="动作" min-width="140" />
                <el-table-column label="组 × 次" width="110">
                  <template #default="{ row }">{{ row.sets }} × {{ row.reps }}</template>
                </el-table-column>
                <el-table-column label="组间休息" width="100">
                  <template #default="{ row }">{{ row.restSec }}s</template>
                </el-table-column>
              </el-table>
            </div>
            <el-empty v-if="!daysOfWeek.length" description="这一周没有安排训练日" />
          </div>
        </el-tab-pane>
      </el-tabs>
    </template>

    <!-- 没有计划 -->
    <template v-else>
      <div class="fm-card empty-card">
        <h3 class="empty-card__title">还没有进行中的计划</h3>
        <p class="empty-card__desc">
          计划会根据档案里的训练目标（增肌 / 减脂）和可用器械，从已上架的模板里挑一套，
          再排成 4 周的训练日。生成后可以随时放弃重来。
        </p>
        <el-button type="primary" :loading="generating" @click="handleGenerate">
          生成 4 周计划
        </el-button>
      </div>

      <div v-if="templates.length" class="fm-card">
        <div class="fm-card__head">可用模板（{{ templates.length }}）</div>
        <div class="fm-card__body">
          <el-table :data="templates" size="small">
            <el-table-column prop="name" label="模板" min-width="200" />
            <el-table-column label="目标" width="100">
              <template #default="{ row }">{{ GOAL_LABEL[row.goal] ?? row.goal }}</template>
            </el-table-column>
            <el-table-column label="每周练" width="100">
              <template #default="{ row }">{{ row.daysPerWeek }} 天</template>
            </el-table-column>
          </el-table>
          <p class="fm-hint">
            模板由教练编排、管理员审核上架；生成计划时只会用「已发布」状态的模板。
          </p>
        </div>
      </div>
    </template>
  </div>
</template>

<style scoped>
.plan-actions {
  display: flex;
  gap: 8px;
}

.plan-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  padding: 14px 16px;
  margin-bottom: 8px;
  background: #fff;
  border: 1px solid var(--fm-border);
  border-radius: var(--fm-radius);
}

.plan-head__main {
  display: flex;
  align-items: center;
  gap: 10px;
}

.plan-head__goal {
  font-size: 16px;
  font-weight: 650;
}

.plan-head__meta {
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--fm-text-secondary);
  font-size: 13px;
}

.week-tabs {
  background: transparent;
}

.day-list {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
  gap: 12px;
}

.day-card {
  padding: 14px 16px;
}

.day-card__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 8px;
}

.day-card__date {
  margin-right: 8px;
  font-weight: 650;
}

.day-card__focus {
  color: var(--fm-text-secondary);
  font-size: 13px;
}

.day-card__count {
  color: #98a2b3;
  font-size: 12px;
}

.day-table :deep(th) {
  background: #fafbfc;
}

.empty-card {
  padding: 28px;
  text-align: center;
}

.empty-card__title {
  margin: 0 0 8px;
  font-size: 16px;
}

.empty-card__desc {
  max-width: 560px;
  margin: 0 auto 16px;
  color: var(--fm-text-secondary);
  line-height: 1.7;
}

.fm-hint {
  margin: 10px 0 0;
  color: #98a2b3;
  font-size: 12px;
}
</style>