import { expect, test, type Locator, type Page } from '@playwright/test'
import { api, looksRight, signIn } from './support'

const today = new Date().toLocaleDateString('sv')

/** On a narrow window the entry form is closed until its button opens it. */
async function openForm(page: Page, form: Locator) {
  if (!await form.isVisible()) await page.locator('.billing-open').first().click()
  await expect(form).toBeVisible()
}

test('what was shipped is invoiced and paid, what was bought is owed and paid, and the cash book has both', async ({ page }, info) => {
  const tag = info.project.name
  const { projectId, send } = await api(page)
  const { itemId } = await send('POST', '/items', { projectId, itemCode: `BILL-${tag}`, itemName: '커피', unitId: 'unit_kg', resourceCategory: 'product' })
  const supplier = `청구제당 ${tag}`
  const { partnerId: supplierId } = await send('POST', '/partners', { projectId, partnerName: supplier, customer: false, supplier: true })
  const { partnerId } = await send('POST', '/partners', { projectId, partnerName: `청구상점 ${tag}`, customer: true, supplier: false })
  const bought = await send('POST', '/purchase-orders', { projectId, supplierName: supplier, supplierId, lines: [{ itemId, quantity: 10, unitPrice: 1000 }] })
  const ordered = await send('POST', `/purchase-orders/${bought.purchaseOrderId}/order`)
  await send('POST', `/purchase-orders/${bought.purchaseOrderId}/receipts`, { requestId: crypto.randomUUID(), lines: [{ lineId: ordered.lines[0].lineId, quantity: 10 }] })
  const sold = await send('POST', '/sales-orders', { projectId, partnerId, orderDate: today, dueDate: today, lines: [{ itemId, quantity: 4, unitPrice: 5000 }] })
  await send('POST', `/sales-orders/${sold.salesOrderId}/confirm`, { expectedVersion: sold.version })
  const [{ inventoryId }] = await send('GET', `/inventories?projectId=${projectId}&itemId=${itemId}`)
  await send('POST', '/sales-shipments', { salesOrderId: sold.salesOrderId, shippedOn: today, requestId: crypto.randomUUID(),
    lines: [{ orderLineId: sold.lines[0].lineId, inventoryId, quantity: 4 }] })

  await signIn(page)
  // On a slow answer, what was typed before it must not be lost.
  await page.route('**/billing-profiles/*', async (route) => {
    await new Promise((done) => { setTimeout(done, 1500) })
    await route.continue()
  }, { times: 1 })
  await page.goto(`projects/${projectId}/billing`)
  const company = page.getByRole('form', { name: '회사 정보' })
  await company.getByLabel('상호').fill('한빛 상사')
  await company.getByLabel('사업자등록번호').fill('123-45-67891')
  await company.getByRole('button', { name: '회사 정보 저장' }).click()
  await expect(company.getByRole('status')).toBeVisible()
  const invoice = page.getByRole('region', { name: '새 매출 전표' })
  await openForm(page, invoice)
  await invoice.getByRole('combobox', { name: '고객' }).selectOption(partnerId)
  await invoice.getByRole('checkbox').first().check()
  await expect(invoice.getByText('22,000')).toBeVisible()
  await looksRight(page, 'invoices')
  await invoice.getByRole('button', { name: '전표 발행' }).click()
  const issued = page.getByRole('table', { name: '매출 전표', exact: true }).getByRole('row').filter({ hasText: `청구상점 ${tag}` })
  await expect(issued).toBeVisible()
  const invoicePage = await issued.getByRole('link').first().getAttribute('href')

  await page.goto(`projects/${projectId}/billing/receivables`)
  const received = page.getByRole('form', { name: '입금 기록' })
  await openForm(page, received)
  await received.getByRole('combobox', { name: '고객' }).selectOption(partnerId)
  await received.getByLabel('금액(원)').fill('12000')
  await received.getByRole('button', { name: '입금 기록' }).click()
  const owing = page.getByRole('table', { name: '미수금', exact: true }).getByRole('row').filter({ hasText: `청구상점 ${tag}` })
  await expect(owing.getByText('10,000').first()).toBeVisible()
  await looksRight(page, 'receivables')
  await page.screenshot({ path: `test-results/billing-${tag}.png`, fullPage: true })

  await page.goto(`projects/${projectId}/billing/payables`)
  const purchase = page.getByRole('form', { name: '매입 전표 기록' })
  await openForm(page, purchase)
  await purchase.getByRole('combobox', { name: '공급처' }).selectOption(supplierId)
  await purchase.getByRole('group', { name: '전표에 넣을 입고' }).getByRole('checkbox').first().check()
  await purchase.getByRole('button', { name: '매입 전표 기록' }).click()
  await expect(page.getByRole('table', { name: '매입 전표 목록' }).getByText(supplier)).toBeVisible()
  const paid = page.getByRole('form', { name: '지급 기록' })
  await paid.getByRole('combobox', { name: '공급처' }).selectOption(supplierId)
  await paid.getByLabel('금액(원)').fill('11000')
  await paid.getByRole('button', { name: '지급 기록' }).click()
  await expect(page.getByRole('table', { name: '미지급금', exact: true }).getByText(supplier)).toHaveCount(0)
  await looksRight(page, 'payables')

  await page.goto(`projects/${projectId}/billing/expenses`)
  const expense = page.getByRole('form', { name: '새 경비' })
  await expense.getByLabel('금액').fill('3000')
  await expense.getByLabel('받는 분').fill(`택배 ${tag}`)
  await expense.getByRole('button', { name: '경비 적기' }).click()
  await expect(page.getByRole('table', { name: '경비', exact: true }).getByText(`택배 ${tag}`)).toBeVisible()
  const book = page.getByRole('table', { name: '입출금장', exact: true })
  for (const text of [`청구상점 ${tag}`, supplier, `택배 ${tag}`]) await expect(book.getByText(text).first()).toBeVisible()
  await looksRight(page, 'expenses')

  const owed = await send('GET', `/receivables?projectId=${projectId}`) as { partnerId: string }[]
  expect(owed.find((one) => one.partnerId === partnerId)).toMatchObject({ invoiced: 22000, received: 12000, balance: 10000 })

  for (const path of ['billing/status', 'billing/cash', 'billing/collections', `billing/ledger?partner=${partnerId}`]) {
    await page.goto(`projects/${projectId}/${path}`)
    await page.waitForLoadState('networkidle')
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
    await expect(page.getByRole('alert')).toHaveCount(0)
    await looksRight(page, path)
  }
  await page.goto(invoicePage!)
  await expect(page.getByText('22,000').first()).toBeVisible()
  await looksRight(page, 'invoice print')
})

test('a viewer cannot write an expense', async ({ page }) => {
  const { projectId, send } = await api(page)
  const book = async () => (await send('GET', `/company-expenses?projectId=${projectId}&from=${today}&to=${today}`)).length
  const before = await book()
  await signIn(page, 'park')
  await page.goto(`projects/${projectId}/billing/expenses`)
  const expense = page.getByRole('form', { name: '새 경비' })
  await expense.getByLabel('금액').fill('1')
  await expense.getByLabel('받는 분').fill('안 됨')
  await expense.getByRole('button', { name: '경비 적기' }).click()
  await expect(page.getByText('프로젝트 쓰기 권한이 필요합니다')).toBeVisible()
  expect(await book()).toBe(before)
})
