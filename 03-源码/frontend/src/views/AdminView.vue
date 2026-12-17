<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  batchWeeklyReports,
  createExercise,
  decideAudit,
  disableExercise,
  enableExercise,
  fetchAdminOverview,
  fetchAuditQueue,
  fetchExercises,
  updateExercise,
} from '@/api/endpoints'
import type { AdminOverviewVO, AuditQueueItemVO, Exercise, ExerciseSavePayload } from '@/api/types'

/**
 * 管理端：待审队列 + 运营看板。
 *
 * 刻意不提供任何"用户明细"入口 —— 管理员看得到规模与分布，看不到谁练了什么（§4.8 隐私合规）。
 */
const loading = ref(false)
const overview = ref<AdminOverviewVO | null>(null)
const queue = ref<AuditQueueItemVO[]>([])
const busyId = ref<number | null>(null)

/** 周报批量生成：定时任务是周一 02:00，这里给一个可手动重放的入口（幂等）。 */
const weekStart = ref('')
const batchBusy = ref(false)
const batchResult = ref<string>('')

async function runBatchReports() {
  batchBusy.value = true
  try {
    const r = await batchWeeklyReports(weekStart.value || undefined)
    batchResult.value = `${r.weekStart} ~ ${r.weekEnd} 共生成 ${r.count} 份`
    ElMessage.success('周报已生成')
  } finally {
    batchBusy.value = false
  }
}

async function load() {
  loading.value = true
  try {
    overview.value = await fetchAdminOverview()
    queue.value = await fetchAuditQueue()
  } finally {
    loading.value = false
  }
}

async function approve(row: AuditQueueItemVO) {
  await ElMessageBox.confirm(`通过后「${row.title}」将直接上架，会员可在生成计划时选用。`, '审核通过', {
    type: 'success',
    confirmButtonText: '通过并上架',
    cancelButtonText: '取消',
  })
  await doDecide(row, true, '内容完整，通过')
}

async function reject(row: AuditQueueItemVO) {
  const { value } = await ElMessageBox.prompt('驳回必须写理由，提交人会看到这段说明。', '驳回', {
    type: 'warning',
    confirmButtonText: '驳回',
    cancelButtonText: '取消',
    inputType: 'textarea',
    inputPlaceholder: '例如：动作顺序不合理，先练大肌群',
    inputValidator: (v: string) => (v && v.trim().length > 0 ? true : '理由不能为空'),
  })
  await doDecide(row, false, value)
}

async function doDecide(row: AuditQueueItemVO, pass: boolean, comment: string) {
  busyId.value = row.taskId
  try {
    await decideAudit(row.taskId, pass, comment)
    ElMessage.success(pass ? '已通过并上架' : '已驳回，版本号 +1')
    await load()
  } finally {
    busyId.value = null
  }
}

function fmt(v: string | null): string {
  return v ? v.replace('T', ' ') : '—'
}

// ---------------- 动作库管理（管理员专属） ----------------
/**
 * 动作是全局字典：模板与历史计划都按 exerciseId 引用它。
 * 所以「删除」实现为停用 —— 停用后不再出现在可选列表，但旧记录还能显示名字。
 */
const MUSCLE_OPTIONS = [
  { value: '', label: '全部肌群' },
  { value: 'CHEST', label: '胸' },
  { value: 'BACK', label: '背' },
  { value: 'LEGS', label: '腿' },
  { value: 'SHOULDER', label: '肩' },
  { value: 'ARMS', label: '手臂' },
  { value: 'CORE', label: '核心' },
]
const EQUIPMENT_OPTIONS = [
  { value: 'BARBELL', label: '杠铃' },
  { value: 'DUMBBELL', label: '哑铃' },
  { value: 'MACHINE', label: '器械' },
  { value: 'BAND', label: '弹力带' },
  { value: 'BODYWEIGHT', label: '自重' },
]

