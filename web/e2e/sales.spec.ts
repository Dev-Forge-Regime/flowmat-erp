import { expect, test } from '@playwright/test'
import { api, looksRight, signIn } from './support'

test('a quote becomes an order, is shipped and partly comes back, and the ledger agrees', async ({ page }, info) => {
  const tag = info.project.name
  const { projectId, send } = await api(page)
  const item = await send('POST', '/items', { projectId, itemCode: `SELL-${tag}`, itemName: '커피', unitId: 'unit_kg', resourceCategory: 'product' })
  await send('POST', '/inventories', { projectId, itemId: item.itemId, quantity: 10, location: 'A-1' })
  const { partnerId } = await send('POST', '/partners', { projectId, partnerName: `서울상점 ${tag}`, customer: true, supplier: false })
  await send('POST', '/sales-prices', { projectId, partnerId, itemId: item.itemId, unitPrice: 5000 })
  await signIn(page)
  await page.goto(`projects/${projectId}/sales`)
  const quote = page.getByRole('form', { name: '새 견적' })
  await quote.getByRole('combobox', { name: '고객', exact: true }).selectOption(partnerId)
  await quote.getByLabel('1번 줄 품목').selectOption(item.itemId)
  // The customer's own price is filled in.
  await expect(quote.getByLabel('1번 줄 단가')).toHaveValue('5000')
  await quote.getByLabel('1번 줄 수량').fill('4')
  await looksRight(page, 'new quote')
  await quote.getByRole('button', { name: '견적 넣기' }).click()

  const mine = async () => (await send('GET', `/sales-orders?projectId=${projectId}`) as { salesOrderId: string; orderNumber: string; partnerId: string }[])
    .filter((one) => one.partnerId === partnerId)
  await expect.poll(async () => (await mine()).length).toBe(1)
  const [{ salesOrderId, orderNumber }] = await mine()
  await page.getByRole('button', { name: '수주 확정' }).click()
  const shipping = page.getByRole('region', { name: '출하', exact: true })
  await shipping.getByRole('button', { name: '출하하기' }).click()
  await expect(shipping.getByRole('table', { name: '출하 내역' }).getByText('20,000')).toBeVisible()

  // Nothing is left to ship, so nothing is left to hold.
  await expect(page.getByRole('button', { name: '재고 잡아 두기' })).toHaveCount(0)

  const back = page.getByRole('region', { name: '반품', exact: true })
  await back.getByRole('combobox', { name: '출하한 줄' }).selectOption({ index: 1 })
  await back.getByLabel('수량', { exact: true }).fill('1')
  await back.getByLabel('이유', { exact: true }).fill('주문 착오')
  await looksRight(page, 'shipped order')
  await page.screenshot({ path: `test-results/sales-${tag}.png`, fullPage: true })
  await back.getByRole('button', { name: '반품 기록' }).click()
  await expect(back.getByRole('table', { name: `${orderNumber}의 반품` })).toBeVisible()

  const stock = await send('GET', `/inventories?projectId=${projectId}&itemId=${item.itemId}`) as { inventoryId: string; quantity: number }[]
  expect(stock.reduce((sum, one) => sum + one.quantity, 0)).toBe(7)
  const ids = new Set(stock.map((one) => one.inventoryId))
  const ledger = await send('GET', `/inventory-transactions?projectId=${projectId}`) as { inventoryId: string; quantityDelta: number }[]
  expect(ledger.filter((one) => ids.has(one.inventoryId)).map((one) => one.quantityDelta).sort((a, b) => a - b)).toEqual([-4, 1, 10])

  await shipping.getByRole('link', { name: '출하 명세서' }).click()
  await expect(page.getByText(`서울상점 ${tag}`).first()).toBeVisible()
  await looksRight(page, 'delivery note')
  await page.goto(`projects/${projectId}/sales/orders/${salesOrderId}/quote`)
  await expect(page.getByText('20,000').first()).toBeVisible()
  await looksRight(page, 'quote print')
})

test('a viewer cannot write a quote', async ({ page }, info) => {
  const { projectId, send } = await api(page)
  const item = await send('POST', '/items', { projectId, itemCode: `SEEN-${info.project.name}`, itemName: '차', unitId: 'unit_kg', resourceCategory: 'product' })
  const { partnerId } = await send('POST', '/partners', { projectId, partnerName: `보는 곳 ${info.project.name}`, customer: true, supplier: false })
  const before = (await send('GET', `/sales-orders?projectId=${projectId}`)).length
  await signIn(page, 'park')
  await page.goto(`projects/${projectId}/sales`)
  const quote = page.getByRole('form', { name: '새 견적' })
  await quote.getByRole('combobox', { name: '고객', exact: true }).selectOption(partnerId)
  await quote.getByLabel('1번 줄 품목').selectOption(item.itemId)
  await quote.getByLabel('1번 줄 수량').fill('1')
  await quote.getByLabel('1번 줄 단가').fill('100')
  await quote.getByRole('button', { name: '견적 넣기' }).click()
  await expect(page.getByText('프로젝트 쓰기 권한이 필요합니다')).toBeVisible()
  expect((await send('GET', `/sales-orders?projectId=${projectId}`)).length).toBe(before)
})
