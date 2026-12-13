<script setup>
// ==========================================================================
// P01 登录页（布局设计 v1.0 §5 P01 / 线框 login.html，dev-2 边界）
// 独立极简页，不套 FrontLayout；浅灰底全屏居中 400px 白卡片。
// 阶段一：静态结构 + 前端非空校验 + 预留接口调用（后端 POST /api/auth/login 阶段二实现）。
// 失败由 http.js 拦截器统一 ElMessage 提示，不做 mock 成功。
// ==========================================================================
import { reactive, ref, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { login } from '@/api/auth'
import { useUserStore } from '@/stores/user'
import '@/assets/styles/front.css'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const formRef = ref(null)
const loading = ref(false)
const form = reactive({ username: '', password: '' })

// 前端校验：非空（布局 P01；不做验证码/第三方登录/记住我）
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

// 提交：校验通过 → 调登录接口 → 成功按角色跳转（ADMIN → /admin，CUSTOMER → redirect 回跳）
async function onSubmit() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return // 校验失败：表单已内联红字提示
  }
  loading.value = true
  try {
    const res = await login({ username: form.username.trim(), password: form.password })
    // 拦截器契约（dev-3 http.js）：code=200 resolve 整个 Result{code,msg,data}
    const data = res.data || {}
    // userInfo 字段契约已与 dev-3 定稿（auth.js 注释已统一）；保留 user 兜底作阶段二后端落地的防御
    const userInfo = data.userInfo || data.user || null
    userStore.setLogin({ token: data.token, userInfo })
    ElMessage.success('登录成功')
    if (userStore.isAdmin) {
      router.push('/admin')
    } else {
      router.push(redirect.value)
    }
  } catch {
    // 失败提示已由 http.js 拦截器统一处理（ElMessage 显示后端 msg / 网络错误友好提示），
    // 此处不重复弹错；阶段一后端未实现，调用必然失败，属预期行为，不做 mock 成功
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