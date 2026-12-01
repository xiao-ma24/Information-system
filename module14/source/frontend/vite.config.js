import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

const backend = { target: 'http://127.0.0.1:8081', changeOrigin: true }

export default defineConfig(({ mode }) => ({
  base: mode === 'campus' ? '/m14/' : '/',
  plugins: [vue()],
  server: {
    host: true,
    port: 5173,
    proxy: {
      '/api': backend,
      '/uploads': backend,
      '/files': backend
    }
  },
  build: {
    outDir: mode === 'campus' ? 'dist/campus' : 'dist/standalone',
    chunkSizeWarningLimit: 1500
  }
}))
