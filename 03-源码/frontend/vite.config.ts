import { fileURLToPath, URL } from 'node:url'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

/**
 * 开发期通过代理访问后端，避免跨域配置；
 * 生产构建时用 VITE_API_BASE 指向真实网关地址（见 .env.production）。
 */
export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://127.0.0.1:8080',
        changeOrigin: true,
      },
    },
  },
  build: {
    outDir: 'dist',
    // 前端产物只上传 dist/，不在服务器上装 Node（架构文档 §6.6 资源规划）
    sourcemap: false,
  },
})