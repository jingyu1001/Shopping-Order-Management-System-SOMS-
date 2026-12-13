<script setup>
// ==========================================================================
// 前台外壳 FrontLayout（布局设计 v1.0 §3.1，dev-2 边界）
// 结构：64px 白底吸顶顶栏 + 1200px 居中容器 router-view + 单行灰字底栏。
// 登录/注册页不套本外壳（独立极简页，路由由 dev-3 定义）。
// 阶段二：分类下拉接 GET /api/categories；阶段三：购物车徽标接 cart store（count=Σquantity，0 不显示）；
// 登录态/昵称/角色全部消费 user store（setUser 归一化，main.js 刷新自动 getMe 恢复）。
// 修正记录（2026-12-13，lead/designer 线框修正同步）：
//   1) 搜索按钮 flex:none + white-space:nowrap 保单行；输入框 flex:1 min-width:0；
//   2) 容器 border-box：max-width 1200 含左右 padding 24 → 内容 1152 → 4 列 gap16 卡片 276px；
//   3) Logo 素材 A1 已入位（dev-3），占位文字换 <img>（高 28px + 站名）。
// ==========================================================================
import { ref, computed, watch, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowDown } from '@element-plus/icons-vue' // 仅下拉箭头（架构 §2 裁定用途内）
import { useUserStore } from '@/stores/user'
import { useCartStore } from '@/stores/cart'
import { getCategories } from '@/api/product'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

// 搜索关键词：回车/点「搜索」触发 FR-04，跳首页带 keyword（分类与搜索可叠加）
const keyword = ref('')
// 搜索框回显路由上的 keyword（首页结果提示行同源）
watch(
  () => route.query.keyword,
  (v) => {
    keyword.value = typeof v === 'string' ? v : ''
  },
  { immediate: true }
)

// 购物车徽标：阶段三真实数量（cart store count=Σquantity，0 不显示，dev-3 契约）
const cartStore = useCartStore()
const cartCount = computed(() => cartStore.count)

// 分类下拉：阶段二接 GET /api/categories（契约 §2.1；失败容错空列表，不阻塞浏览）
const categories = ref([])
onMounted(async () => {
  try {
    const res = await getCategories()
    categories.value = res.data || []
  } catch {
    // 拦截器已提示；下拉容错为空
  }
})

// 登录态与角色（只消费 dev-3 user store getter；role 经 setUser 归一化恒字符串 CUSTOMER/ADMIN）
const isLogin = computed(() => userStore.isLoggedIn)
const displayName = computed(() => userStore.nickname || '用户')
const isAdmin = computed(() => userStore.isAdmin)
// 首页导航激活态
const homeActive = computed(() => route.path === '/')

// 购物车：挂载持 token 拉取；任何退出路径（菜单退出/改密/401 拦截器）清本地购物车
onMounted(() => {
  if (userStore.isLoggedIn) cartStore.fetchCart()
})
watch(isLogin, (v) => {
  if (!v) cartStore.clearLocal()
})

// 搜索：跳首页带 keyword（空关键词则清掉参数）
function onSearch() {
  const kw = keyword.value.trim()
  router.push({ path: '/', query: kw ? { keyword: kw } : {} })
}

// 分类下拉：点击跳首页带 categoryId（布局 §3.1；分类数据已接 GET /api/categories）
function onCategory(id) {
  router.push({ path: '/', query: { categoryId: String(id) } })
}

// 用户菜单命令：个人中心 / 我的订单 / 进入后台（仅管理员）/ 退出登录
function onUserCommand(cmd) {
  if (cmd === 'logout') {
    userStore.logout() // 退出 = 前端清 token（架构 §7.5）
    cartStore.clearLocal() // 清本地购物车（dev-3 契约；watch 兜底同效）
    ElMessage.success('已退出登录')
    router.push('/')
  } else if (cmd === 'profile') {
    router.push('/profile')
  } else if (cmd === 'orders') {
    router.push('/orders')
  } else if (cmd === 'admin') {
    router.push('/admin')
  }
}
</script>

<template>
  <div class="front-shell">
    <!-- 顶栏：64px 白底吸顶，下边框 1px -->
    <header class="front-header">
      <div class="front-container header-inner">
        <!-- Logo：素材 A1 已入位（dev-3，2026-12-13），svg 自带 SOMS 字标，高 28px + 站名（布局 §3.1） -->
        <router-link to="/" class="logo">
          <img src="/assets/brand/logo.svg" alt="SOMS" class="logo-img" />
          <span class="sub">购物订单管理系统</span>
        </router-link>

        <!-- 导航：首页链接 + 分类下拉（真实分类 GET /api/categories） -->
        <nav class="front-nav">
          <router-link to="/" :class="{ on: homeActive }">首页</router-link>
          <el-dropdown trigger="click" @command="onCategory">
            <span class="nav-drop">
              分类<el-icon class="el-icon--right"><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item v-for="c in categories" :key="c.id" :command="c.id">
                  {{ c.name }}
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </nav>

        <!-- 搜索框：宽 240px（§2.5），回车触发 FR-04；按钮单行不竖排（designer 线框修正同步） -->
        <div class="front-search">
          <el-input
            v-model="keyword"
            placeholder="搜索商品名称"
            clearable
            @keyup.enter="onSearch"
            @clear="onSearch"
          />
          <el-button @click="onSearch">搜索</el-button>
        </div>

        <!-- 购物车入口：文字 + 主色小圆点徽标（阶段三真实数量，0 不显示） -->
        <router-link to="/cart" class="front-cart">
          购物车<span v-if="cartCount > 0" class="badge">{{ cartCount }}</span>
        </router-link>

        <!-- 用户菜单：未登录「登录 / 注册」链接；已登录昵称下拉 -->
        <div class="front-user">
          <template v-if="!isLogin">
            <router-link to="/login">登录</router-link>
            <span class="sep">/</span>
            <router-link to="/register">注册</router-link>
          </template>
          <el-dropdown v-else trigger="click" @command="onUserCommand">
            <span class="nav-drop">
              <!-- A5 默认头像（素材已入位；不做上传，布局 P09） -->
              <img src="/assets/brand/avatar-default.svg" alt="" class="avatar-mini" />
              {{ displayName }}<el-icon class="el-icon--right"><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                <el-dropdown-item command="orders">我的订单</el-dropdown-item>
                <!-- 管理员登录前台时额外显示「进入后台」（布局 §3.1） -->
                <el-dropdown-item v-if="isAdmin" command="admin" divided>进入后台</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </div>
    </header>

    <!-- 内容区：1200px 居中容器，页面上下留白 24~48（§2.4/§2.5） -->
    <main class="front-container front-main">
      <router-view />
    </main>

    <!-- 底栏：单行灰字，无链接堆砌、无多列导航（布局 §3.1） -->
    <footer class="front-footer">SOMS 购物订单管理系统 · 软件工程实训项目二 © 2026</footer>
  </div>
