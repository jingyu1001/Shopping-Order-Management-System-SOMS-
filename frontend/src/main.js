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

const app = createApp(App)
app.use(createPinia()) // pinia 先于 router：路由守卫内要用 user store
app.use(router)
app.use(ElementPlus, { locale: zhCn }) // 中文界面（布局 §1.5）
app.mount('#app')