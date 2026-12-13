// Vite 配置：dev 端口 5173，/api 代理到后端 8080（架构设计 §2/§5）
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      // @ 指向 src，路由懒加载路径统一用 @/views/...
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  build: {
    rollupOptions: {
      output: {
        // 拆 vendor：element-plus 全量引入较大，单独成块避免主包超 500kB 警告
        manualChunks: {
          'element-plus': ['element-plus'],
          'vue-vendor': ['vue', 'vue-router', 'pinia']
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