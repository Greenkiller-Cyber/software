<script setup lang="ts">
// 根组件只负责挂载路由出口与初始化用户信息
import { onMounted } from 'vue'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()

onMounted(() => {
  // 刷新页面后令牌仍在 sessionStorage，但用户信息在内存里，需要补拉一次
  void auth.loadMe()
})
</script>

<template>
  <router-view />
</template>