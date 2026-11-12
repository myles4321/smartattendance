import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    allowedHosts: ['unmeritedly-chiliadal-andres.ngrok-free.dev'],
    // Proxy API calls to the Spring Boot backend during development.
    // This means frontend code calls /api/... (no host), and Vite forwards it.
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
})
