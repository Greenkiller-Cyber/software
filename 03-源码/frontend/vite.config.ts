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
        // 默认 8080。若本机 8080 落在 Windows 保留端口段（Hyper-V/WSL 动态保留，
        // 现象是后端报 "Port 8080 was already in use" 但 netstat 查不到占用），
        // 用 VITE_PROXY_TARGET=http://127.0.0.1:9080 覆盖，后端同时设 SERVER_PORT=9080。
        target: process.env.VITE_PROXY_TARGET ?? 'http://127.0.0.1:8080',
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