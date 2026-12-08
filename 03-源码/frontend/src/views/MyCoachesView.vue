<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  cancelCoachRequest,
  createCoachRequest,
  fetchCoaches,
  fetchMyAuthorizations,
  fetchMyCoachRequests,
  grantAuthorization,
  revokeAuthorization,
} from '@/api/endpoints'
import type { CoachOptionVO, CoachRequestVO, MyAuthorizationVO } from '@/api/types'

/**
 * 会员的「我的教练」：授权列表 + 授权表单 + 收回。
 *
 * 这是 C1 的用户侧入口 —— 之前只有接口没有页面，演示时没法现场授权，
 * 会被误以为授权是种子数据造出来的。
 */
const SCOPE_LABEL: Record<string, string> = {
  SUMMARY: '仅汇总',
  DETAIL: '含明细',
}

const loading = ref(false)
const list = ref<MyAuthorizationVO[]>([])
const coaches = ref<CoachOptionVO[]>([])

const dialog = ref(false)
const submitting = ref(false)
const form = ref<{ coachId: number | null; scope: 'SUMMARY' | 'DETAIL'; validDays: number }>({
  coachId: null,
  scope: 'SUMMARY',
  validDays: 90,
})

const activeCount = computed(() => list.value.filter((a) => a.valid).length)

// ---------------- 带训 / 答疑申请（FR-20） ----------------
const requests = ref<CoachRequestVO[]>([])
const requestDialog = ref(false)
const requestSaving = ref(false)
const requestForm = ref<{
  coachId: number | null
  type: 'TRAINING' | 'QA'
  title: string
  content: string
  preferredDate: string | null
}>({ coachId: null, type: 'QA', title: '', content: '', preferredDate: null })

/** 只能向已授权且仍在有效期内的教练发起申请 —— 后端也会再校验一次 */
const authorizedCoaches = computed(() => coaches.value.filter(
  (c) => list.value.some((a) => a.valid && a.coachId === c.coachId),
))

const STATUS_TAG: Record<string, string> = {
  PENDING: 'warning',
  ACCEPTED: 'primary',
  COMPLETED: 'success',
  CANCELLED: 'info',
}

async function loadRequests() {
  try {
    requests.value = await fetchMyCoachRequests()
  } catch {
    requests.value = []
  }
}

async function openRequestDialog() {
  if (coaches.value.length === 0) {
    coaches.value = await fetchCoaches()
  }
  requestForm.value = {
    coachId: authorizedCoaches.value[0]?.coachId ?? null,
    type: 'QA',
    title: '',
    content: '',
    preferredDate: null,
  }
  requestDialog.value = true
}

async function submitRequest() {
  const f = requestForm.value
  if (!f.coachId || !f.title.trim() || !f.content.trim()) {
    ElMessage.warning('请选择教练并填写标题与说明')
    return
  }
  if (f.type === 'TRAINING' && !f.preferredDate) {
    ElMessage.warning('带训预约需要选择期望日期')
    return
  }
  requestSaving.value = true
  try {
    await createCoachRequest({
      coachId: f.coachId,
      type: f.type,
      title: f.title.trim(),
      content: f.content.trim(),
      preferredDate: f.type === 'TRAINING' ? f.preferredDate : null,
    })
    ElMessage.success('已提交，教练会收到站内信')
    requestDialog.value = false
    await loadRequests()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message ?? '提交失败')
  } finally {
    requestSaving.value = false
  }
}

async function withdraw(row: CoachRequestVO) {
  try {
    await ElMessageBox.confirm(`确认撤回「${row.title}」？`, '撤回申请', { type: 'warning' })
  } catch {
    return
  }
  try {
    await cancelCoachRequest(row.id)
    ElMessage.success('已撤回')
    await loadRequests()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message ?? '撤回失败')
  }
}

async function load() {
  loading.value = true
  try {
    list.value = await fetchMyAuthorizations()
  } finally {
    loading.value = false
  }
}

async function openDialog() {
  if (coaches.value.length === 0) {
    coaches.value = await fetchCoaches()
  }
  if (coaches.value.length === 0) {
    ElMessage.warning('暂无可授权的教练（教练需先通过资质审核）')
    return
  }
  const already = new Set(list.value.filter((a) => a.valid).map((a) => a.coachId))
  const candidate = coaches.value.find((c) => !already.has(c.coachId))
  form.value = { coachId: candidate?.coachId ?? null, scope: 'SUMMARY', validDays: 90 }
  dialog.value = true
}

async function submit() {
  if (!form.value.coachId) {
    ElMessage.warning('请选择教练')
    return
  }
  submitting.value = true
  try {
    await grantAuthorization(form.value.coachId, form.value.scope, form.value.validDays)
    ElMessage.success('已授权，教练现在能在授权范围内查看你的训练数据')
    dialog.value = false
    await load()
  } finally {
    submitting.value = false
  }
}

async function revoke(row: MyAuthorizationVO) {
  await ElMessageBox.confirm(
    `收回后 ${row.coachName} 立即看不到你的数据（判定不缓存），确定收回？`,
    '收回授权',
    { type: 'warning', confirmButtonText: '收回', cancelButtonText: '取消' },
  )
  await revokeAuthorization(row.coachId)
  ElMessage.success('已收回')
  await load()
}

