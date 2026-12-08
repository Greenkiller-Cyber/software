<template>
  <div class="page">
    <div class="page__head">
      <div>
        <h1>我的徽章</h1>
        <p class="muted">
          徽章在每次训练结束后自动结算，不需要手动领取。共 {{ list.length }} 枚，已获得
          <strong>{{ earnedCount }}</strong> 枚。
        </p>
      </div>
    </div>

    <el-card v-loading="loading" shadow="never">
      <div v-if="!list.length" class="empty">还没有徽章定义</div>
      <div v-else class="badges">
        <div
          v-for="badge in list"
          :key="badge.code"
          class="badge"
          :class="{ 'badge--earned': badge.earned }"
        >
          <div class="badge__icon" :class="{ 'badge__icon--earned': badge.earned }">
            {{ badge.earned ? '★' : '☆' }}
          </div>
          <div class="badge__body">
            <div class="badge__title">
              {{ badge.name }}
              <el-tag v-if="badge.earned" type="success" size="small" effect="light">已获得</el-tag>
              <el-tag v-else-if="!badge.ruleAvailable" type="info" size="small" effect="plain">
                暂未开放
              </el-tag>
            </div>
            <div class="badge__desc">{{ badge.conditionDesc }}</div>

            <template v-if="badge.ruleAvailable">
              <el-progress
                :percentage="percentOf(badge)"
                :status="badge.earned ? 'success' : undefined"
                :stroke-width="10"
                :show-text="false"
              />
              <div class="badge__meta">
                <span v-if="badge.earned">获得于 {{ fmt(badge.earnedAt) }}</span>
                <span v-else>进度 {{ progressText(badge) }}</span>
              </div>
            </template>
          </div>
        </div>
      </div>
    </el-card>

    <p class="note muted">
      口径说明：连续打卡按"最近一次训练日往前连续天数"计；今天还没练不算断，
      隔了一整天没练则归零。累计容量取日聚合表（与容量曲线同源），不是前端现算。
    </p>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { fetchMyBadges } from '@/api/endpoints'
import type { BadgeVO } from '@/api/types'

const loading = ref(false)
const list = ref<BadgeVO[]>([])

const earnedCount = computed(() => list.value.filter((b) => b.earned).length)

function percentOf(badge: BadgeVO): number {
  if (badge.earned) return 100
  if (!badge.target) return 0
  const percent = (Number(badge.current) / badge.target) * 100
  return Math.max(0, Math.min(99, Math.floor(percent)))
}

function progressText(badge: BadgeVO): string {
  const current = badge.unit === 'kg'
    ? Number(badge.current).toLocaleString('zh-CN')
    : String(Math.round(Number(badge.current)))
  return `${current} / ${badge.target.toLocaleString('zh-CN')} ${badge.unit}`
}

function fmt(value: string | null): string {
  if (!value) return '—'
  return value.slice(0, 10)
}

onMounted(async () => {
  loading.value = true
  try {
    list.value = await fetchMyBadges()
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.badges {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 16px;
}
.badge {
  display: flex;
  gap: 14px;
  padding: 16px;
  border: 1px solid var(--border);
  border-radius: 10px;
  background: var(--surface);
  opacity: 0.75;
}
.badge--earned {
  opacity: 1;
  border-color: var(--brand);
}
.badge__icon {
  flex: 0 0 44px;
  height: 44px;
  display: grid;
  place-items: center;
  font-size: 26px;
  line-height: 1;
  border-radius: 50%;
  background: rgba(0, 0, 0, 0.04);
  color: var(--text-muted);
}
.badge__icon--earned {
  background: rgba(64, 158, 255, 0.12);
  color: var(--brand);
}
.badge__body {
  flex: 1;
  min-width: 0;
}
.badge__title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: 600;
}
.badge__desc {
  margin: 4px 0 10px;
  font-size: 13px;
  color: var(--text-muted);
}
.badge__meta {
  margin-top: 6px;
  font-size: 12px;
  color: var(--text-muted);
}
.empty {
  padding: 24px;
  text-align: center;
  color: var(--text-muted);
}
.note {
  margin-top: 16px;
  font-size: 13px;
}
</style>