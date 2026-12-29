import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  server: {
    host: '127.0.0.1',
    port: 5173,
    strictPort: true,
    // Send data requests to the Spring Boot backend
    proxy: { '/api': 'http://127.0.0.1:8080' },
  },
})
