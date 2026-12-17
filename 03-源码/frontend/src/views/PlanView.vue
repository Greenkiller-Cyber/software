<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  abandonPlan,
  fetchCurrentPlan,
  fetchExercises,
  fetchPlanProgress,
  fetchTemplates,
  generatePlan,
  swapPlanExercise,
} from '@/api/endpoints'
import type { Exercise, PlanDayVO, PlanProgressVO, PlanVO, TemplateVO } from '@/api/types'

const loading = ref(false)
const generating = ref(false)
const plan = ref<PlanVO | null>(null)
const templates = ref<TemplateVO[]>([])
const activeWeek = ref(1)
const progress = ref<PlanProgressVO | null>(null)

// ---------------- 选模板（个性化的入口） ----------------
/** 会员点选的模板；不选就不让生成 —— "随便给一套"正是之前最被诟病的地方 */
const selectedTemplateId = ref<number | null>(null)
const goalFilter = ref<string>('')
const GOAL_TABS: { value: string; label: string }[] = [
  { value: '', label: '全部' },
  { value: 'HYPERTROPHY', label: '增肌' },
  { value: 'FAT_LOSS', label: '减脂' },
  { value: 'TONE', label: '塑形' },
  { value: 'STRENGTH', label: '力量' },
]
const filteredTemplates = computed(() =>
  goalFilter.value ? templates.value.filter((t) => t.goal === goalFilter.value) : templates.value,
)
const selectedTemplate = computed(
  () => templates.value.find((t) => t.id === selectedTemplateId.value) ?? null,
)

// ---------------- 动作替换（FR-11） ----------------
const exercises = ref<Exercise[]>([])
const swapVisible = ref(false)
const swapSaving = ref(false)
const swapDay = ref<PlanDayVO | null>(null)
const swapFrom = ref<{ exerciseId: number; name: string } | null>(null)
const swapTo = ref<number | null>(null)

/** 同肌群候选：从动作库里按原动作的肌群过滤 —— 后端也会再校验一次 */
const swapCandidates = computed<Exercise[]>(() => {
  if (!swapFrom.value) return []
  const source = exercises.value.find((e) => e.id === swapFrom.value!.exerciseId)
  if (!source) return []
  return exercises.value.filter(
    (e) => e.muscleGroup === source.muscleGroup && e.id !== source.id,
  )
})

const GOAL_LABEL: Record<string, string> = {
  HYPERTROPHY: '增肌',
  FAT_LOSS: '减脂',
  TONE: '塑形',
  STRENGTH: '力量',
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
    progress.value = await fetchPlanProgress()
  } catch {
    // 404 = 没有进行中的计划，这是正常状态，不是错误
    plan.value = null
    progress.value = null
  } finally {
    loading.value = false
  }
}

async function loadExercises() {
  try {
    exercises.value = await fetchExercises()
  } catch {
    exercises.value = []
  }
}

function openSwap(day: PlanDayVO, item: { exerciseId: number; name: string }) {
  swapDay.value = day
  swapFrom.value = item
  swapTo.value = null
  swapVisible.value = true
}

