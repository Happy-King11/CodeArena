import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'
import tailwind from '@tailwindcss/vite'
import { fileURLToPath } from 'node:url'
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), 'CODEARENA_')
  const proxy = {
    '/api': { target: env.CODEARENA_PROXY || 'http://localhost:8101', changeOrigin: false, ws: true },
  }
  return {
    plugins: [vue(), tailwind()],
    resolve: { alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) } },
    server: { proxy, port: 5173 },
    preview: { proxy },
    worker: { format: 'es' },
  }
})
