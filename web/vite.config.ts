import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

// One origin for the page, this service and FlowMat, as a reverse proxy gives in a deployment (docs/running.md). FlowMat keeps the
// path /api because its sign-in cookie is set for /api/auth.
const proxy = {
  '/erp-api': {
    target: process.env.ERP_API_TARGET ?? 'http://127.0.0.1:8083',
    changeOrigin: true,
    rewrite: (path: string) => path.replace(/^\/erp-api/, '/api'),
  },
  '/api': { target: process.env.FLOWMAT_API_TARGET ?? 'http://127.0.0.1:8080', changeOrigin: true },
}

// The path the screens are served under, beside FlowMat's own screens at /. Fixed when they are built.
const base = process.env.ERP_WEB_BASE || '/erp/'
if (!/^\/(.+\/)?$/.test(base)) throw new Error('ERP_WEB_BASE starts and ends with a slash, such as /erp/.')

export default defineConfig({
  base,
  plugins: [react(), tailwindcss()],
  server: { port: 5175, proxy },
  preview: { port: 5175, proxy },
  test: { include: ['src/**/*.test.{ts,tsx}'] },
})