const exercises = ref<Exercise[]>([])
const exLoading = ref(false)
const exFilter = ref('')
const exBusyId = ref<number | null>(null)
const exDialog = ref(false)
const exSaving = ref(false)
const exEditingId = ref<number | null>(null)
const exForm = reactive<ExerciseSavePayload>({
  name: '',
  muscleGroup: 'CHEST',
  equipment: 'BARBELL',
  difficulty: 2,
  demoUrl: '',
  tips: '',
})

const filteredExercises = computed(() =>
  exFilter.value ? exercises.value.filter((e) => e.muscleGroup === exFilter.value) : exercises.value,
)
const disabledCount = computed(() => exercises.value.filter((e) => !e.enabled).length)

async function loadExercises() {
  exLoading.value = true
  try {
    exercises.value = await fetchExercises({ includeDisabled: true })
  } finally {
    exLoading.value = false
  }
}

function openCreateExercise() {
  exEditingId.value = null
  exForm.name = ''
  exForm.muscleGroup = 'CHEST'
  exForm.equipment = 'BARBELL'
  exForm.difficulty = 2
  exForm.demoUrl = ''
  exForm.tips = ''
  exDialog.value = true
}

function openEditExercise(row: Exercise) {
  exEditingId.value = row.id
  exForm.name = row.name
  exForm.muscleGroup = row.muscleGroup
  exForm.equipment = row.equipment
  exForm.difficulty = row.difficulty
  exForm.demoUrl = row.demoUrl ?? ''
  exForm.tips = row.tips ?? ''
  exDialog.value = true
}

async function saveExercise() {
  if (!exForm.name.trim()) {
    ElMessage.warning('动作名不能为空')
    return
  }
  exSaving.value = true
  try {
    const payload: ExerciseSavePayload = {
      name: exForm.name.trim(),
      muscleGroup: exForm.muscleGroup,
      equipment: exForm.equipment,
      difficulty: Number(exForm.difficulty) || 1,
      demoUrl: exForm.demoUrl?.trim() || null,
      tips: exForm.tips?.trim() || null,
    }
    if (exEditingId.value) {
      await updateExercise(exEditingId.value, payload)
      ElMessage.success('已保存')
    } else {
      await createExercise(payload)
      ElMessage.success('已加入动作库')
    }
    exDialog.value = false
    await loadExercises()
  } finally {
    exSaving.value = false
  }
}

async function toggleExercise(row: Exercise) {
  const disabling = row.enabled
  if (disabling) {
    await ElMessageBox.confirm(
      `停用后「${row.name}」不再出现在可选动作里，已有的模板与历史计划仍能正常显示。确定停用？`,
      '停用动作',
      { type: 'warning', confirmButtonText: '停用', cancelButtonText: '取消' },
    )
  }
  exBusyId.value = row.id
  try {
    if (disabling) {
      await disableExercise(row.id)
      ElMessage.success('已停用')
    } else {
      await enableExercise(row.id)
      ElMessage.success('已启用')
    }
    await loadExercises()
  } finally {
    exBusyId.value = null
  }
}

onMounted(async () => {
  await Promise.all([load(), loadExercises()])
})

</script>

