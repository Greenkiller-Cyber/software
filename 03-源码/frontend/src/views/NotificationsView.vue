<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  fetchNotifications,
  markAllNotificationsRead,
  markNotificationRead,
} from '@/api/endpoints'
import type { NotificationVO } from '@/api/types'

const loading = ref(false)
const unreadOnly = ref(false)
const items = ref<NotificationVO[]>([])

const unreadCount = computed(() => items.value.filter((n) => !n.read).length)

const TYPE_LABEL: Record<string, string> = {
  REPORT: '训练报告',
  REMINDER: '提醒',
  AUDIT: '审核',
  COMMENT: '评论',
}

async function load() {
  loading.value = true
  try {
    items.value = await fetchNotifications({ unreadOnly: unreadOnly.value, limit: 50 })
  } catch {
    items.value = []
  } finally {
    loading.value = false
  }
}

async function handleRead(item: NotificationVO) {
  if (item.read) return
  try {
    await markNotificationRead(item.id)
    item.read = true
    item.readAt = new Date().toISOString()
  } catch {
    // 失败提示由拦截器负责
  }
}

async function handleReadAll() {
  try {
    const result = await markAllNotificationsRead()
    items.value.forEach((n) => {
      n.read = true
    })
    ElMessage.success(result.updated ? `已标记 ${result.updated} 条为已读` : '没有未读消息')
    if (unreadOnly.value) await load()
  } catch {
    // 同上
  }
}

async function toggleFilter() {
  await load()
}

function formatTime(value: string) {
  return value?.replace('T', ' ').slice(0, 16) ?? ''
}

onMounted(load)
</script>

<template>
  <div class="fm-page">
    <div class="fm-page__head">
      <div>
        <h2 class="fm-page__title">消息中心</h2>
        <p class="fm-page__desc">
          训练结束等事件由后端异步生成通知（Outbox → 中继 → 消费者），点开即标记已读
        </p>
      </div>
      <div class="head-actions">
        <el-switch
          v-model="unreadOnly"
          active-text="只看未读"
          @change="toggleFilter"
        />
        <el-button plain :disabled="!unreadCount" @click="handleReadAll">全部已读</el-button>
      </div>
    </div>

    <div class="fm-card" v-loading="loading">
      <ul v-if="items.length" class="notice-list">
        <li
          v-for="item in items"
          :key="item.id"
          class="notice"
          :class="{ 'notice--unread': !item.read }"
          @click="handleRead(item)"
        >
          <span class="notice__dot" aria-hidden="true" />
          <div class="notice__main">
            <div class="notice__head">
              <span class="notice__title">{{ item.title }}</span>
              <el-tag size="small" type="info" effect="plain">
                {{ TYPE_LABEL[item.type] ?? item.type }}
              </el-tag>
            </div>
            <p class="notice__message">{{ item.message ?? '—' }}</p>
          </div>
          <span class="notice__time">{{ formatTime(item.createdAt) }}</span>
        </li>
      </ul>
      <el-empty v-else :description="unreadOnly ? '没有未读消息' : '还没有消息'" />
    </div>
  </div>
</template>

<style scoped>
.head-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.notice-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.notice {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 14px 18px;
  border-bottom: 1px solid var(--fm-border);
  cursor: pointer;
  transition: background 0.15s;
}

.notice:last-child {
  border-bottom: none;
}

.notice:hover {
  background: #f8fafc;
}

.notice__dot {
  width: 7px;
  height: 7px;
  margin-top: 7px;
  border-radius: 50%;
  background: transparent;
  flex-shrink: 0;
}

.notice--unread .notice__dot {
  background: var(--fm-primary);
}

.notice__main {
  flex: 1;
  min-width: 0;
}

.notice__head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.notice__title {
  font-weight: 600;
}

.notice--unread .notice__title {
  color: var(--fm-primary);
}

.notice__message {
  margin: 4px 0 0;
  color: var(--fm-text-secondary);
  font-size: 13px;
  line-height: 1.6;
}

.notice__time {
  flex-shrink: 0;
  color: #98a2b3;
  font-size: 12px;
}
</style>