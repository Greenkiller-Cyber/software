<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { fetchExercises, finishSession, recordSet, startSession } from '@/api/endpoints'
import type { Exercise, SessionVO } from '@/api/types'

interface LocalSet {
  setRecordId: number
  exerciseId: number
  exerciseName: string
  setIndex: number
  weightKg: number
  reps: number
  tonnage: number
  duplicated: boolean
}

const SESSION_KEY = 'fitmate.activeSession'

const exercises = ref<Exercise[]>([])
const active = ref<SessionVO | null>(null)
const records = ref<LocalSet[]>([])
const starting = ref(false)
const submitting = ref(false)
const finishing = ref(false)

const form = reactive({
  exerciseId: null as number | null,
  weightKg: 60,
  reps: 10,
  rpe: 8,
})

const totalTonnage = computed(() =>
  records.value.reduce((sum, r) => sum + (r.duplicated ? 0 : r.tonnage), 0),
)
const totalSets = computed(() => records.value.filter((r) => !r.duplicated).length)

const selectedExercise = computed(
  () => exercises.value.find((e) => e.id === form.exerciseId) ?? null,
)

/** 同一个动作下已经记了几组，下一组自动 +1 */
const nextSetIndex = computed(() => {
  if (!form.exerciseId) return 1
  const count = records.value.filter((r) => r.exerciseId === form.exerciseId).length
  return count + 1
})

/** 刷新页面后会话不丢：会话 ID 存 sessionStorage，重新进入可继续记录 */
function persist(session: SessionVO | null) {
  if (session) {
    sessionStorage.setItem(SESSION_KEY, JSON.stringify(session))
  } else {
    sessionStorage.removeItem(SESSION_KEY)
  }
}

function restore() {
  const raw = sessionStorage.getItem(SESSION_KEY)
  if (!raw) return
  try {
    const session = JSON.parse(raw) as SessionVO
    if (session.status === 'ONGOING') active.value = session
  } catch {
    sessionStorage.removeItem(SESSION_KEY)
  }
}

async function loadExercises() {
  exercises.value = await fetchExercises()
}

async function handleStart() {
  starting.value = true
  try {
    const session = await startSession()
    active.value = session
    records.value = []
    persist(session)
    ElMessage.success('训练已开始')
  } finally {
    starting.value = false
  }
}

async function handleAddSet() {
  if (!active.value) return
  if (!form.exerciseId) {
    ElMessage.warning('请先选择动作')
    return
  }
  if (form.weightKg <= 0 || form.reps <= 0) {
    ElMessage.warning('重量与次数需大于 0')
    return
  }

  submitting.value = true
  try {
    const exercise = selectedExercise.value
    // clientToken 由前端生成：同一次点击重试时复用，后端据此幂等
    const result = await recordSet(active.value.id, {
      exerciseId: form.exerciseId,
      setIndex: nextSetIndex.value,
      weightKg: form.weightKg,
      reps: form.reps,
      rpe: form.rpe,
      clientToken: crypto.randomUUID(),
    })
    records.value.unshift({
      setRecordId: result.setRecordId,
      exerciseId: form.exerciseId,
      exerciseName: exercise?.name ?? `#${form.exerciseId}`,
      setIndex: nextSetIndex.value,
      weightKg: form.weightKg,
      reps: form.reps,
      tonnage: Number(result.tonnage),
      duplicated: result.duplicated,
    })
    ElMessage.success(result.duplicated ? '该组已记录（幂等命中，未重复累加）' : '已记录一组')
  } finally {
    submitting.value = false
  }
}

async function handleFinish() {
  if (!active.value) return
  try {
    await ElMessageBox.confirm(
      `本次共 ${totalSets.value} 组、总容量 ${totalTonnage.value} kg，确认结束训练？`,
      '结束训练',
      { confirmButtonText: '结束', cancelButtonText: '继续练', type: 'info' },
    )
  } catch {
    return
  }

  finishing.value = true
  try {
    const session = await finishSession(active.value.id)
    ElMessage.success(`训练已结束，用时 ${session.durationSec ?? 0} 秒`)
    active.value = null
    records.value = []
    persist(null)
  } finally {
    finishing.value = false
  }
}

onMounted(async () => {
  restore()
  await loadExercises()
})
</script>

