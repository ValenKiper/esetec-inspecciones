/// <reference types="vitest/config" />
import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

export default defineConfig({
  plugins: [react(), tailwindcss()],
  build: {
    chunkSizeWarningLimit: 1000,
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (id.includes('exceljs')) return 'exceljs'
          if (id.includes('firebase')) return 'firebase'
        },
      },
    },
  },
  test: {
    environment: 'node',
    env: { TZ: 'America/Argentina/Buenos_Aires' },
  },
})