async function submitSwap() {
  if (!plan.value || !swapDay.value || !swapFrom.value || !swapTo.value) {
    ElMessage.warning('请选择要换成的动作')
    return
  }
  swapSaving.value = true
  try {
    plan.value = await swapPlanExercise(plan.value.id, {
      dayIndex: swapDay.value.dayIndex,
      fromExerciseId: swapFrom.value.exerciseId,
      toExerciseId: swapTo.value,
    })
    progress.value = await fetchPlanProgress()
    swapVisible.value = false
    ElMessage.success('已替换。组次与休息不变，历史记录不受影响')
  } catch (e: any) {
    // 400 跨肌群 / 409 该日已练过：文案由后端给出
    ElMessage.error(e?.response?.data?.message ?? '替换失败')
  } finally {
    swapSaving.value = false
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
  if (!selectedTemplateId.value) {
    ElMessage.warning('先选一套模板：不同模板的动作、组次、每周频率都不一样')
    return
  }
  generating.value = true
  try {
    const created = await generatePlan(selectedTemplateId.value)
    plan.value = created
    activeWeek.value = created.currentWeek || 1
    progress.value = await fetchPlanProgress()
    ElMessage.success(
      `已按《${created.templateName ?? '所选模板'}》生成：${created.totalWeeks} 周 / ${created.days.length} 个训练日`,
    )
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

const progressHint = computed(() => {
  const p = progress.value
  if (!p || p.completionRate === null) return ''
  const diff = p.completionRate - p.elapsedRate
  if (diff >= 5) return `领先时间进度 ${diff} 个百分点`
  if (diff <= -5) return `落后时间进度 ${Math.abs(diff)} 个百分点`
  return '与时间进度基本持平'
})

onMounted(async () => {
  await Promise.all([load(), loadTemplates(), loadExercises()])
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
      <el-button
        v-else
        type="primary"
        :loading="generating"
        :disabled="!selectedTemplateId"
        @click="handleGenerate"
      >
        用所选模板生成计划
      </el-button>
    </div>

    <!-- 有计划 -->
    <template v-if="plan">
      <div class="plan-head">
        <div class="plan-head__main">
          <span class="plan-head__goal">{{ GOAL_LABEL[plan.goal] ?? plan.goal }}</span>
          <span v-if="plan.templateName" class="plan-head__tpl">《{{ plan.templateName }}》</span>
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

      <div v-if="progress" class="fm-card progress-card">
        <div class="progress-card__head">
          <span class="fm-card__head">完成度</span>
          <span class="progress-card__hint">{{ progressHint }}</span>
        </div>
        <div class="progress-card__body">
          <div class="progress-card__nums">
            <span class="progress-card__big">{{ progress.completionRate ?? 0 }}%</span>
            <span class="progress-card__sub">
              已完成 {{ progress.done }} / {{ progress.planned }} 个训练日<template v-if="progress.skipped">
                （跳过 {{ progress.skipped }}）</template>
            </span>
          </div>
          <el-progress
            :percentage="progress.completionRate ?? 0"
            :stroke-width="10"
            :show-text="false"
            status="success"
          />
          <div class="progress-card__elapsed">
            <span>时间进度 {{ progress.elapsedRate }}%</span>
            <span>第 {{ progress.currentWeek }} / {{ progress.totalWeeks }} 周</span>
          </div>
          <div class="progress-card__weeks">
            <div
              v-for="w in progress.weeks"
              :key="w.weekIndex"
              class="progress-week"
              :class="`progress-week--${w.state.toLowerCase()}`"
            >
              <span class="progress-week__label">第 {{ w.weekIndex }} 周</span>
              <span class="progress-week__rate">{{ w.done }}/{{ w.planned }}</span>
            </div>
          </div>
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
                <el-table-column label="操作" width="80">
                  <template #default="{ row }">
                    <el-button
                      link
                      type="primary"
                      :disabled="day.status === 'DONE'"
                      @click="openSwap(day, row)"
                    >
                      换动作
                    </el-button>
                  </template>
                </el-table-column>
              </el-table>
            </div>
            <el-empty v-if="!daysOfWeek.length" description="这一周没有安排训练日" />
          </div>
        </el-tab-pane>
      </el-tabs>
    </template>

    <!-- 没有计划：先选模板，再生成 -->
    <template v-else>
      <div class="fm-card picker-card">
        <div class="picker-card__head">
          <div>
            <h3 class="picker-card__title">选一套模板，生成你的 4 周计划</h3>
            <p class="picker-card__desc">
              模板由教练编排、管理员审核上架。不同模板的动作、组次、每周频率都不同 ——
              选你练得下去的那一套，生成后内容会快照固定，模板改版不影响你。
            </p>
          </div>
          <el-radio-group v-model="goalFilter" size="small">
            <el-radio-button v-for="g in GOAL_TABS" :key="g.value" :value="g.value">
              {{ g.label }}
            </el-radio-button>
          </el-radio-group>
        </div>

        <div v-loading="!templates.length" class="template-grid">
          <button
            v-for="tpl in filteredTemplates"
            :key="tpl.id"
            type="button"
            class="template-card"
            :class="{ 'template-card--active': tpl.id === selectedTemplateId }"
            @click="selectedTemplateId = tpl.id"
          >
            <div class="template-card__top">
              <span class="template-card__goal">{{ tpl.goalLabel }}</span>
              <span class="template-card__days">{{ tpl.daysPerWeek }} 天/周</span>
            </div>
            <div class="template-card__name">{{ tpl.name }}</div>
            <p class="template-card__desc">{{ tpl.description ?? '教练还没写简介' }}</p>
            <div class="template-card__foot">
              <span>教练 {{ tpl.ownerName }}</span>
              <span>{{ tpl.itemCount }} 个动作项</span>
            </div>
          </button>
          <el-empty
            v-if="templates.length && !filteredTemplates.length"
            description="这个目标下还没有上架的模板，换个目标看看"
          />
        </div>

        <div class="picker-card__foot">
          <span class="picker-card__picked">
            <template v-if="selectedTemplate">
              已选《{{ selectedTemplate.name }}》· {{ selectedTemplate.itemCount }} 个动作项
            </template>
            <template v-else>还没选模板</template>
          </span>
          <el-button
            type="primary"
            :loading="generating"
            :disabled="!selectedTemplateId"
            @click="handleGenerate"
          >
            生成 4 周计划
          </el-button>
        </div>
      </div>
    </template>
    <el-dialog v-model="swapVisible" title="替换动作" width="480px">
      <p class="swap__note">
        只能换成<strong>同肌群</strong>的动作；组次与休息时间保持不变。
        该训练日如果已经练过，将不允许替换 —— 历史记录不可改写。
      </p>
      <el-form label-width="76px">
        <el-form-item label="原动作">
          <span>{{ swapFrom?.name }}</span>
        </el-form-item>
        <el-form-item label="换成">
          <el-select v-model="swapTo" placeholder="选择同肌群动作" style="width: 100%">
            <el-option
              v-for="e in swapCandidates"
              :key="e.id"
              :label="`${e.name}（${e.equipmentLabel}）`"
              :value="e.id"
            />
          </el-select>
          <p v-if="!swapCandidates.length" class="swap__empty">
            没有同肌群的可选动作（动作库未加载或该肌群只有一个动作）
          </p>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="swapVisible = false">取消</el-button>
        <el-button type="primary" :loading="swapSaving" @click="submitSwap">确认替换</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.progress-card {
  margin-bottom: 8px;
}

.progress-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 16px 0;
}

.progress-card__hint {
  font-size: 12px;
  color: var(--fm-text-muted, #909399);
}

.progress-card__body {
  padding: 10px 16px 16px;
}

.progress-card__nums {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin-bottom: 8px;
}

.progress-card__big {
  font-size: 26px;
  font-weight: 700;
}

.progress-card__sub {
  font-size: 13px;
  color: var(--fm-text-muted, #909399);
}

.progress-card__elapsed {
  display: flex;
  justify-content: space-between;
  margin-top: 6px;
  font-size: 12px;
  color: var(--fm-text-muted, #909399);
}

.progress-card__weeks {
  display: flex;
  gap: 8px;
  margin-top: 12px;
  flex-wrap: wrap;
}

.progress-week {
  flex: 1;
  min-width: 84px;
  border: 1px solid var(--fm-border, #ebeef5);
  border-radius: 8px;
  padding: 8px 10px;
  text-align: center;
}

.progress-week--ongoing {
  border-color: #409eff;
  background: #ecf5ff;
}

.progress-week--finished {
  border-color: #67c23a;
  background: #f0f9eb;
}

.progress-week__label {
  display: block;
  font-size: 12px;
  color: var(--fm-text-muted, #909399);
}

.progress-week__rate {
  font-size: 15px;
  font-weight: 600;
}

.swap__note {
  margin: 0 0 14px;
  font-size: 13px;
  line-height: 1.6;
  color: #606266;
}

.swap__empty {
  margin: 6px 0 0;
  font-size: 12px;
  color: #e6a23c;
}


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

.plan-head__tpl {
  font-size: 13px;
  color: var(--fm-text-secondary);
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

.picker-card {
  padding: 18px;
}

.picker-card__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.picker-card__title {
  margin: 0 0 6px;
  font-size: 16px;
}

.picker-card__desc {
  max-width: 620px;
  margin: 0;
  color: var(--fm-text-secondary);
  font-size: 13px;
  line-height: 1.7;
}

.template-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 12px;
  min-height: 120px;
}

.template-card {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 14px;
  text-align: left;
  background: #fff;
  border: 1px solid var(--fm-border);
  border-radius: 10px;
  cursor: pointer;
  transition: border-color 0.15s, box-shadow 0.15s, transform 0.15s;
  font: inherit;
  color: inherit;
}

.template-card:hover {
  border-color: #a8c7fa;
  box-shadow: 0 4px 14px rgba(64, 158, 255, 0.12);
}

.template-card--active {
  border-color: var(--fm-primary, #409eff);
  box-shadow: 0 0 0 2px rgba(64, 158, 255, 0.16);
  transform: translateY(-1px);
}

.template-card__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
}

.template-card__goal {
  padding: 1px 8px;
  border-radius: 999px;
  background: #eef4ff;
  color: #3b74d1;
  font-weight: 600;
}

.template-card__days {
  color: var(--fm-text-secondary);
}

.template-card__name {
  font-size: 15px;
  font-weight: 650;
}

.template-card__desc {
  margin: 0;
  flex: 1;
  font-size: 12px;
  line-height: 1.6;
  color: var(--fm-text-secondary);
}

.template-card__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-top: 8px;
  border-top: 1px dashed var(--fm-border);
  font-size: 12px;
  color: #98a2b3;
}

.picker-card__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid var(--fm-border);
}

.picker-card__picked {
  font-size: 13px;
  color: var(--fm-text-secondary);
}
</style>