<template>
  <div class="fm-page">
    <div class="fm-page__head">
      <div>
        <h2 class="fm-page__title">今日打卡</h2>
        <p class="fm-page__desc">记录 → 提交 → 后端写入 Outbox → 聚合到日统计</p>
      </div>
      <el-tag v-if="active" type="success" effect="light">训练中 · 会话 #{{ active.id }}</el-tag>
      <el-tag v-else type="info" effect="light">未开始</el-tag>
    </div>

    <!-- 未开始：只显示入口，避免空表单让人误以为可以直接记 -->
    <div v-if="!active" class="fm-card start">
      <div class="start__inner">
        <div class="start__icon">+</div>
        <h3 class="start__title">开始一次训练</h3>
        <p class="start__desc">
          每个会话独立计时；训练结束后本会话不能再补记（后端会返回 409，防止事后篡改）
        </p>
        <el-button type="primary" size="large" :loading="starting" @click="handleStart">
          开始训练
        </el-button>
      </div>
    </div>

    <div v-else class="grid">
      <div class="fm-card">
        <div class="fm-card__head">记录一组</div>
        <div class="fm-card__body">
          <el-form label-position="top">
            <el-form-item label="动作">
              <el-select
                v-model="form.exerciseId"
                filterable
                placeholder="搜索或选择动作"
                style="width: 100%"
              >
                <el-option-group
                  v-for="group in ['胸部', '背部', '腿部', '肩部', '手臂', '核心']"
                  :key="group"
                  :label="group"
                >
                  <el-option
                    v-for="e in exercises.filter((x) => x.muscleGroupLabel === group)"
                    :key="e.id"
                    :label="`${e.name}（${e.equipmentLabel}）`"
                    :value="e.id"
                  />
                </el-option-group>
              </el-select>
            </el-form-item>

            <div class="row">
              <el-form-item label="重量 (kg)" class="row__item">
                <el-input-number v-model="form.weightKg" :min="0.5" :max="500" :step="2.5" />
              </el-form-item>
              <el-form-item label="次数" class="row__item">
                <el-input-number v-model="form.reps" :min="1" :max="100" />
              </el-form-item>
            </div>

            <el-form-item label="RPE（主观强度，可选）">
              <el-slider v-model="form.rpe" :min="1" :max="10" :step="1" show-stops />
            </el-form-item>

            <div class="preview">
              <span class="preview__label">本组容量</span>
              <span class="preview__value">{{ form.weightKg * form.reps }} kg</span>
              <span class="preview__hint">第 {{ nextSetIndex }} 组</span>
            </div>

            <el-button
              type="primary"
              size="large"
              class="submit"
              :loading="submitting"
              @click="handleAddSet"
            >
              记录这一组
            </el-button>
          </el-form>
        </div>
      </div>

      <div class="fm-card">
        <div class="fm-card__head">
          <span>本场记录</span>
          <span class="summary">
            {{ totalSets }} 组 · {{ totalTonnage }} kg
          </span>
        </div>
        <div class="fm-card__body">
          <el-table :data="records" size="small" :show-header="true">
            <el-table-column prop="exerciseName" label="动作" min-width="110" />
            <el-table-column prop="setIndex" label="组" width="50" />
            <el-table-column label="重量×次数" width="110">
              <template #default="{ row }">{{ row.weightKg }} × {{ row.reps }}</template>
            </el-table-column>
            <el-table-column label="容量" width="80" align="right">
              <template #default="{ row }">{{ row.tonnage }}</template>
            </el-table-column>
            <el-table-column label="状态" width="80" align="center">
              <template #default="{ row }">
                <el-tag v-if="row.duplicated" size="small" type="warning" effect="plain">
                  幂等命中
                </el-tag>
                <el-tag v-else size="small" type="success" effect="plain">已记录</el-tag>
              </template>
            </el-table-column>
            <template #empty>
              <div class="fm-empty">还没有记录，左边填一组试试</div>
            </template>
          </el-table>

          <div class="actions">
            <el-button type="danger" plain :loading="finishing" @click="handleFinish">
              结束训练
            </el-button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.start {
  display: grid;
  place-items: center;
  min-height: 300px;
}

.start__inner {
  padding: 36px 24px;
  text-align: center;
  max-width: 460px;
}

.start__icon {
  display: grid;
  place-items: center;
  width: 48px;
  height: 48px;
  margin: 0 auto 14px;
  border-radius: 50%;
  background: var(--fm-primary-soft);
  color: var(--fm-primary);
  font-size: 24px;
  line-height: 1;
}

.start__title {
  margin: 0 0 8px;
  font-size: 17px;
}

.start__desc {
  margin: 0 0 18px;
  color: var(--fm-text-secondary);
  font-size: 13px;
  line-height: 1.7;
}

.grid {
  display: grid;
  grid-template-columns: 360px minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}

.row {
  display: flex;
  gap: 16px;
}

.row__item {
  flex: 1;
}

.preview {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin: 4px 0 14px;
  padding: 10px 12px;
  background: #f7f9fc;
  border-radius: 8px;
  font-size: 13px;
}

.preview__label {
  color: var(--fm-text-secondary);
}

.preview__value {
  font-size: 18px;
  font-weight: 650;
  font-variant-numeric: tabular-nums;
}

.preview__hint {
  margin-left: auto;
  color: var(--fm-text-secondary);
}

.submit {
  width: 100%;
}

.summary {
  float: right;
  font-weight: 400;
  color: var(--fm-text-secondary);
  font-size: 13px;
}

.actions {
  margin-top: 14px;
  text-align: right;
}

@media (max-width: 1100px) {
  .grid {
    grid-template-columns: 1fr;
  }
}
</style>