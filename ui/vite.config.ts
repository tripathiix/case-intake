/// <reference types="vitest/config" />
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    // The UI talks to the Spring Boot API only, through this proxy.
    proxy: { '/api': `http://localhost:${process.env.BACKEND_PORT ?? 8787}` },
  },
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/test-setup.ts'],
  },
})