function statusTag(row: MyAuthorizationVO): 'success' | 'info' | 'warning' {
  if (row.valid) return 'success'
  return row.status === 'REVOKED' ? 'info' : 'warning'
}

function statusText(row: MyAuthorizationVO): string {
  if (row.valid) return '生效中'
  return row.status === 'REVOKED' ? '已收回' : '已过期'
}

onMounted(async () => {
  await load()
  await loadRequests()
})
</script>

<template>
  <div class="page">
    <div class="page__head">
      <div>
        <h2>我的教练</h2>
        <p class="page__sub">
          授权由你发起，教练不能自助加学员。当前生效 {{ activeCount }} 条；收回后立即失效。
        </p>
      </div>
      <el-button type="primary" @click="openDialog">授权新教练</el-button>
    </div>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="list" empty-text="还没有授权记录">
        <el-table-column prop="coachName" label="教练" width="120" />
        <el-table-column label="可见范围" width="120">
          <template #default="{ row }">
            <el-tag :type="row.scope === 'DETAIL' ? 'warning' : 'info'" effect="plain">
              {{ SCOPE_LABEL[row.scope] }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="到期时间" width="180">
          <template #default="{ row }">{{ row.expireAt?.replace('T', ' ') }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusTag(row)" effect="light">{{ statusText(row) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="110">
          <template #default="{ row }">
            <el-button v-if="row.valid" link type="danger" @click="revoke(row)">收回</el-button>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card shadow="never" class="requests">
      <template #header>
        <div class="requests__head">
          <span>带训 / 答疑申请</span>
          <el-button type="primary" size="small" :disabled="!activeCount" @click="openRequestDialog">
            发起申请
          </el-button>
        </div>
      </template>
      <p v-if="!activeCount" class="muted">
        先授权一位教练，才能向他发起带训或答疑申请 —— 未授权的申请会被后端拒绝（403）。
      </p>
      <el-table v-else :data="requests" size="small" empty-text="还没有申请记录">
        <el-table-column prop="title" label="标题" min-width="140" />
        <el-table-column prop="typeLabel" label="类型" width="90" />
        <el-table-column label="期望日期" width="110">
          <template #default="{ row }">{{ row.preferredDate ?? '—' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="STATUS_TAG[row.status] ?? 'info'" effect="light">
              {{ row.statusLabel }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="教练回复" min-width="180">
          <template #default="{ row }">
            <span v-if="row.reply">{{ row.reply }}</span>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="90">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 'PENDING' || row.status === 'ACCEPTED'"
              link
              type="danger"
              @click="withdraw(row)"
            >
              撤回
            </el-button>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card shadow="never" class="note">
      <template #header>两档可见范围的区别</template>
      <p>
        <strong>仅汇总</strong>：教练只看到近 7 天的总容量、总组数、训练天数（接口里逐日明细字段直接为
        <code>null</code>）。
      </p>
      <p><strong>含明细</strong>：教练还能看到逐日容量曲线，用于判断训练节奏。</p>
      <p class="muted">
        不是前端隐藏，而是后端按授权范围裁剪返回内容 —— 用开发者工具也拿不到明细。
      </p>
    </el-card>

    <el-dialog v-model="requestDialog" title="发起带训 / 答疑申请" width="500px">
      <el-form label-width="88px">
        <el-form-item label="教练">
          <el-select v-model="requestForm.coachId" placeholder="选择已授权的教练" style="width: 100%">
            <el-option
              v-for="c in authorizedCoaches"
              :key="c.coachId"
              :label="c.realName"
              :value="c.coachId"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="类型">
          <el-radio-group v-model="requestForm.type">
            <el-radio-button value="QA">答疑</el-radio-button>
            <el-radio-button value="TRAINING">带训预约</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="requestForm.type === 'TRAINING'" label="期望日期">
          <el-date-picker
            v-model="requestForm.preferredDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="选择日期"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="标题">
          <el-input v-model="requestForm.title" maxlength="80" show-word-limit placeholder="一句话说清要什么" />
        </el-form-item>
        <el-form-item label="说明">
          <el-input
            v-model="requestForm.content"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="目标 / 部位 / 具体问题，写清楚教练才好回答"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="requestDialog = false">取消</el-button>
        <el-button type="primary" :loading="requestSaving" @click="submitRequest">提交</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="dialog" title="授权教练" width="460px">
      <el-form label-width="88px">
        <el-form-item label="教练">
          <el-select v-model="form.coachId" placeholder="选择教练" style="width: 100%">
            <el-option
              v-for="c in coaches"
              :key="c.coachId"
              :label="`${c.realName}（${c.years} 年经验）`"
              :value="c.coachId"
              :disabled="list.some((a) => a.valid && a.coachId === c.coachId)"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="可见范围">
          <el-radio-group v-model="form.scope">
            <el-radio-button value="SUMMARY">仅汇总</el-radio-button>
            <el-radio-button value="DETAIL">含明细</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="有效期">
          <el-input-number v-model="form.validDays" :min="1" :max="365" />
          <span class="muted" style="margin-left: 8px">天（默认 90）</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">确认授权</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.requests {
  margin-top: 16px;
}

.requests__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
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
.note {
  margin-top: 16px;
}
.note p {
  margin: 6px 0;
  line-height: 1.8;
}
.muted {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
</style>