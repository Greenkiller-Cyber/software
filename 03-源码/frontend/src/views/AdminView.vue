<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { batchWeeklyReports, decideAudit, fetchAdminOverview, fetchAuditQueue } from '@/api/endpoints'
import type { AdminOverviewVO, AuditQueueItemVO } from '@/api/types'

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

onMounted(load)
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
      <el-table v-loading="loading" :data="queue" empty-text="没有待审工单">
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
.block {
  margin-bottom: 16px;
}
.muted {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
</style>