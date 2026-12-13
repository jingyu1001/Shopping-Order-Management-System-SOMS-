// 购物车状态（阶段三任务单 §1.2）：顶栏数量徽标 + 全量条目缓存
// 接口约定（与 dev-2 共享契约，组件只消费 store）：
//   - count getter = Σquantity（徽标数字）；kinds = 种类数
//   - fetchCart()：登录态拉 GET /api/cart/items 刷新 items/count；未登录清空
//   - 刷新时机（dev-2 组件调用）：加购成功 / 改数量 / 删除条目 / 下单成功 / 登录成功 / FrontLayout 挂载
//   - clearLocal()：退出登录时本地清空（user.logout 后调用）
//   - 勾选态与合计：页面本地维护（Cart.vue），不放 store；Cart→Checkout 经路由 query 传勾选 id
import { defineStore } from 'pinia'
import { getCartItems } from '@/api/cart'
import { useUserStore } from './user'

export const useCartStore = defineStore('cart', {
  state: () => ({
    // items 元素结构见契约 §2.1（含实时 unitPrice/stock/productStatus/valid）
    items: [],
    loading: false
  }),
  getters: {
    // 徽标 = 商品总件数（Σquantity）；0 时前台不显示徽标
    count: (state) => state.items.reduce((sum, it) => sum + (it.quantity || 0), 0),
    kinds: (state) => state.items.length
  },
  actions: {
    async fetchCart() {
      const user = useUserStore()
      if (!user.isLoggedIn) {
        this.items = []
        return
      }
      this.loading = true
      try {
        const res = await getCartItems()
        this.items = res.data || []
      } catch {
        /* 401 由拦截器清 token；其余已 ElMessage，徽标保留旧值不闪烁 */
      } finally {
        this.loading = false
      }
    },
    clearLocal() {
      this.items = []
    }
  }
})