import { expect, test } from '@playwright/test'
import { api, looksRight, signIn } from './support'

test('goods are ordered from a partner, received in parts and sent back, and the ledger agrees', async ({ page }, info) => {
  const tag = info.project.name
  const { projectId, send } = await api(page)
  const item = await send('POST', '/items', { projectId, itemCode: `BUY-${tag}`, itemName: '설탕', unitId: 'unit_kg', resourceCategory: 'material' })
  await signIn(page)
  await page.goto(`projects/${projectId}/partners`)
  const partner = page.getByRole('form', { name: '새 거래처' })
  await partner.getByLabel('이름', { exact: true }).fill(`대한제당 ${tag}`)
  if (await partner.getByLabel('고객', { exact: true }).isChecked()) await partner.getByLabel('고객', { exact: true }).uncheck()
  await partner.getByLabel('공급처', { exact: true }).check()
  await partner.getByRole('button', { name: '거래처 넣기' }).click()
  await expect(page.getByRole('table', { name: '거래처' }).getByText(`대한제당 ${tag}`)).toBeVisible()
  await looksRight(page, 'partners')

  await page.goto(`projects/${projectId}/inventory?tab=purchasing`)
  const draft = page.getByRole('form', { name: '새 발주' })
  await draft.getByLabel('공급처', { exact: true }).fill(`대한제당 ${tag}`)
  await draft.getByLabel('1번째 줄 품목').selectOption(item.itemId)
  await draft.getByLabel('1번째 줄 수량').fill('10')
  await draft.getByLabel('1번째 줄 단가').fill('1200')
  await draft.getByRole('button', { name: '초안으로 저장' }).click()
  const orders = async () => ((await send('GET', `/purchase-orders?projectId=${projectId}`)) as
    { purchaseOrderId: string; orderNumber: string; supplierName: string; status: string }[]).filter((one) => one.supplierName === `대한제당 ${tag}`)
  await expect.poll(async () => (await orders()).map((one) => one.status)).toEqual(['draft'])
  const [{ purchaseOrderId, orderNumber }] = await orders()
  const detail = page.getByRole('region', { name: `발주 ${orderNumber}` })
  if (!await detail.isVisible()) await page.getByRole('button', { name: orderNumber, exact: true }).click()
  await detail.getByRole('button', { name: '발주', exact: true }).click()

  for (const quantity of ['6', '4']) {
    await detail.getByRole('button', { name: '입고', exact: true }).click()
    const receipt = detail.getByRole('form', { name: '입고' })
    await receipt.getByLabel(`BUY-${tag} 입고`).fill(quantity)
    await receipt.getByLabel(`BUY-${tag}의 위치`).fill('B-1')
    await receipt.getByRole('button', { name: '입고 저장' }).click()
    await expect(receipt).toBeHidden()
  }
  await expect(detail.getByRole('list', { name: '입고 내역' }).getByRole('listitem')).toHaveCount(2)
  expect((await orders())[0].status).toBe('received')

  await detail.getByRole('button', { name: '공급처 반품' }).click()
  const back = detail.getByRole('form', { name: '공급처 반품' })
  await back.getByLabel('반품 수량').fill('1')
  await back.getByLabel('반품 사유').fill('포장 파손')
  await looksRight(page, 'purchasing')
  await page.screenshot({ path: `test-results/buying-${tag}.png`, fullPage: true })
  await back.getByRole('button', { name: '반품 저장' }).click()
  await expect(detail.getByRole('list', { name: '반품', exact: true }).getByRole('listitem')).toHaveCount(1)

  const stock = await send('GET', `/inventories?projectId=${projectId}&itemId=${item.itemId}`) as { inventoryId: string; quantity: number }[]
  expect(stock.reduce((sum, one) => sum + one.quantity, 0)).toBe(9)
  const ids = new Set(stock.map((one) => one.inventoryId))
  const ledger = await send('GET', `/inventory-transactions?projectId=${projectId}`) as { inventoryId: string; quantityDelta: number }[]
  // The 0 is the row every new stock record starts with.
  expect(ledger.filter((one) => ids.has(one.inventoryId)).map((one) => one.quantityDelta).sort((a, b) => a - b)).toEqual([-1, 0, 4, 6])

  await detail.getByRole('link', { name: '인쇄' }).click()
  await expect(page).toHaveURL(new RegExp(`/purchase-orders/${purchaseOrderId}/print$`))
  await expect(page.getByRole('heading', { name: new RegExp(orderNumber) })).toBeVisible()
  await expect(page.getByText('12,000').first()).toBeVisible()
  await looksRight(page, 'print')
  await page.getByRole('link', { name: /돌아가기|발주로/ }).click()
  await expect(detail).toBeVisible()
})

test('a viewer cannot add a partner or order goods', async ({ page }) => {
  const { projectId, send } = await api(page)
  await signIn(page, 'park')
  const count = async (path: string) => (await send('GET', `${path}?projectId=${projectId}`)).length
  const before = [await count('/partners'), await count('/purchase-orders')]
  await page.goto(`projects/${projectId}/partners`)
  await page.getByRole('form', { name: '새 거래처' }).getByLabel('이름', { exact: true }).fill('안 됨')
  await page.getByRole('button', { name: '거래처 넣기' }).click()
  await expect(page.getByText('프로젝트 쓰기 권한이 필요합니다')).toBeVisible()
  await page.goto(`projects/${projectId}/inventory?tab=purchasing`)
  const draft = page.getByRole('form', { name: '새 발주' })
  await draft.getByLabel('공급처', { exact: true }).fill('안 됨')
  await draft.getByLabel('1번째 줄 품목').selectOption({ index: 1 })
  await draft.getByLabel('1번째 줄 수량').fill('1')
  await draft.getByRole('button', { name: '초안으로 저장' }).click()
  await expect(page.getByText('프로젝트 쓰기 권한이 필요합니다')).toBeVisible()
  expect([await count('/partners'), await count('/purchase-orders')]).toEqual(before)
})
