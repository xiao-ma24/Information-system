import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  const target = env.VITE_PROXY_TARGET || 'http://127.0.0.1:8080'
  return {
    plugins: [vue()],
    base: mode === 'campus' ? '/m05/' : './',
    server: {
      port: 5173,
      strictPort: true,
      host: '127.0.0.1',
      // 接后端时用 VITE_PROXY_TARGET 指定服务地址；前端只认 /api 前缀
      proxy: {
        '/api': {
          target,
          changeOrigin: true
        }
      }
    },
    build: {
      outDir: mode === 'campus' ? 'dist-campus' : 'dist',
      chunkSizeWarningLimit: 1200
    }
  }
})
