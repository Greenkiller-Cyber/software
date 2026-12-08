<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  acceptCoachRequest,
  completeCoachRequest,
  createComment,
  fetchCoachComments,
  fetchCoachMembers,
  fetchCoachRequestInbox,
  fetchMemberSummary,
} from '@/api/endpoints'
import type { CoachCommentVO, CoachMemberVO, CoachRequestVO, MemberSummaryVO } from '@/api/types'
import TonnageChart from '@/components/TonnageChart.vue'

const loading = ref(false)
const members = ref<CoachMemberVO[]>([])
const drawerVisible = ref(false)
const summary = ref<MemberSummaryVO | null>(null)
const summaryLoading = ref(false)
const currentMember = ref<CoachMemberVO | null>(null)

// ---------------- 点评（FR-19） ----------------
const comments = ref<CoachCommentVO[]>([])
const commentsLoading = ref(false)
const commentVisible = ref(false)
const commentSaving = ref(false)
const commentForm = ref({
  targetType: 'SESSION' as 'SESSION' | 'PLAN',
  targetId: 0,
  rating: 4 as number | null,
  content: '',
})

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

async function loadComments() {
  if (!currentMember.value) {
    return
  }
  commentsLoading.value = true
  try {
    comments.value = await fetchCoachComments(currentMember.value.memberId)
  } catch {
    comments.value = []
  } finally {
    commentsLoading.value = false
  }
}

function openComment() {
  commentForm.value = { targetType: 'SESSION', targetId: 0, rating: 4, content: '' }
  commentVisible.value = true
}

async function submitComment() {
  if (!currentMember.value) {
    return
  }
  commentSaving.value = true
  try {
    await createComment({
      memberId: currentMember.value.memberId,
      targetType: commentForm.value.targetType,
      targetId: commentForm.value.targetId,
      rating: commentForm.value.rating,
      content: commentForm.value.content,
    })
    ElMessage.success('点评已发送，学员会在消息中心收到')
    commentVisible.value = false
    await loadComments()
  } catch (e: any) {
    // 403 / 404 / 409 的文案由后端给出，这里原样透出，避免前端猜
    ElMessage.error(e?.response?.data?.message ?? '点评失败')
  } finally {
    commentSaving.value = false
  }
}

async function openSummary(member: CoachMemberVO) {
  currentMember.value = member
  drawerVisible.value = true
  summary.value = null
  summaryLoading.value = true
  comments.value = []
  void loadComments()
  try {
    summary.value = await fetchMemberSummary(member.memberId)
  } catch {
    // 403（授权刚被收回）由拦截器提示，这里保持空态
    summary.value = null
  } finally {
    summaryLoading.value = false
  }
}

// ---------------- 带训 / 答疑收件箱（FR-20） ----------------
const inbox = ref<CoachRequestVO[]>([])
const inboxLoading = ref(false)
const replyVisible = ref(false)
const replySaving = ref(false)
const replyTarget = ref<CoachRequestVO | null>(null)
const replyText = ref('')

const pendingCount = computed(() => inbox.value.filter((r) => r.status === 'PENDING').length)

async function loadInbox() {
  inboxLoading.value = true
  try {
    inbox.value = await fetchCoachRequestInbox()
  } catch {
    inbox.value = []
  } finally {
    inboxLoading.value = false
  }
}

async function accept(row: CoachRequestVO) {
  try {
    await acceptCoachRequest(row.id)
    ElMessage.success('已接单，学员会收到站内信')
  } catch (e: any) {
    // 409 = 状态已经变了（可能学员刚撤回），文案由后端给出
    ElMessage.error(e?.response?.data?.message ?? '接单失败')
  } finally {
    await loadInbox()
  }
}

function openReply(row: CoachRequestVO) {
  replyTarget.value = row
  replyText.value = ''
  replyVisible.value = true
}

async function submitReply() {
  if (!replyTarget.value) return
  if (!replyText.value.trim()) {
    ElMessage.warning('请填写回复内容')
    return
  }
  replySaving.value = true
  try {
    await completeCoachRequest(replyTarget.value.id, replyText.value.trim())
    ElMessage.success('已完成，学员会看到回复')
    replyVisible.value = false
    await loadInbox()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message ?? '提交失败')
  } finally {
    replySaving.value = false
  }
}

