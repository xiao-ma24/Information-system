import vue from '@vitejs/plugin-vue'
import { defineConfig, loadEnv } from 'vite'

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  const campus = mode === 'campus'
  return {
    base: campus ? '/m06/' : '/',
    plugins: [vue()],
    build: {
      outDir: campus ? 'dist/campus' : 'dist/standalone',
    },
    server: {
      proxy: {
        '/api': {
          target: env.VITE_BACKEND_URL || 'http://127.0.0.1:8080',
          changeOrigin: true,
        },
      },
    },
  }
})
