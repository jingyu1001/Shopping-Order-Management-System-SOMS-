// 路由表 + 全局守卫（总览 §2 共享契约：懒加载路径固定，dev-2 按此建 front 视图）
// 14 页面路由：前台 9（登录/注册独立页 + FrontLayout 内 7）+ 后台 5（AdminLayout 内）
import { createRouter, createWebHistory } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'

const routes = [
  // ---------- 独立页（不套 FrontLayout，布局 §3.1） ----------
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/front/Login.vue'),
    meta: { title: '登录' }
  },
  {
    path: '/register',
    name: 'Register',
    component: () => import('@/views/front/Register.vue'),
    meta: { title: '注册' }
  },
  // ---------- 前台（FrontLayout 外壳，dev-2 负责） ----------
  {
    path: '/',
    component: () => import('@/layouts/FrontLayout.vue'),
    children: [
      {
        path: '',
        name: 'Home',
        component: () => import('@/views/front/Home.vue'),
        meta: { title: '首页' }
      },
      {
        path: 'product/:id',
        name: 'ProductDetail',
        component: () => import('@/views/front/ProductDetail.vue'),
        meta: { title: '商品详情' }
      },
      {
        path: 'cart',
        name: 'Cart',
        component: () => import('@/views/front/Cart.vue'),
        meta: { title: '购物车', requiresAuth: true }
      },
      {
        path: 'checkout',
        name: 'Checkout',
        component: () => import('@/views/front/Checkout.vue'),
        meta: { title: '确认订单', requiresAuth: true }
      },
      {
        path: 'orders',
        name: 'OrderList',
        component: () => import('@/views/front/OrderList.vue'),
        meta: { title: '我的订单', requiresAuth: true }
      },
      {
        path: 'orders/:id',
        name: 'OrderDetail',
        component: () => import('@/views/front/OrderDetail.vue'),
        meta: { title: '订单详情', requiresAuth: true }
      },
      {
        path: 'profile',
        name: 'Profile',
        component: () => import('@/views/front/Profile.vue'),
        meta: { title: '个人中心', requiresAuth: true }
      }
    ]
  },
  // ---------- 后台（AdminLayout 外壳，dev-3 负责；守卫需 ADMIN） ----------
  {
    path: '/admin',
    component: () => import('@/layouts/AdminLayout.vue'),
    meta: { requiresAdmin: true },
    children: [
      {
        path: '',
        name: 'AdminDashboard',
        component: () => import('@/views/admin/Dashboard.vue'),
        meta: { title: '仪表盘', requiresAdmin: true }
      },
      {
        path: 'categories',
        name: 'AdminCategories',
        component: () => import('@/views/admin/CategoryManage.vue'),
        meta: { title: '分类管理', requiresAdmin: true }
      },
      {
        path: 'products',
        name: 'AdminProducts',
        component: () => import('@/views/admin/ProductManage.vue'),
        meta: { title: '商品管理', requiresAdmin: true }
      },
      {
        path: 'orders',
        name: 'AdminOrders',
        component: () => import('@/views/admin/OrderManage.vue'),
        meta: { title: '订单管理', requiresAdmin: true }
      },
      {
        path: 'users',
        name: 'AdminUsers',
        component: () => import('@/views/admin/UserManage.vue'),
        meta: { title: '用户管理', requiresAdmin: true }
      }
    ]
  },
  // 兜底：未匹配路径回首页（不计入 14 页面）
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 全局前置守卫（架构 §5：登录态 / ADMIN 角色；阶段二真实化）
// 只消费 user store：requiresAuth 读 store.token（isLoggedIn），requiresAdmin 读 store.isAdmin
// （role 已由 setUser 归一化为字符串，架构 v1.2 §7.1；守卫内禁止数值判断）
// 刷新恢复：main.js 挂载后持 token 调 /api/auth/me 校验，401 由拦截器清 token 跳登录
router.beforeEach((to) => {
  const user = useUserStore()
  // 后台：未登录 → 登录页；顾客误入 → 403 提示并跳首页（布局 §3.2）
  if (to.meta.requiresAdmin) {
    if (!user.isLoggedIn) {
      return { path: '/login', query: { redirect: to.fullPath } }
    }
    if (!user.isAdmin) {
      ElMessage.error('无权限访问后台管理（403）')
      return { path: '/' }
    }
    return true
  }
  // 前台受保护页：购物车/结算/订单/个人中心需登录
  if (to.meta.requiresAuth && !user.isLoggedIn) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  return true
})

// 页面标题跟随路由
router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · SOMS` : 'SOMS 购物订单管理系统'
})

export default router