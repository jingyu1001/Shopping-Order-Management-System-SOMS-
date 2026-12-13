<script setup>
// ==========================================================================
// P01 登录页 —— 阶段二：接 POST /api/auth/login（契约 v1.0 §1.2，dev-2 边界）
// 独立极简页，不套 FrontLayout；浅灰底全屏居中 400px 白卡片。
// 成功 → store.setLogin(res.data)（契约形状 {token,expiresIn,user}，store 唯一归一化点）
//       → ADMIN 跳 /admin，CUSTOMER 按 ?redirect= 回跳（默认 /）。
// 错误文案由拦截器原样 ElMessage（防枚举「用户名或密码错误」/禁用 403「账号已被禁用，请联系管理员」）。
// ==========================================================================
import { reactive, ref, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { login } from '@/api/auth'
import { useUserStore } from '@/stores/user'
import { useCartStore } from '@/stores/cart'
import '@/assets/styles/front.css'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const cartStore = useCartStore()

const formRef = ref(null)
const loading = ref(false)
const form = reactive({ username: '', password: '' })

// 前端校验：非空（布局 P01；格式/防枚举/禁用判断由后端负责，文案原样展示）
const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

// ?redirect= 回跳参数（游客加购/下单被引导登录时用）：
// 只接受站内路径（以 / 开头且非 // 开头），防开放重定向
const redirect = computed(() => {
  const r = route.query.redirect
  return typeof r === 'string' && r.startsWith('/') && !r.startsWith('//') ? r : '/'
})

// 提交：校验通过 → 登录 → setLogin → 按 role 跳转（只消费 store.isAdmin，不自行数值判断）
async function onSubmit() {
  if (!formRef.value || loading.value) return // loading 守卫：同步双击亦防重复
  try {
    await formRef.value.validate()
  } catch {
    return // 校验失败：表单已内联红字提示
  }
  loading.value = true
  try {
    const res = await login({ username: form.username.trim(), password: form.password })
    // 契约 v1.0 §1.2：data={token,expiresIn,user{userId,username,nickname,role}}；
    // setLogin 契约形状直传（dev-3 store 归一化 role 并持久化）
    userStore.setLogin(res.data)
    cartStore.fetchCart() // 登录成功拉购物车徽标（dev-3 契约调用点；不阻塞跳转）
    ElMessage.success('登录成功')
    if (userStore.isAdmin) {
      router.push('/admin')
    } else {
      router.push(redirect.value)
    }
  } catch {
    // 错误提示已由 http.js 拦截器按契约 msg 原样展示（400 防枚举/403 禁用/500 繁忙），
    // 此处不重复弹错、不做 mock 成功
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
      <h1 class="auth-title">登录 SOMS</h1>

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
            placeholder="请输入用户名"
            maxlength="20"
            autocomplete="username"
          />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            placeholder="请输入密码"
            maxlength="20"
            autocomplete="current-password"
          />
        </el-form-item>
        <!-- 通栏主按钮「登 录」（回车提交由原生 form submit 触发） -->
        <el-button
          class="auth-submit"
          type="primary"
          size="large"
          native-type="submit"
          :loading="loading"
        >
          登 录
        </el-button>
      </el-form>

      <div class="auth-foot">没有账号？<router-link to="/register">去注册</router-link></div>
    </div>
  </div>
</template>