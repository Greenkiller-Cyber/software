<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createTemplate,
  deleteTemplate,
  fetchExercises,
  fetchMyQualification,
  fetchOwnedTemplates,
  fetchTemplateDetail,
  offlineTemplate,
  submitQualification,
  submitTemplate,
  updateTemplate,
} from '@/api/endpoints'
import type {
  CoachQualificationVO,
  Exercise,
  TemplateItemPayload,
  TemplateVO,
} from '@/api/types'
import { useAuthStore } from '@/stores/auth'

/**
 * 我的模板（教练端）。
 *
 * 三件事在这一个页面完成：编辑自己的草稿 → 提交审核 → 上架后可以下架。
 * 「能不能提交」「能不能改」都由后端字段决定（submittable / status），
 * 前端不再维护第二套状态规则 —— 两处规则迟早会不一致。
 */
const GOAL_LABEL: Record<string, string> = {
  HYPERTROPHY: '增肌',
  FAT_LOSS: '减脂',
  TONE: '塑形',
  STRENGTH: '力量',
}

const STATUS: Record<string, { text: string; type: 'info' | 'warning' | 'success' | 'danger' }> = {
  DRAFT: { text: '草稿', type: 'info' },
  PENDING: { text: '审核中', type: 'warning' },
  REJECTED: { text: '已驳回', type: 'danger' },
  APPROVED: { text: '已通过', type: 'success' },
  PUBLISHED: { text: '已上架', type: 'success' },
  OFFLINE: { text: '已下架', type: 'info' },
}

const auth = useAuthStore()
const isCoach = computed(() => auth.user?.role === 'COACH')

const loading = ref(false)
const list = ref<TemplateVO[]>([])
const exercises = ref<Exercise[]>([])
const busyId = ref<number | null>(null)

// ---------------- 新建 / 编辑模板 ----------------
const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | null>(null)
const form = reactive({
  name: '',
  description: '',
  goal: 'HYPERTROPHY',
  daysPerWeek: 3,
  items: [] as TemplateItemPayload[],
})

/** 打开新建：给一个空的、可直接编辑的表单 */
function openCreate() {
  editingId.value = null
  form.name = ''
  form.description = ''
  form.goal = 'HYPERTROPHY'
  form.daysPerWeek = 3
  form.items = [
    { dayIndex: 1, orderNo: 1, exerciseId: exercises.value[0]?.id ?? 0, sets: 3, reps: 10, restSec: 90 },
  ]
  dialogVisible.value = true
}

async function openEdit(row: TemplateVO) {
  const detail = await fetchTemplateDetail(row.id)
  editingId.value = row.id
  form.name = detail.template.name
  form.description = detail.template.description ?? ''
  form.goal = detail.template.goal
  form.daysPerWeek = detail.template.daysPerWeek
  form.items = detail.items.map((i) => ({ ...i }))
  dialogVisible.value = true
}

/** 同一天内顺序自动递增：手动填 orderNo 一定会撞号 */
function addItem(dayIndex: number) {
  const sameDay = form.items.filter((i) => i.dayIndex === dayIndex)
  const nextOrder = sameDay.reduce((max, i) => Math.max(max, i.orderNo), 0) + 1
  form.items.push({
    dayIndex,
    orderNo: nextOrder,
    exerciseId: exercises.value[0]?.id ?? 0,
    sets: 3,
    reps: 10,
    restSec: 90,
  })
}

function removeItem(index: number) {
  form.items.splice(index, 1)
}

function itemsOf(dayIndex: number) {
  return form.items
    .map((item, index) => ({ item, index }))
    .filter(({ item }) => item.dayIndex === dayIndex)
}

const validationError = computed(() => {
  if (!form.name.trim()) return '请填写模板名'
  if (!form.items.length) return '至少要加一个动作'
  if (form.items.some((i) => !i.exerciseId)) return '有动作项还没选动作'
  const seen = new Set<string>()
  for (const item of form.items) {
    const slot = `${item.dayIndex}-${item.orderNo}`
    if (seen.has(slot)) return `第 ${item.dayIndex} 天内顺序重复了，换个顺序号`
    seen.add(slot)
  }
  return ''
})

