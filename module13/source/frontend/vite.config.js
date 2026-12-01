import { defineConfig } from "vite";
import vue from "@vitejs/plugin-vue";

export default defineConfig(({ mode }) => ({
  base: mode === 'campus' ? '/m13/' : '/',
  plugins: [vue()],
  build: {
    outDir: mode === 'campus' ? 'dist/campus' : 'dist/standalone',
  },
  server: {
    port: 5173,
    strictPort: true,
    proxy: {
      "/api": { target: "http://127.0.0.1:18080", changeOrigin: true },
    },
  },
  preview: {
    port: 4173,
    strictPort: true,
    proxy: {
      "/api": { target: "http://127.0.0.1:18080", changeOrigin: true },
    },
  },
}));
