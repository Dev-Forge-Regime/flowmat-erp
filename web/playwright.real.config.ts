import { defineConfig } from '@playwright/test'

// The screens beside a real FlowMat. Started by scripts/with-real-flowmat.sh only (docs/real-flowmat.md).
export default defineConfig({
  testDir: 'e2e-real',
  outputDir: 'test-results/real',
  timeout: 240_000,
  expect: { timeout: 15_000 },
  workers: 1,
  reporter: 'list',
  use: {
    baseURL: process.env.SITE,
    locale: 'ko-KR',
    timezoneId: 'Asia/Seoul',
    actionTimeout: 15_000,
    launchOptions: process.env.CHROMIUM_PATH ? { executablePath: process.env.CHROMIUM_PATH } : {},
  },
})