async function submitForm() {
  if (validationError.value) {
    ElMessage.warning(validationError.value)
    return
  }
  saving.value = true
  try {
    const payload = {
      name: form.name.trim(),
      description: form.description.trim() || null,
      daysPerWeek: form.daysPerWeek,
      items: form.items,
    }
    if (editingId.value) {
      await updateTemplate(editingId.value, payload)
      ElMessage.success('已保存。改动只在草稿阶段生效，已提交的版本不会被悄悄改掉')
    } else {
      await createTemplate({ ...payload, goal: form.goal })
      ElMessage.success('草稿已创建，补齐动作后可以提交审核')
    }
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function removeTemplate(row: TemplateVO) {
  await ElMessageBox.confirm(
    `删除后「${row.name}」不可恢复（历史计划里存的是快照，不受影响）。确定删除？`,
    '删除模板',
    { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
  )
  busyId.value = row.id
  try {
    await deleteTemplate(row.id)
    ElMessage.success('已删除')
    await load()
  } finally {
    busyId.value = null
  }
}

// ---------------- 教练资质（FR-17） ----------------
const QUALIFICATION_STATUS: Record<string, { text: string; type: 'info' | 'warning' | 'success' | 'danger' }> = {
  PENDING: { text: '审核中', type: 'warning' },
  ACTIVE: { text: '已通过', type: 'success' },
  REJECTED: { text: '已驳回', type: 'danger' },
  SUSPENDED: { text: '已暂停', type: 'info' },
}

const qualification = ref<CoachQualificationVO | null>(null)
const qualForm = reactive({ certifications: '', years: 0, intro: '' })
const qualLoading = ref(false)
const qualSaving = ref(false)

async function loadQualification() {
  if (!isCoach.value) return
  qualLoading.value = true
  try {
    qualification.value = await fetchMyQualification()
    qualForm.certifications = qualification.value.certifications ?? ''
    qualForm.years = qualification.value.years ?? 0
    qualForm.intro = qualification.value.intro ?? ''
  } finally {
    qualLoading.value = false
  }
}

async function saveQualification() {
  if (!qualForm.certifications.trim()) {
    ElMessage.warning('请填写资质证明（证书编号或证明链接）')
    return
  }
  qualSaving.value = true
  try {
    qualification.value = await submitQualification({
      certifications: qualForm.certifications.trim(),
      years: Number(qualForm.years) || 0,
      intro: qualForm.intro.trim(),
    })
    ElMessage.success('已提交，等待管理员审核')
  } finally {
    qualSaving.value = false
  }
}

// ---------------- 列表与审核动作 ----------------
async function load() {
  loading.value = true
  try {
    list.value = await fetchOwnedTemplates()
  } finally {
    loading.value = false
  }
}

async function takeOffline(row: TemplateVO) {
  await ElMessageBox.confirm(
    `下架后「${row.name}」不再出现在模板市场，已生成的历史计划不受影响（计划里存的是快照）。确定下架？`,
    '下架模板',
    { type: 'warning', confirmButtonText: '下架', cancelButtonText: '取消' },
  )
  busyId.value = row.id
  try {
    await offlineTemplate(row.id)
    ElMessage.success('已下架')
    await load()
  } finally {
    busyId.value = null
  }
}

async function submit(row: TemplateVO) {
  await ElMessageBox.confirm(
    `提交后「${row.name}」进入待审队列，审核期间不能再修改。确定提交？`,
    '提交审核',
    { type: 'info', confirmButtonText: '提交', cancelButtonText: '取消' },
  )
  busyId.value = row.id
  try {
    await submitTemplate(row.id)
    ElMessage.success('已提交，等待管理员审核')
    await load()
  } finally {
    busyId.value = null
  }
}

onMounted(async () => {
  exercises.value = await fetchExercises().catch(() => [])
  await Promise.all([load(), loadQualification()])
})
</script>

<template>
  <div class="page">
    <div class="page__head">
      <div>
        <h2>我的模板</h2>
        <p class="page__sub">
          自己编排训练模板：新建草稿 → 加动作 → 提交审核 → 管理员通过后上架。
          上架后会员就能在「训练计划」里选到你的模板。
        </p>
      </div>
      <div class="page__actions">
        <el-button v-if="isCoach || auth.user?.role === 'ADMIN'" type="primary" @click="openCreate">
          新建模板
        </el-button>
        <el-button :loading="loading" @click="load">刷新</el-button>
      </div>
    </div>

    <el-card v-if="isCoach" v-loading="qualLoading" shadow="never" class="qual">
      <template #header>
        <div class="qual__head">
          <span>教练资质（FR-17）</span>
          <el-tag
            v-if="qualification"
            :type="QUALIFICATION_STATUS[qualification.status]?.type ?? 'info'"
            effect="light"
          >
            {{ QUALIFICATION_STATUS[qualification.status]?.text ?? qualification.status }}
          </el-tag>
        </div>
      </template>

      <el-alert
        v-if="qualification?.status === 'REJECTED' && qualification.reviewComment"
        type="error"
        :closable="false"
        show-icon
        :title="`驳回理由：${qualification.reviewComment}`"
        class="qual__alert"
      />
      <el-alert
        v-else-if="qualification?.status === 'PENDING'"
        type="info"
        :closable="false"
        show-icon
        title="已提交，管理员处理后会在消息中心通知你"
        class="qual__alert"
      />

      <el-form label-width="90px" :disabled="!qualification?.canSubmit">
        <el-form-item label="资质证明" required>
          <el-input v-model="qualForm.certifications" maxlength="255" show-word-limit
                    placeholder="证书编号，或证明材料的链接" />
        </el-form-item>
        <el-form-item label="从业年限">
          <el-input-number v-model="qualForm.years" :min="0" :max="60" />
        </el-form-item>
        <el-form-item label="简介">
          <el-input v-model="qualForm.intro" type="textarea" :rows="2" maxlength="500" show-word-limit
                    placeholder="擅长方向、带练经历等" />
        </el-form-item>
      </el-form>

      <div class="qual__foot">
        <el-button
          v-if="qualification?.canSubmit"
          type="primary"
          :loading="qualSaving"
          @click="saveQualification"
        >
          {{ qualification.status === 'REJECTED' ? '修改后重新提交' : '提交资质审核' }}
        </el-button>
        <span v-else class="muted">
          {{ qualification?.status === 'ACTIVE'
            ? '资质已通过，会员可以在授权列表里选到你'
            : '审核中，暂不可修改' }}
        </span>
      </div>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="list" empty-text="还没有模板，点右上角「新建模板」开始">
        <el-table-column prop="name" label="模板名" min-width="180" />
        <el-table-column label="简介" min-width="220">
          <template #default="{ row }">
            <span :class="{ muted: !row.description }">{{ row.description ?? '未填写' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="目标" width="90">
          <template #default="{ row }">{{ GOAL_LABEL[row.goal] ?? row.goal }}</template>
        </el-table-column>
        <el-table-column label="每周" width="80">
          <template #default="{ row }">{{ row.daysPerWeek }} 练</template>
        </el-table-column>
        <el-table-column label="动作" width="80">
          <template #default="{ row }">{{ row.itemCount }} 个</template>
        </el-table-column>
        <el-table-column label="版本" width="70">
          <template #default="{ row }">v{{ row.version }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="STATUS[row.status]?.type ?? 'info'" effect="light">
              {{ STATUS[row.status]?.text ?? row.status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 'DRAFT' || row.status === 'REJECTED'"
              link
              type="primary"
              @click="openEdit(row)"
            >
              编辑
            </el-button>
            <el-button
              v-if="row.submittable"
              link
              type="success"
              :loading="busyId === row.id"
              @click="submit(row)"
            >
              提交审核
            </el-button>
            <el-button
              v-if="row.status === 'PUBLISHED'"
              link
              type="warning"
              :loading="busyId === row.id"
              @click="takeOffline(row)"
            >
              下架
            </el-button>
            <el-button
              v-if="row.status === 'DRAFT' || row.status === 'REJECTED'"
              link
              type="danger"
              :loading="busyId === row.id"
              @click="removeTemplate(row)"
            >
              删除
            </el-button>
            <span v-if="row.status === 'PENDING'" class="muted">审核中，不可编辑</span>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card shadow="never" class="note">
      <template #header>状态机（C2）</template>
      <p>
        <el-tag size="small" type="info">DRAFT</el-tag> →
        <el-tag size="small" type="warning">PENDING</el-tag> →
        <el-tag size="small" type="success">PUBLISHED</el-tag>
        <span class="muted">（已上架可下架 → </span><el-tag size="small" type="info">OFFLINE</el-tag><span class="muted">）</span> /
        <el-tag size="small" type="danger">REJECTED</el-tag> →
        修改后重新提交（<code>version + 1</code>）
      </p>
      <p class="muted">
        「驳回后版本 +1」不是装饰：版本号不同才能区分"这次审核结论针对的是哪一版内容"。
        下架只改状态、不删数据 —— 历史计划里存的是生成时的快照，所以下架不会把老计划练废。
      </p>
    </el-card>

    <!-- 新建 / 编辑模板 -->
    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑模板' : '新建模板'"
      width="760px"
      top="6vh"
    >
      <el-form label-width="86px">
        <div class="form-row">
          <el-form-item label="模板名" required class="form-row__grow">
            <el-input v-model="form.name" maxlength="64" show-word-limit
                      placeholder="例如：增肌 · 上下肢分化" />
          </el-form-item>
          <el-form-item label="适配目标" required>
            <el-select v-model="form.goal" :disabled="!!editingId" style="width: 130px">
              <el-option v-for="(label, value) in GOAL_LABEL" :key="value" :label="label" :value="value" />
            </el-select>
          </el-form-item>
          <el-form-item label="每周" required>
            <el-input-number v-model="form.daysPerWeek" :min="1" :max="7" style="width: 110px" />
          </el-form-item>
        </div>
        <el-form-item label="简介">
          <el-input v-model="form.description" type="textarea" :rows="2" maxlength="255" show-word-limit
                    placeholder="适合谁、怎么练、一次多久 —— 会员选模板时就看这句话" />
        </el-form-item>
      </el-form>

      <div class="days">
        <div v-for="day in form.daysPerWeek" :key="day" class="day-block">
          <div class="day-block__head">
            <span class="day-block__title">第 {{ day }} 个训练日</span>
            <el-button link type="primary" @click="addItem(day)">+ 加动作</el-button>
          </div>
          <div v-for="{ item, index } in itemsOf(day)" :key="index" class="item-row">
            <el-select v-model="item.exerciseId" filterable placeholder="选择动作" class="item-row__exercise">
              <el-option
                v-for="e in exercises"
                :key="e.id"
                :label="`${e.name}（${e.muscleGroupLabel}）`"
                :value="e.id"
              />
            </el-select>
            <el-input-number v-model="item.sets" :min="1" :max="20" controls-position="right"
                             class="item-row__num" />
            <span class="item-row__x">组 ×</span>
            <el-input-number v-model="item.reps" :min="1" :max="200" controls-position="right"
                             class="item-row__num" />
            <span class="item-row__x">次 · 休息</span>
            <el-input-number v-model="item.restSec" :min="0" :max="600" :step="15"
                             controls-position="right" class="item-row__num" />
            <span class="item-row__x">秒</span>
            <el-button link type="danger" @click="removeItem(index)">删除</el-button>
          </div>
          <p v-if="!itemsOf(day).length" class="muted day-block__empty">这一天还没有动作</p>
        </div>
      </div>

      <el-alert v-if="validationError" type="warning" :closable="false" :title="validationError" />

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">
          {{ editingId ? '保存修改' : '创建草稿' }}
        </el-button>
      </template>
    </el-dialog>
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
  max-width: 720px;
}
.page__actions {
  display: flex;
  gap: 8px;
}
.note {
  margin-top: 16px;
}
.qual {
  margin-bottom: 16px;
}
.qual__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.qual__alert {
  margin-bottom: 12px;
}
.qual__foot {
  display: flex;
  align-items: center;
  gap: 12px;
}
.note p {
  margin: 6px 0;
  line-height: 2;
}
.muted {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
.form-row {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}
.form-row__grow {
  flex: 1;
  min-width: 260px;
}
.days {
  max-height: 46vh;
  overflow-y: auto;
  padding-right: 4px;
}
.day-block {
  margin-bottom: 14px;
  padding: 10px 12px;
  background: #fafbfc;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
}
.day-block__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}
.day-block__title {
  font-size: 13px;
  font-weight: 600;
}
.day-block__empty {
  margin: 4px 0;
}
.item-row {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 6px;
  flex-wrap: wrap;
}
.item-row__exercise {
  flex: 1;
  min-width: 180px;
}
.item-row__num {
  width: 92px;
}
.item-row__x {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>