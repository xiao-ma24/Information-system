import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  const campus = mode === 'campus'
  return {
    plugins: [vue()],
    base: campus ? '/m12/' : '/',
    server: {
      host: '127.0.0.1',
      proxy: { '/api': env.VITE_PROXY_TARGET || 'http://127.0.0.1:8080' },
    },
    build: { outDir: campus ? 'dist-campus' : 'dist' },
  }
})
