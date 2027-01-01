import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  base: '/m/',
  plugins: [vue()],
  server: {
    port: 5174,
    watch: {
      ignored: ['**/.*.tmpdir/**', '**/.tmp/**']
    },
    proxy: {
      '/api': 'http://localhost:8080'
    }
  }
})