<template>
  <div class="page">
    <div class="page__head">
      <div>
        <h2>管理后台</h2>
        <p class="page__sub">
          审核模板上架；只能看到聚合指标，看不到会员的训练明细（隐私合规）。
        </p>
      </div>
      <el-button :loading="loading" @click="load">刷新</el-button>
    </div>

    <div v-if="overview" class="stats">
      <el-card shadow="never" class="stat">
        <div class="stat__label">会员</div>
        <div class="stat__value">{{ overview.memberCount }}</div>
      </el-card>
      <el-card shadow="never" class="stat">
        <div class="stat__label">教练</div>
        <div class="stat__value">{{ overview.coachCount }}</div>
      </el-card>
      <el-card shadow="never" class="stat">
        <div class="stat__label">待审工单</div>
        <div class="stat__value" :class="{ 'stat__value--warn': overview.pendingAuditCount > 0 }">
          {{ overview.pendingAuditCount }}
        </div>
      </el-card>
      <el-card shadow="never" class="stat">
        <div class="stat__label">已上架模板</div>
        <div class="stat__value">{{ overview.publishedTemplates }}</div>
      </el-card>
      <el-card shadow="never" class="stat">
        <div class="stat__label">累计场次</div>
        <div class="stat__value">{{ overview.totalSessions }}</div>
      </el-card>
      <el-card shadow="never" class="stat">
        <div class="stat__label">累计容量</div>
        <div class="stat__value">
          {{ Number(overview.totalTonnage).toFixed(0) }} <span>kg</span>
        </div>
        <div class="stat__hint">{{ overview.totalSets }} 组 · {{ overview.notificationCount }} 条站内信</div>
      </el-card>
    </div>

    <el-card shadow="never" class="block">
      <template #header>
        <div class="card-head">
          <span>待审队列</span>
          <el-tag v-if="queue.length" type="warning" effect="plain">{{ queue.length }} 条</el-tag>
        </div>
      </template>
      <el-alert
        v-if="!queue.length"
        type="info"
        :closable="false"
        show-icon
        title="当前没有待审工单"
        description="教练在「我的模板」里点「提交审核」后，工单会出现在这里：通过即上架，驳回要写理由。"
        class="queue-empty"
      />
      <el-table v-if="queue.length" v-loading="loading" :data="queue" empty-text="没有待审工单">
        <el-table-column prop="title" label="对象" min-width="180" />
        <el-table-column prop="subtitle" label="说明" min-width="150" />
        <el-table-column label="版本" width="80">
          <template #default="{ row }">v{{ row.version ?? '—' }}</template>
        </el-table-column>
        <el-table-column label="提交时间" width="170">
          <template #default="{ row }">{{ fmt(row.submittedAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="170">
          <template #default="{ row }">
            <el-button link type="success" :loading="busyId === row.taskId" @click="approve(row)">
              通过
            </el-button>
            <el-button link type="danger" :loading="busyId === row.taskId" @click="reject(row)">
              驳回
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card shadow="never" class="block">
      <template #header>
        <div class="card-head card-head--between">
          <div class="card-head">
            <span>动作库管理</span>
            <el-tag v-if="disabledCount" type="info" effect="plain">已停用 {{ disabledCount }}</el-tag>
          </div>
          <div class="ex-actions">
            <el-select v-model="exFilter" size="small" style="width: 120px">
              <el-option v-for="m in MUSCLE_OPTIONS" :key="m.value" :label="m.label" :value="m.value" />
            </el-select>
            <el-button size="small" type="primary" @click="openCreateExercise">新增动作</el-button>
          </div>
        </div>
      </template>
      <p class="muted">
        动作库是模板的原料：教练排模板时只能从启用中的动作里选。停用而非删除，是为了让历史计划里的动作名还能显示。
      </p>
      <el-table v-loading="exLoading" :data="filteredExercises" size="small" max-height="360">
        <el-table-column prop="name" label="动作" min-width="140" />
        <el-table-column label="肌群" width="80">
          <template #default="{ row }">{{ row.muscleGroupLabel }}</template>
        </el-table-column>
        <el-table-column label="器械" width="90">
          <template #default="{ row }">{{ row.equipmentLabel }}</template>
        </el-table-column>
        <el-table-column label="难度" width="80">
          <template #default="{ row }">{{ '★'.repeat(row.difficulty) }}</template>
        </el-table-column>
        <el-table-column label="要领" min-width="200">
          <template #default="{ row }">
            <span :class="{ muted: !row.tips }">{{ row.tips ?? '未填写' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.enabled ? 'success' : 'info'" size="small" effect="light">
              {{ row.enabled ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEditExercise(row)">编辑</el-button>
            <el-button
              link
              :type="row.enabled ? 'danger' : 'success'"
              :loading="exBusyId === row.id"
              @click="toggleExercise(row)"
            >
              {{ row.enabled ? '停用' : '启用' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card shadow="never" class="block">
      <template #header>
        <div class="card-head">
          <span>周报运维</span>
          <el-tag effect="plain" type="info">幂等可重放</el-tag>
        </div>
      </template>
      <p class="muted">
        定时任务每周一 02:00 生成上一周；演示或排障时不必等到下周，这里可以指定任意一周重放。
        底层是 upsert，同一周重复执行只覆盖内容、不会重复计数。
      </p>
      <div class="batch-row">
        <el-date-picker
          v-model="weekStart"
          type="date"
          value-format="YYYY-MM-DD"
          placeholder="留空 = 上一周"
          style="width: 190px"
        />
        <el-button type="primary" :loading="batchBusy" @click="runBatchReports">生成周报</el-button>
        <span v-if="batchResult" class="batch-result">{{ batchResult }}</span>
      </div>
    </el-card>

    <el-dialog v-model="exDialog" :title="exEditingId ? '编辑动作' : '新增动作'" width="520px">
      <el-form label-width="80px">
        <el-form-item label="动作名" required>
          <el-input v-model="exForm.name" maxlength="64" show-word-limit placeholder="例如：杠铃卧推" />
        </el-form-item>
        <el-form-item label="主肌群" required>
          <el-select v-model="exForm.muscleGroup" style="width: 100%">
            <el-option v-for="m in MUSCLE_OPTIONS.filter((x) => x.value)" :key="m.value"
                       :label="m.label" :value="m.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="器械" required>
          <el-select v-model="exForm.equipment" style="width: 100%">
            <el-option v-for="e in EQUIPMENT_OPTIONS" :key="e.value" :label="e.label" :value="e.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="难度" required>
          <el-input-number v-model="exForm.difficulty" :min="1" :max="4" />
          <span class="muted diff-hint">1 = 入门，4 = 高难度</span>
        </el-form-item>
        <el-form-item label="动作要领">
          <el-input v-model="exForm.tips" type="textarea" :rows="2" maxlength="500" show-word-limit
                    placeholder="一句话说清关键点，例如：肩胛后缩下沉，杠铃落至乳线" />
        </el-form-item>
        <el-form-item label="示范链接">
          <el-input v-model="exForm.demoUrl" maxlength="255" placeholder="图片 / GIF / 视频地址，可留空" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="exDialog = false">取消</el-button>
        <el-button type="primary" :loading="exSaving" @click="saveExercise">保存</el-button>
      </template>
    </el-dialog>

    <el-card shadow="never">
      <template #header>看板口径</template>
      <p>
        八个数字来自八张表的一次聚合查询：会员/教练按角色计数，待审工单按状态，容量求和取自日聚合表
        <code>t_daily_stat</code>。
      </p>
      <p class="muted">
        一次往返而不是八次；如果其中某张表涨到千万级，这里应改成定时物化 —— 当前量级没必要。
      </p>
    </el-card>
  </div>
</template>

<style scoped>
.batch-row {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 8px;
}

.batch-result {
  color: var(--el-color-success);
  font-size: 13px;
}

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
.stats {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));
  gap: 12px;
  margin-bottom: 16px;
}
.stat__label {
  color: var(--el-text-color-secondary);
  font-size: 13px;
}
.stat__value {
  font-size: 24px;
  font-weight: 600;
  margin-top: 4px;
}
.stat__value span {
  font-size: 13px;
  font-weight: 400;
  color: var(--el-text-color-secondary);
}
.stat__value--warn {
  color: var(--el-color-warning);
}
.stat__hint {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.card-head {
  display: flex;
  align-items: center;
  gap: 8px;
}
.card-head--between {
  justify-content: space-between;
}
.ex-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}
.queue-empty {
  margin-bottom: 8px;
}
.diff-hint {
  margin-left: 10px;
}
.block {
  margin-bottom: 16px;
}
.muted {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
</style>