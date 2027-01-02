import { expect, test } from '@playwright/test'
import { api, looksRight, signIn } from './support'

test('an item is added, put in stock and issued, and the ledger has both', async ({ page }, info) => {
  const code = `UI-${info.project.name}`
  const { projectId, send } = await api(page)
  await signIn(page)
  await page.goto(`projects/${projectId}/inventory`)
  const table = page.getByRole('table', { name: '품목 목록' })
  await page.getByLabel('코드 *').fill(code)
  await page.getByLabel('이름 *').fill('원두')
  await page.getByLabel('단위 *').selectOption('unit_kg')
  await page.getByRole('button', { name: '추가', exact: true }).click()
  await expect(table.getByText(code)).toBeVisible()
  const item = (await send('GET', `/items?projectId=${projectId}`) as { itemId: string; itemCode: string }[]).find((one) => one.itemCode === code)!

  await page.getByRole('tab', { name: '재고', exact: true }).click()
  const form = page.locator('form').filter({ has: page.getByLabel('현재고 *') })
  await form.getByLabel('품목 *').selectOption(item.itemId)
  await form.getByLabel('현재고 *').fill('10')
  await form.getByLabel('위치').fill('A-1')
  await form.getByRole('button', { name: '추가', exact: true }).click()
  await expect.poll(async () => (await send('GET', `/inventories?projectId=${projectId}&itemId=${item.itemId}`)).length).toBe(1)
  const [stock] = await send('GET', `/inventories?projectId=${projectId}&itemId=${item.itemId}`)
  await send('POST', '/inventory-transactions', { inventoryId: stock.inventoryId, transactionType: 'issue', quantity: 4, requestId: crypto.randomUUID() })

  await page.getByRole('tab', { name: '입출고' }).click()
  await expect(page.getByRole('cell', { name: new RegExp(code) }).first()).toBeVisible()
  const ledger = await send('GET', `/inventory-transactions?projectId=${projectId}`) as { inventoryId: string; quantityDelta: number }[]
  expect(ledger.filter((one) => one.inventoryId === stock.inventoryId).map((one) => one.quantityDelta).sort()).toEqual([-4, 10])

  for (const tab of [/^품목/, '단위', '재고', 'LOT', '입출고', '위치', '분석']) {
    await page.getByRole('tab', typeof tab === 'string' ? { name: tab, exact: true } : { name: tab }).click()
    await page.waitForLoadState('networkidle')
    await looksRight(page, String(tab))
    if (tab === '재고') await page.screenshot({ path: `test-results/stock-${info.project.name}.png`, fullPage: true })
  }
  await page.goto(`projects/${projectId}/inventory?tab=purchasing`)
  await expect(page.getByRole('heading', { name: '이 화면은 여기에 없습니다' })).toBeVisible()
})

test('a viewer reads the stock, and the server refuses what they write', async ({ page }) => {
  const { projectId, send } = await api(page)
  await signIn(page, 'park')
  await page.goto(`projects/${projectId}/inventory`)
  const before = (await send('GET', `/items?projectId=${projectId}`)).length
  await page.getByLabel('코드 *').fill('NO')
  await page.getByLabel('이름 *').fill('안 됨')
  await page.getByLabel('단위 *').selectOption('unit_ea')
  await page.getByRole('button', { name: '추가', exact: true }).click()
  await expect(page.getByText('프로젝트 쓰기 권한이 필요합니다')).toBeVisible()
  expect((await send('GET', `/items?projectId=${projectId}`)).length).toBe(before)
})
