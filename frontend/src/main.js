// 应用入口：安装 pinia / router；O-01 方案 A 后 Element Plus 按需引入（unplugin 自动注册组件/指令/样式）
import { createApp } from 'vue'
import { createPinia } from 'pinia'
// API 式组件（ElMessage/ElMessageBox）与 v-loading 在代码中显式 import/模板指令使用，
// unplugin 只给「自动导入」的用法附带样式，故此处手动补齐这三类样式（含 base 变量样式）
import 'element-plus/es/components/message/style/css'
import 'element-plus/es/components/message-box/style/css'
import 'element-plus/es/components/loading/style/css'
// 设计令牌覆盖（:root:root 提升优先级，按需分包下 CSS 加载顺序无关，见 tokens.css 注释）
import './assets/tokens.css'
import App from './App.vue'
import router from './router'
import { useUserStore } from './stores/user'
import { getMe } from './api/auth'

const app = createApp(App)
const pinia = createPinia()
app.use(pinia) // pinia 先于 router：路由守卫内要用 user store
app.use(router)
// 中文 locale 改由 App.vue 的 el-config-provider 提供（按需引入无 app.use(ElementPlus)）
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