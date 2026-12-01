import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

export default defineConfig({
  base: '/m07/',
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  server: {
    port: 5173,
    // 代理：前端 /api 开头的请求转发到后端 8080，避免跨域问题
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true
      }
    },
    watch: {
      // 忽略编辑器产生的临时目录和临时文件。
      // 某些编辑器写文件时会先建一个 .xxx.tmpdir 目录，
      // Vite 的文件监听器去 watch 它会因文件被占用报 EBUSY 直接崩溃。
      ignored: [
        '**/.*.tmpdir/**',
        '**/.~*',
        '**/*.tmp',
        '**/node_modules/**',
        '**/dist/**'
      ]
    }
  }
})
