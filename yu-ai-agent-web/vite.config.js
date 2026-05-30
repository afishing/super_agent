import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: {
      '/api/chat': {
        target: 'http://localhost:8123',
        changeOrigin: true
      },
      '/api/rag': {
        target: 'http://localhost:8123',
        changeOrigin: true
      },
      '/api/agent': {
        target: 'http://localhost:8125',
        changeOrigin: true
      },
      '/api/vision': {
        target: 'http://localhost:8125',
        changeOrigin: true
      }
    }
  }
})
