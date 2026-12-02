<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { fetchCoachMembers, fetchMemberSummary } from '@/api/endpoints'
import type { CoachMemberVO, MemberSummaryVO } from '@/api/types'
import TonnageChart from '@/components/TonnageChart.vue'

const loading = ref(false)
const members = ref<CoachMemberVO[]>([])
const drawerVisible = ref(false)
const summary = ref<MemberSummaryVO | null>(null)
const summaryLoading = ref(false)
const currentMember = ref<CoachMemberVO | null>(null)

const scopeLabel = (scope: string) => (scope === 'DETAIL' ? '明细' : '汇总')
const scopeType = (scope: string) => (scope === 'DETAIL' ? 'success' : 'info')

const totalTonnage = computed(() => Number(summary.value?.totalTonnage ?? 0))
const points = computed(() => summary.value?.points ?? [])

async function load() {
  loading.value = true
  try {
    members.value = await fetchCoachMembers()
  } catch {
    members.value = []
  } finally {
    loading.value = false
  }
}

async function openSummary(member: CoachMemberVO) {
  currentMember.value = member
  drawerVisible.value = true
  summary.value = null
  summaryLoading.value = true
  try {
    summary.value = await fetchMemberSummary(member.memberId)
  } catch {
    // 403（授权刚被收回）由拦截器提示，这里保持空态
    summary.value = null
  } finally {
    summaryLoading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="fm-page" v-loading="loading">
    <div class="fm-page__head">
      <div>
        <h2 class="fm-page__title">我的学员</h2>
        <p class="fm-page__desc">
          只有会员主动授权后才能看到对方数据；授权分「汇总」与「明细」两档，收回后立即失效
        </p>
      </div>
      <el-button plain @click="load">刷新</el-button>
    </div>

    <div v-if="members.length" class="fm-card">
      <el-table :data="members" size="default">
        <el-table-column prop="nickname" label="学员" min-width="120" />
        <el-table-column label="授权范围" width="110">
          <template #default="{ row }">
            <el-tag :type="scopeType(row.scope)" size="small">{{ scopeLabel(row.scope) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="授权到期" width="130">
          <template #default="{ row }">{{ row.expireAt?.slice(0, 10) }}</template>
        </el-table-column>
        <el-table-column label="最近训练" width="120">
          <template #default="{ row }">{{ row.lastTrainDate ?? '—' }}</template>
        </el-table-column>
        <el-table-column label="近 7 天容量" width="130">
          <template #default="{ row }">
            {{ Number(row.tonnage7d ?? 0).toLocaleString() }} kg
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openSummary(row)">查看</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div v-else class="fm-card empty-card">
      <h3 class="empty-card__title">还没有学员授权给你</h3>
      <p class="empty-card__desc">
        学员在自己的账号里发起授权后，这里就会出现。教练无权自助添加学员 ——
        授权是学员对自己数据的处分权。
      </p>
      <p class="empty-card__hint">
        演示账号：会员 <code>13800000001</code> 已授权给教练 <code>13800000002</code>
      </p>
    </div>

    <el-drawer v-model="drawerVisible" size="520px" :title="`${currentMember?.nickname ?? ''} · 近 7 天`">
      <div v-loading="summaryLoading" class="summary">
        <template v-if="summary">
          <div class="summary__stats">
            <div class="summary__stat">
              <div class="summary__label">总容量</div>
              <div class="summary__value">{{ totalTonnage.toLocaleString() }}<em>kg</em></div>
            </div>
            <div class="summary__stat">
              <div class="summary__label">总组数</div>
              <div class="summary__value">{{ summary.totalSets }}<em>组</em></div>
            </div>
            <div class="summary__stat">
              <div class="summary__label">训练天数</div>
              <div class="summary__value">{{ summary.trainedDays }}<em>天</em></div>
            </div>
          </div>

          <el-alert
            v-if="summary.scope === 'SUMMARY'"
            type="info"
            :closable="false"
            show-icon
            title="当前是「汇总」授权"
            description="只能看到合计数字；要看到逐日明细，需要会员把授权范围改为「明细」。"
            class="summary__alert"
          />

          <div v-if="points.length" class="summary__chart">
            <TonnageChart :points="points" />
          </div>
          <el-empty
            v-else-if="summary.scope === 'DETAIL'"
            :image-size="72"
            description="这段时间没有训练记录"
          />

          <p class="summary__range">{{ summary.from }} ~ {{ summary.to }}</p>
        </template>
        <el-empty v-else-if="!summaryLoading" description="无法获取该学员的数据" />
      </div>
    </el-drawer>
  </div>
</template>

<style scoped>
.empty-card {
  padding: 32px;
  text-align: center;
}

.empty-card__title {
  margin: 0 0 8px;
  font-size: 16px;
}

.empty-card__desc {
  max-width: 560px;
  margin: 0 auto 8px;
  color: var(--fm-text-secondary);
  line-height: 1.7;
}

.empty-card__hint {
  margin: 0;
  color: #98a2b3;
  font-size: 12px;
}

.empty-card__hint code {
  padding: 1px 5px;
  background: #f2f4f7;
  border-radius: 4px;
}

.summary__stats {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10px;
  margin-bottom: 14px;
}

.summary__stat {
  padding: 12px;
  background: #f8fafc;
  border-radius: var(--fm-radius);
}

.summary__label {
  color: var(--fm-text-secondary);
  font-size: 12px;
}

.summary__value {
  margin-top: 4px;
  font-size: 18px;
  font-weight: 650;
}

.summary__value em {
  margin-left: 3px;
  font-size: 12px;
  font-style: normal;
  font-weight: 400;
  color: var(--fm-text-secondary);
}

.summary__alert {
  margin-bottom: 12px;
}

.summary__chart {
  height: 240px;
}

.summary__range {
  margin: 10px 0 0;
  color: #98a2b3;
  font-size: 12px;
}
</style>