<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const formRef = ref<FormInstance>()
const loading = ref(false)
const form = reactive({ phone: '13800000001', password: 'fitmate123' })

const rules: FormRules = {
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 8, max: 64, message: '密码长度 8–64 位', trigger: 'blur' },
  ],
}

async function handleSubmit() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    const result = await auth.login(form.phone, form.password)
    ElMessage.success(`欢迎回来，${result.nickname}`)
    // 按角色落首页：教练没有会员的计划/打卡数据，落在概览只会看到一堆 403
    const fallback = result.role === 'COACH' ? '/coach' : result.role === 'ADMIN' ? '/admin' : '/dashboard'
    const redirect = (route.query.redirect as string | undefined) ?? fallback
    await router.replace(redirect)
  } catch {
    // 具体错误由 axios 拦截器统一提示，这里只需恢复按钮状态
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login">
    <div class="login__panel">
      <div class="login__brand">
        <span class="login__mark">F</span>
        <div>
          <h1 class="login__title">FitMate</h1>
          <p class="login__subtitle">训练记录与容量分析</p>
        </div>
      </div>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-position="top"
        size="large"
        @keyup.enter="handleSubmit"
      >
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="form.phone" placeholder="请输入手机号" autocomplete="username" />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="请输入密码"
            show-password
            autocomplete="current-password"
          />
        </el-form-item>
        <el-button
          class="login__submit"
          type="primary"
          size="large"
          :loading="loading"
          @click="handleSubmit"
        >
          登录
        </el-button>
      </el-form>

      <div class="login__hint">
        <p class="login__hint-title">演示账号（种子数据）</p>
        <ul class="login__hint-list">
          <li>会员 张伟：13800000001 / fitmate123</li>
          <li>教练 李强：13800000002 / fitmate123</li>
          <li>管理员：13800000003 / fitmate123</li>
        </ul>
      </div>
    </div>

    <p class="login__foot">FitMate · 软件体系结构课程项目</p>
  </div>
</template>

<style scoped>
.login {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  min-height: 100%;
  padding: 32px 16px;
  background: radial-gradient(circle at 20% 20%, #eaf1ff 0, #f5f7fa 45%, #f5f7fa 100%);
}

.login__panel {
  width: 380px;
  padding: 28px 28px 22px;
  background: #fff;
  border: 1px solid var(--fm-border);
  border-radius: 14px;
  box-shadow: 0 8px 30px rgba(16, 24, 40, 0.07);
}

.login__brand {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 22px;
}

.login__mark {
  display: grid;
  place-items: center;
  width: 42px;
  height: 42px;
  border-radius: 12px;
  background: var(--fm-primary);
  color: #fff;
  font-size: 20px;
  font-weight: 700;
}

.login__title {
  margin: 0;
  font-size: 20px;
  font-weight: 650;
}

.login__subtitle {
  margin: 2px 0 0;
  font-size: 13px;
  color: var(--fm-text-secondary);
}

.login__submit {
  width: 100%;
  margin-top: 4px;
}

.login__hint {
  margin-top: 20px;
  padding: 12px 14px;
  background: #f7f9fc;
  border: 1px dashed var(--fm-border);
  border-radius: 8px;
  font-size: 12px;
  color: var(--fm-text-secondary);
}

.login__hint-title {
  margin: 0 0 6px;
  font-weight: 600;
  color: var(--fm-text);
}

.login__hint-list {
  margin: 0;
  padding-left: 16px;
  line-height: 1.7;
}

.login__foot {
  margin-top: 18px;
  font-size: 12px;
  color: #9aa4b2;
}
</style>