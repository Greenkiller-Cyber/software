<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { fetchMyTemplates, offlineTemplate, submitTemplate } from '@/api/endpoints'
import type { TemplateBriefVO } from '@/api/types'

/**
 * 我的模板：教练提交审核的入口（FR-08 的用户侧）。
 *
 * 页面只做一个判断：`submittable` 为真才显示按钮。这个字段由后端算
 * （DRAFT / REJECTED 才可提交），避免前端再维护一套状态规则 —— 两处规则迟早会不一致。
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

const loading = ref(false)
const list = ref<TemplateBriefVO[]>([])
const busyId = ref<number | null>(null)

async function load() {
  loading.value = true
  try {
    list.value = await fetchMyTemplates()
  } finally {
    loading.value = false
  }
}

async function takeOffline(row: TemplateBriefVO) {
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

async function submit(row: TemplateBriefVO) {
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

onMounted(load)
</script>

<template>
  <div class="page">
    <div class="page__head">
      <div>
        <h2>我的模板</h2>
        <p class="page__sub">
          模板上架要经过审核：草稿 → 提交 → 管理员决定 → 通过后上架，驳回则版本 +1 后重提。
        </p>
      </div>
      <el-button :loading="loading" @click="load">刷新</el-button>
    </div>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="list" empty-text="还没有模板">
        <el-table-column prop="name" label="模板名" min-width="200" />
        <el-table-column label="目标" width="100">
          <template #default="{ row }">{{ GOAL_LABEL[row.goal] ?? row.goal }}</template>
        </el-table-column>
        <el-table-column label="每周" width="90">
          <template #default="{ row }">{{ row.daysPerWeek }} 练</template>
        </el-table-column>
        <el-table-column label="版本" width="80">
          <template #default="{ row }">v{{ row.version }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="STATUS[row.status]?.type ?? 'info'" effect="light">
              {{ STATUS[row.status]?.text ?? row.status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150">
          <template #default="{ row }">
            <el-button
              v-if="row.submittable"
              link
              type="primary"
              :loading="busyId === row.id"
              @click="submit(row)"
            >
              提交审核
            </el-button>
            <el-button
              v-else-if="row.status === 'PUBLISHED'"
              link
              type="warning"
              :loading="busyId === row.id"
              @click="takeOffline(row)"
            >
              下架
            </el-button>
            <span v-else class="muted">不可提交</span>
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
  line-height: 2;
}
.muted {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
</style>