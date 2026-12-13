// 应用入口：安装 pinia / router / element-plus，全局引入设计令牌
import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
// 顺序硬约束：先 element-plus 默认样式，后 tokens.css 覆盖（布局 §2.6）
import 'element-plus/dist/index.css'
import './assets/tokens.css'
import App from './App.vue'
import router from './router'
import { useUserStore } from './stores/user'
import { getMe } from './api/auth'

const app = createApp(App)
const pinia = createPinia()
app.use(pinia) // pinia 先于 router：路由守卫内要用 user store
app.use(router)
app.use(ElementPlus, { locale: zhCn }) // 中文界面（布局 §1.5）
app.mount('#app')

// 刷新恢复（阶段二任务单 §1.3）：本地有 token 时首次调 /api/auth/me 校验并恢复用户信息。
// 401 → http.js 拦截器自动清 token 跳 /login?redirect=；网络错误静默保留本地快照，
// 后续接口调用会再次触发错误分流，不阻塞首屏渲染。
const user = useUserStore(pinia)
if (user.token) {
  getMe()
    .then((res) => user.setUser(res.data))
    .catch(() => {})
}