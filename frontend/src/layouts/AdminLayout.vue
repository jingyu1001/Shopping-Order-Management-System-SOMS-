<script setup>
// 后台外壳（布局 §3.2）：208px 白底侧栏 + 56px 顶栏（面包屑+管理员下拉）+ 浅灰内容区 padding24
// 激活菜单：主色文字 + 浅主色底 + 左 3px 主色竖条；图标用 Element Plus 官方线性单色图标（lead 已批）
// 阶段二真实化：菜单激活态随路由、面包屑显示当前页真实标题（首项可点回仪表盘）、
// 管理员昵称读 user store（/me 刷新恢复后自动更新）、退出登录清 token 跳登录页
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Odometer, FolderOpened, Goods, Tickets, User, ArrowDown } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const user = useUserStore()

// 5 个后台菜单项（P10~P14）
const menus = [
  { path: '/admin', label: '仪表盘', icon: Odometer },
  { path: '/admin/categories', label: '分类管理', icon: FolderOpened },
  { path: '/admin/products', label: '商品管理', icon: Goods },
  { path: '/admin/orders', label: '订单管理', icon: Tickets },
  { path: '/admin/users', label: '用户管理', icon: User }
]

// 仪表盘仅精确匹配 /admin；其余按前缀匹配（含子路径）
function isActive(item) {
  if (item.path === '/admin') return route.path === '/admin'
  return route.path === item.path || route.path.startsWith(item.path + '/')
}

const currentTitle = computed(() => route.meta.title || '')

function onCommand(command) {
  if (command === 'logout') {
    user.logout()
    ElMessage.success('已退出登录')
    router.push('/login')
  }
}
</script>

<template>
  <div class="admin-layout">
    <!-- 侧栏：白底 208px，右边框 1px，固定 -->
    <aside class="admin-sidebar">
      <div class="admin-logo">
        <!-- A1 Logo（artist 交付、designer 核验通过，2026-12-13 入位；单主色线稿+字标） -->
        <img class="admin-logo__img" src="/assets/brand/logo.svg" alt="SOMS" />
        <span class="admin-logo__text">后台</span>
      </div>
      <nav class="admin-menu">
        <router-link
          v-for="item in menus"
          :key="item.path"
          :to="item.path"
          class="admin-menu__item"
          :class="{ 'is-active': isActive(item) }"
        >
          <el-icon :size="16"><component :is="item.icon" /></el-icon>
          <span>{{ item.label }}</span>
        </router-link>
      </nav>
    </aside>

    <div class="admin-main">
      <!-- 顶栏：56px 白底，面包屑 + 管理员下拉（退出） -->
      <header class="admin-header">
        <el-breadcrumb separator="/">
          <el-breadcrumb-item :to="{ path: '/admin' }">后台</el-breadcrumb-item>
          <el-breadcrumb-item>{{ currentTitle }}</el-breadcrumb-item>
        </el-breadcrumb>
        <el-dropdown trigger="click" @command="onCommand">
          <span class="admin-user">
            {{ user.nickname || '管理员' }}
            <el-icon :size="12"><ArrowDown /></el-icon>
          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="logout">退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </header>

      <!-- 内容区：浅灰底 padding24，页面卡片白底 -->
      <main class="admin-content">
        <router-view />
      </main>
    </div>
  </div>
</template>

<style scoped>
/* BUG-S1-001（F8）修复：后台外壳盒模型统一 border-box——
   根因：默认 content-box 下 56px 内容高 + 1px 下边框 = 57px 外高、208px 内容宽 + 1px 右边框 = 209px 外宽，
   且 admin-main margin-left 208 与侧栏外宽 209 产生 1px 搭接。
   修复后：顶栏外高精确 56px、侧栏外宽精确 208px（含边框），与布局 §2.5 规格一致。
   采用 tester 建议的 :where 低优先级 reset，与 FrontLayout 同族修正对齐。 */
:where(.admin-layout, .admin-sidebar, .admin-logo, .admin-header, .admin-content) {
  box-sizing: border-box;
}
.admin-layout {
  min-height: 100vh;
}
.admin-sidebar {
  position: fixed;
  top: 0;
  left: 0;
  bottom: 0;
  width: var(--admin-sidebar-w); /* 外宽 208px 含右侧 1px 边框（border-box，见顶部 reset） */
  background: var(--bg-surface);
  border-right: 1px solid var(--border);
  display: flex;
  flex-direction: column;
  z-index: 10;
}
.admin-logo {
  height: var(--admin-header-h); /* 外高 56px 含底部 1px 分隔线（border-box） */
  display: flex;
  align-items: center;
  gap: var(--space-2);
  padding: 0 var(--space-4);
  border-bottom: 1px solid var(--divider);
  flex-shrink: 0;
}
.admin-logo__img {
  height: 28px; /* 布局 §3.1：Logo 高 28px */
  width: auto;
  display: block;
}
.admin-logo__text {
  font-size: var(--font-size-md);
  font-weight: 600;
  color: var(--text-primary);
}
.admin-menu {
  display: flex;
  flex-direction: column;
  padding: var(--space-2) 0;
}
.admin-menu__item {
  height: 44px;
  display: flex;
  align-items: center;
  gap: var(--space-2);
  padding: 0 var(--space-4);
  border-left: 3px solid transparent;
  color: var(--text-secondary);
  font-size: var(--font-size-base);
}
.admin-menu__item:hover {
  background: var(--bg-muted);
  color: var(--text-primary);
}
.admin-menu__item.is-active {
  color: var(--color-primary);
  background: var(--color-primary-bg);
  border-left-color: var(--color-primary);
  font-weight: 600;
}
.admin-main {
  margin-left: var(--admin-sidebar-w);
}
.admin-header {
  height: var(--admin-header-h); /* 外高精确 56px 含下边框 1px（border-box，BUG-S1-001） */
  background: var(--bg-surface);
  border-bottom: 1px solid var(--border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 var(--space-5);
  position: sticky;
  top: 0;
  z-index: 9;
}
.admin-user {
  display: flex;
  align-items: center;
  gap: var(--space-1);
  cursor: pointer;
  color: var(--text-primary);
  font-size: var(--font-size-base);
  outline: none;
}
.admin-content {
  background: var(--bg-page);
  padding: var(--space-5);
  min-height: calc(100vh - var(--admin-header-h));
}
</style>