</template>

<style scoped>
/* 盒模型统一 border-box（index.html 无全局 reset）：
   容器 max-width 1200 含左右 padding 24 → 内容 1152 → 4 列 gap16 卡片 276px（§2.5，designer 线框修正同步） */
:where(.front-shell, .front-header, .front-container, .front-search, .front-cart .badge) {
  box-sizing: border-box;
}

/* 外壳：浅灰底，flex 纵向布局让底栏贴底（短页面不留大空白） */
.front-shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--bg-page);
}

/* 顶栏：64px 白底吸顶（§2.5） */
.front-header {
  height: var(--front-header-h);
  background: var(--bg-surface);
  border-bottom: 1px solid var(--border);
  position: sticky;
  top: 0;
  z-index: 10;
}

/* 内容容器：max 1200px 居中，左右 padding 24px（§2.5） */
.front-container {
  width: 100%;
  max-width: var(--container-max);
  margin: 0 auto;
  padding-left: var(--space-5);
  padding-right: var(--space-5);
}
.header-inner {
  display: flex;
  align-items: center;
  gap: var(--space-5);
  height: 100%;
}

/* Logo：A1 素材（svg 含 SOMS 字标），高 28px（布局 §3.1） */
.logo {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}
.logo .logo-img {
  height: 28px;
  width: auto;
  display: block;
}
.logo .sub {
  font-size: var(--font-size-xs);
  color: var(--text-placeholder);
  font-weight: 400;
}

/* 导航：首页链接激活态主色 600 */
.front-nav {
  display: flex;
  align-items: center;
  gap: var(--space-4);
  font-size: var(--font-size-base);
}
.front-nav a {
  color: var(--text-primary);
}
.front-nav a.on {
  color: var(--color-primary);
  font-weight: 600;
}
.nav-drop {
  display: inline-flex;
  align-items: center;
  cursor: pointer;
  color: var(--text-primary);
  font-size: var(--font-size-base);
  outline: none;
}

/* 搜索框：240px（任务单/§2.5），输入框与按钮拼接；
   输入框 flex:1 min-width:0，按钮 flex:none + nowrap 保单行（designer 线框修正同步） */
.front-search {
  display: flex;
  width: 240px;
  margin-left: auto;
}
.front-search :deep(.el-input) {
  flex: 1;
  min-width: 0;
}
.front-search :deep(.el-input__wrapper) {
  border-radius: var(--radius-sm) 0 0 var(--radius-sm);
}
.front-search .el-button {
  flex: none;
  white-space: nowrap;
  margin-left: -1px;
  border-left: none;
  border-radius: 0 var(--radius-sm) var(--radius-sm) 0;
}

/* 购物车入口 + 主色小圆点徽标（白字取 --bg-surface 令牌，不私自定义彩色） */
.front-cart {
  position: relative;
  color: var(--text-primary);
  font-size: var(--font-size-base);
  white-space: nowrap;
}
.front-cart .badge {
  position: absolute;
  top: -8px;
  right: -14px;
  background: var(--color-primary);
  color: var(--bg-surface);
  font-size: var(--font-size-xs);
  min-width: 16px;
  height: 16px;
  border-radius: var(--radius-lg);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 0 var(--space-1);
}

/* 用户区：未登录「登录 / 注册」文字链接 */
.front-user {
  display: flex;
  align-items: center;
  gap: var(--space-1);
  font-size: var(--font-size-base);
  white-space: nowrap;
}
.front-user .sep {
  color: var(--text-placeholder);
}
/* A5 默认头像（顶栏用户菜单，24px 圆形单色） */
.avatar-mini {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  margin-right: var(--space-1);
}

/* 内容区：页面上下留白 24 / 48（§2.4） */
.front-main {
  flex: 1;
  padding-top: var(--space-5);
  padding-bottom: var(--space-7);
}

/* 底栏：白底上边框，单行灰字，高约 80px（§2.5） */
.front-footer {
  border-top: 1px solid var(--border);
  background: var(--bg-surface);
  padding: var(--space-6) 0;
  text-align: center;
  color: var(--text-placeholder);
  font-size: var(--font-size-xs);
}
</style>