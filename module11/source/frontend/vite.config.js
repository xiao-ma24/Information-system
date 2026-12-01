import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

const target = process.env.API_TARGET || 'http://localhost:8080'

export default defineConfig({
  base: '/m11/',
  plugins: [vue()],
  server: {
    proxy: {
      '/api': target
    }
  }
})
