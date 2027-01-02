import { expect, test } from '@playwright/test'
import { api, looksRight, signIn } from './support'

const today = new Date(Date.now() + 9 * 3600_000).toISOString().slice(0, 10)
const FAKE = 'http://127.0.0.1:8190'

test.afterEach(async ({ request }) => { await request.get(`${FAKE}/control?down=0`) })

test('signing in, choosing a project, the overview with its figures, a reload and signing out', async ({ page }, info) => {
  const { projectId, send } = await api(page)
  const partnerId = (await send('POST', '/partners', { projectId, partnerName: `가나상회 ${info.project.name}`, customer: true })).partnerId
  const itemId = (await send('POST', '/items', { projectId, itemCode: `A-${info.project.name}`, itemName: '커피', itemType: 'finished_good', unitId: 'unit_ea' })).itemId
  const order = await send('POST', '/sales-orders', { projectId, partnerId, orderDate: today, dueDate: today, lines: [{ itemId, quantity: 3, unitPrice: 5000 }] })
  await send('POST', `/sales-orders/${order.salesOrderId}/confirm`, { expectedVersion: 0 })
  await page.context().clearCookies()

  await page.goto('./')
  await looksRight(page)
  await page.getByLabel('아이디 또는 이메일').fill('nobody')
  await page.getByLabel('비밀번호').fill('any')
  await page.getByRole('button', { name: '로그인', exact: true }).click()
  await expect(page.getByRole('alert')).toBeVisible()
  await signIn(page)
  await looksRight(page)
  await page.getByRole('link', { name: '한빛 상사' }).click()

  // Said once, in the shell.
  await expect(page.getByRole('note')).toHaveText(/FlowMat의 ERP와 따로 있는 ERP/)
  const work = page.getByRole('region', { name: '오늘 할 일' })
  await expect(work.getByText('오늘까지 보낼 수주')).toBeVisible()
  await work.getByText('오늘까지 보낼 수주').click()
  await expect(work.getByRole('link', { name: order.orderNumber })).toBeVisible()
  await expect(page.getByRole('region', { name: '수주별 이익' }).getByText(`가나상회 ${info.project.name}`)).toBeVisible()
  await looksRight(page)
  await page.screenshot({ path: `test-results/overview-${info.project.name}.png`, fullPage: true })

  await page.reload()
  await expect(page.getByRole('heading', { level: 1, name: '한눈에 보기' })).toBeVisible()
  await work.getByText('오늘까지 보낼 수주').click()
  await work.getByRole('link', { name: order.orderNumber }).click()
  await expect(page.getByRole('table', { name: '견적·수주' }).getByText(order.orderNumber)).toBeVisible()
  // A screen that has not been brought over says so, in the shell.
  await page.goto(`projects/${projectId}/billing`)
  await expect(page.getByRole('heading', { name: '이 화면은 여기에 없습니다' })).toBeVisible()

  if (info.project.name === 'phone') await page.getByRole('button', { name: '메뉴 열기' }).click()
  await expect(page.getByRole('link', { name: '설정 (FlowMat에서)' })).toHaveAttribute('href', `/projects/${projectId}/settings`)
  await page.getByRole('button', { name: '김사장' }).click()
  await page.getByRole('button', { name: '로그아웃' }).click()
  await expect(page.getByLabel('비밀번호')).toBeVisible()
  await page.goto(`projects/${projectId}/overview`)
  await expect(page.getByLabel('비밀번호')).toBeVisible()
})

test('while FlowMat does not answer, the overview shows no figure rather than 0', async ({ page, request }) => {
  await signIn(page)
  await request.get(`${FAKE}/control?down=1`)
  await page.getByRole('link', { name: '한빛 상사' }).click()
  const owed = page.getByRole('term').filter({ hasText: '받을 돈' })
  await expect(owed).toBeVisible({ timeout: 30_000 })
  await expect(owed.locator('xpath=following-sibling::dd').first()).toHaveText('—', { timeout: 30_000 })
  await expect(page.getByText('오늘 할 일을 불러오지 못했습니다')).toBeVisible()
})
