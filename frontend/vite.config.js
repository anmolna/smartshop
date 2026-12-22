import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

const backend = 'http://localhost:8081'

export default defineConfig({
  plugins: [react()],
  server: {
    // Same origin in development, so cookies and Google redirects behave as in production.
    proxy: {
      '/api': { target: backend, xfwd: true },
      '/oauth2': { target: backend, xfwd: true },
      '/login/oauth2': { target: backend, xfwd: true },
    },
  },
})
