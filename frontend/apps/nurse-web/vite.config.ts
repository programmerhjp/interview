import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  base: '/',
  plugins: [vue()],
  server: {
    port: 5173,
    watch: {
      ignored: ['**/.*.tmpdir/**', '**/.tmp/**']
    },
    proxy: {
      '/api': 'http://localhost:8080'
    }
  }
})
