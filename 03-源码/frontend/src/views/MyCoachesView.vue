<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  fetchCoaches,
  fetchMyAuthorizations,
  grantAuthorization,
  revokeAuthorization,
} from '@/api/endpoints'
import type { CoachOptionVO, MyAuthorizationVO } from '@/api/types'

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

onMounted(load)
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