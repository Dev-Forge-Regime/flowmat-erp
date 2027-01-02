import { defineConfig } from '@playwright/test'

// The built screens and the real service on a throwaway database given by E2E_DB_URL, never a shared one, with a small stand-in for
// FlowMat (docs/running.md).
const database = process.env.E2E_DB_URL
if (!database) throw new Error('Set E2E_DB_URL to a throwaway PostgreSQL database (docs/running.md).')

export default defineConfig({
  testDir: 'e2e',
  timeout: 45_000,
  workers: 1,
  use: {
    baseURL: 'http://127.0.0.1:5175/erp/',
    actionTimeout: 10_000,
    locale: 'ko-KR',
    timezoneId: 'Asia/Seoul',
    trace: 'retain-on-failure',
    launchOptions: process.env.CHROMIUM_PATH ? { executablePath: process.env.CHROMIUM_PATH } : {},
  },
  projects: [
    { name: 'desktop', use: { viewport: { width: 1280, height: 800 } } },
    { name: 'phone', use: { viewport: { width: 390, height: 844 }, hasTouch: true } },
  ],
  webServer: [
    { command: 'node e2e/fake-flowmat.mjs', port: 8190, env: { PORT: '8190', PROJECT: `p${Date.now()}` } },
    {
      command: 'java -jar ../build/libs/flowmat-erp-0.0.1-SNAPSHOT.jar',
      url: 'http://127.0.0.1:8193/api/actuator/health',
      timeout: 90_000,
      env: {
        ERP_DB_URL: database,
        ERP_DB_USERNAME: process.env.E2E_DB_USERNAME ?? 'postgres',
        ERP_DB_PASSWORD: process.env.E2E_DB_PASSWORD ?? 'postgres',
        ERP_PORT: '8193',
        FLOWMAT_API_BASE_URL: 'http://127.0.0.1:8190/api',
      },
    },
    {
      command: 'npx vite preview --host 127.0.0.1 --strictPort',
      port: 5175,
      env: { ERP_API_TARGET: 'http://127.0.0.1:8193', FLOWMAT_API_TARGET: 'http://127.0.0.1:8190' },
    },
  ],
})
