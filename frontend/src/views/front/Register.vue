<script setup>
// ==========================================================================
// P02 注册页 —— 阶段二：接 POST /api/auth/register（契约 v1.0 §1.1，dev-2 边界）
// 与登录页同构：浅灰底全屏居中 400px 白卡片，独立极简页不套 FrontLayout。
// 请求体含 confirmPassword（契约必填）；昵称缺省/空串时后端取 username。
// 注册成功不发 token：ElMessage 成功 → 跳 /login；后端 400 文案（「用户名已被注册」等）拦截器原样展示。
// ==========================================================================
import { reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { register } from '@/api/auth'
import '@/assets/styles/front.css'

const router = useRouter()

const formRef = ref(null)
const loading = ref(false)
const form = reactive({ username: '', password: '', confirmPassword: '', nickname: '' })

// 即时校验规则（契约 §1.1：用户名 4~20 位字母数字下划线；密码 6~20 位；两次一致；昵称≤30 可选）
const rules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    {
      pattern: /^[A-Za-z0-9_]{4,20}$/,
      message: '4~20 位字母、数字、下划线',
      trigger: 'blur'
    }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度 6~20 位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== form.password) {
          callback(new Error('两次输入的密码不一致'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ],
  nickname: [{ max: 30, message: '昵称不超过 30 字', trigger: 'blur' }]
}

// 即时校验：密码变化时，若确认密码已填则联动重校验
watch(
  () => form.password,
  () => {
    if (form.confirmPassword && formRef.value) {
      formRef.value.validateField('confirmPassword').catch(() => {})
    }
  }
)

// 提交：校验通过 → 注册（含 confirmPassword）→ 成功提示并跳登录页（不发 token）
async function onSubmit() {
  if (!formRef.value || loading.value) return // loading 守卫：同步双击亦防重复
  try {
    await formRef.value.validate()
  } catch {
    return // 校验失败：表单已内联红字提示
  }
  loading.value = true
  try {
    // 契约 v1.0 §1.1：confirmPassword 必填；nickname 缺省/空串时后端取 username
    const payload = {
      username: form.username.trim(),
      password: form.password,
      confirmPassword: form.confirmPassword
    }
    if (form.nickname.trim()) {
      payload.nickname = form.nickname.trim()
    }
    await register(payload)
    ElMessage.success('注册成功，请登录')
    router.push('/login')
  } catch {
    // 失败提示已由 http.js 拦截器按契约 msg 原样展示（「用户名已被注册」/字段校验消息），
    // 不重复弹错、不做 mock 成功
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth-page">
    <div class="auth-card">
      <!-- Logo：素材 A1 已入位（dev-3，2026-12-13），svg 含 SOMS 字标 -->
      <div class="auth-brand">
        <img src="/assets/brand/logo.svg" alt="SOMS" class="logo-img" />
        <div class="sub">购物订单管理系统</div>
      </div>
      <h1 class="auth-title">注册 SOMS</h1>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-position="top"
        @submit.prevent="onSubmit"
      >
        <el-form-item label="用户名" prop="username">
          <el-input
            v-model="form.username"
            placeholder="4~20 位字母、数字、下划线"
            maxlength="20"
            autocomplete="username"
          />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            placeholder="6~20 位"
            maxlength="20"
            autocomplete="new-password"
          />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input
            v-model="form.confirmPassword"
            type="password"
            show-password
            placeholder="再次输入密码"
            maxlength="20"
            autocomplete="new-password"
          />
        </el-form-item>
        <el-form-item label="昵称（可选）" prop="nickname">
          <el-input v-model="form.nickname" placeholder="怎么称呼你？" maxlength="30" />
        </el-form-item>
        <!-- 通栏主按钮「注 册」 -->
        <el-button
          class="auth-submit"
          type="primary"
          size="large"
          native-type="submit"
          :loading="loading"
        >
          注 册
        </el-button>
      </el-form>

      <div class="auth-foot">已有账号？<router-link to="/login">去登录</router-link></div>
    </div>
  </div>
</template>