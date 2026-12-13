// Vite 配置：dev 端口 5173，/api 代理到后端 8080（架构设计 §2/§5）
// O-01 方案 A（lead 已批）：unplugin 自动按需引入 Element Plus（组件/指令/样式免手工注册）
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import AutoImport from 'unplugin-auto-import/vite'
import Components from 'unplugin-vue-components/vite'
import { ElementPlusResolver } from 'unplugin-vue-components/resolvers'
import { fileURLToPath, URL } from 'node:url'

export default defineConfig({
  plugins: [
    vue(),
    // API 式组件（ElMessage 等）自动导入；代码中显式 import 的保持原样，样式在 main.js 手动补
    AutoImport({ resolvers: [ElementPlusResolver()], dts: false }),
    // 模板 el-* 组件与 v-loading 等指令自动按需（含各自样式）
    Components({ resolvers: [ElementPlusResolver()], dts: false })
  ],
  resolve: {
    alias: {
      // @ 指向 src，路由懒加载路径统一用 @/views/...
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  build: {
    rollupOptions: {
      output: {
        // 拆 vendor（O-01 按需后改函数式：EP 入口+es/components 全部归一个 vendor 块）
        manualChunks(id) {
          if (id.includes('node_modules/element-plus') || id.includes('node_modules/@element-plus')) {
            return 'element-plus'
          }
          if (
            id.includes('node_modules/vue/') ||
            id.includes('node_modules/@vue/') ||
            id.includes('node_modules/vue-router') ||
            id.includes('node_modules/pinia') ||
            id.includes('node_modules/vue-demi')
          ) {
            return 'vue-vendor'
          }
        }
      }
    }
  },
  server: {
    port: 5173,
    proxy: {
      // 开发期跨域代理：前端 /api/** → Spring Boot 127.0.0.1:8080
      '/api': {
        target: 'http://127.0.0.1:8080',
        changeOrigin: true
      }
    }
  }
})