onMounted(async () => {
  await load()
  await loadInbox()
})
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

    <div class="fm-card inbox">
      <div class="inbox__head">
        <span class="inbox__title">带训 / 答疑申请</span>
        <el-tag v-if="pendingCount" type="warning" effect="light">{{ pendingCount }} 条待接单</el-tag>
        <el-tag v-else type="info" effect="plain">暂无待处理</el-tag>
      </div>
      <el-table v-loading="inboxLoading" :data="inbox" size="small" empty-text="还没有学员申请">
        <el-table-column prop="title" label="标题" min-width="140" />
        <el-table-column prop="typeLabel" label="类型" width="90" />
        <el-table-column prop="content" label="说明" min-width="200" show-overflow-tooltip />
        <el-table-column label="期望日期" width="110">
          <template #default="{ row }">{{ row.preferredDate ?? '—' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag
              :type="row.status === 'PENDING' ? 'warning' : row.status === 'COMPLETED' ? 'success' : 'info'"
              effect="light"
            >
              {{ row.statusLabel }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120">
          <template #default="{ row }">
            <el-button v-if="row.status === 'PENDING'" link type="primary" @click="accept(row)">
              接单
            </el-button>
            <el-button v-else-if="row.status === 'ACCEPTED'" link type="success" @click="openReply(row)">
              完成并回复
            </el-button>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div v-if="!members.length" class="fm-card empty-card">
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

          <div class="comments">
            <div class="comments__head">
              <h4>我的点评</h4>
              <el-button size="small" type="primary" plain @click="openComment">写点评</el-button>
            </div>
            <div v-loading="commentsLoading">
              <div v-for="c in comments" :key="c.id" class="comment">
                <div class="comment__meta">
                  <el-tag size="small" effect="plain">{{ c.targetLabel }} #{{ c.targetId }}</el-tag>
                  <span v-if="c.rating" class="comment__rating">{{ c.rating }}/5</span>
                  <span class="comment__time">{{ c.createdAt?.slice(0, 16).replace('T', ' ') }}</span>
                </div>
                <p class="comment__text">{{ c.content }}</p>
              </div>
              <p v-if="!comments.length && !commentsLoading" class="comment__empty">
                还没有点评。点评会立刻出现在学员的消息中心。
              </p>
            </div>
          </div>
        </template>
        <el-empty v-else-if="!summaryLoading" description="无法获取该学员的数据" />
      </div>
    </el-drawer>

    <el-dialog v-model="replyVisible" title="完成并回复" width="500px">
      <p class="inbox__target">{{ replyTarget?.title }}</p>
      <el-input
        v-model="replyText"
        type="textarea"
        :rows="4"
        maxlength="500"
        show-word-limit
        placeholder="给出具体建议：换成什么动作、重量怎么调、下次注意什么"
      />
      <template #footer>
        <el-button @click="replyVisible = false">取消</el-button>
        <el-button type="primary" :loading="replySaving" @click="submitReply">提交</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="commentVisible" title="写点评" width="520px">
      <el-form label-width="92px">
        <el-form-item label="点评对象">
          <el-radio-group v-model="commentForm.targetType">
            <el-radio-button value="SESSION">一次训练</el-radio-button>
            <el-radio-button value="PLAN">一条计划</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item :label="commentForm.targetType === 'SESSION' ? '会话 ID' : '计划 ID'">
          <el-input-number v-model="commentForm.targetId" :min="1" :controls="false" style="width: 160px" />
          <span class="dialog__hint">
            对象必须是该学员本人的记录，否则后端返回 404 —— 这一步不做前端猜测
          </span>
        </el-form-item>
        <el-form-item label="评分">
          <el-rate v-model="commentForm.rating" :max="5" allow-half="false" clearable />
          <span class="dialog__hint">可留空：只想说两句时不必打分</span>
        </el-form-item>
        <el-form-item label="点评内容">
          <el-input
            v-model="commentForm.content"
            type="textarea"
            :rows="5"
            maxlength="500"
            show-word-limit
            placeholder="写具体一点：哪个动作、哪一段、下次怎么改（至少 10 个字）"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="commentVisible = false">取消</el-button>
        <el-button type="primary" :loading="commentSaving" @click="submitComment">发送点评</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.inbox {
  margin-top: 16px;
}

.inbox__head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
}

.inbox__title {
  font-weight: 600;
}

.inbox__target {
  margin: 0 0 10px;
  font-weight: 600;
}

.comments {
  margin-top: 20px;
  border-top: 1px solid var(--border, #ebeef5);
  padding-top: 16px;
}
.comments__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}
.comments__head h4 {
  margin: 0;
  font-size: 14px;
}
.comment {
  padding: 10px 0;
  border-bottom: 1px dashed var(--border, #ebeef5);
}
.comment:last-child {
  border-bottom: none;
}
.comment__meta {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  color: var(--text-muted, #909399);
}
.comment__rating {
  color: #e6a23c;
  font-weight: 600;
}
.comment__time {
  margin-left: auto;
}
.comment__text {
  margin: 6px 0 0;
  font-size: 13px;
  line-height: 1.6;
  white-space: pre-wrap;
}
.comment__empty {
  margin: 8px 0;
  font-size: 13px;
  color: var(--text-muted, #909399);
}
.dialog__hint {
  margin-left: 10px;
  font-size: 12px;
  color: var(--text-muted, #909399);
}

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