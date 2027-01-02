import { expect, test, type Page } from '@playwright/test'
import { api, invoiced, k, looksRight, signIn, today } from './support'

/** Opens one entry of an invoice's row menu. */
async function onInvoice(page: Page, number: string, entry: string) {
  const row = page.getByRole('table', { name: k('Invoices') }).getByRole('row').filter({ hasText: number })
  await row.locator('button[aria-haspopup], button[aria-expanded]').first().click()
  await page.getByRole('menuitem', { name: entry }).or(page.getByRole('button', { name: entry })).first().click()
}

test('a month is closed, holds its documents, and is opened again with a reason', async ({ page }) => {
  const { projectId, send } = await api(page)
  await signIn(page)
  await page.goto(`projects/${projectId}/billing`)
  const close = page.getByRole('region', { name: k('Month close') })
  await close.getByRole('button', { name: k('Review before closing') }).click()
  await looksRight(page, 'closing')
  await close.getByRole('group').getByRole('button').first().click()
  const state = async () => (await send('GET', `/period-closes?projectId=${projectId}`)) as { closedThrough: string | null }
  await expect.poll(async () => (await state()).closedThrough).toBeTruthy()
  const month = (await state()).closedThrough!
  const refused = await page.request.post('/erp-api/company-expenses', { headers: { Authorization: `Bearer ${await tokenOf(page)}` },
    data: { projectId, spentOn: `${month}-15`, category: 'other', amount: 1000, method: 'cash', payee: '늦은 영수증', requestId: crypto.randomUUID() } })
  expect(refused.status()).toBeGreaterThanOrEqual(400)
  expect(refused.status()).toBeLessThan(500)

  await close.getByLabel(k('Reason to reopen')).fill('영수증 누락')
  await close.getByRole('button', { name: k('Reopen') }).click()
  await page.getByRole('dialog').or(page.getByRole('alertdialog')).getByRole('button', { name: k('Reopen') }).click()
  await expect(close.getByText(k('No month is closed.'))).toBeVisible()
  expect((await state()).closedThrough).toBeNull()
})
async function tokenOf(page: Page) {
  return (await (await page.request.post('/api/auth/login', { data: { userIdOrEmail: 'kim', password: 'any' } })).json()).data.accessToken as string
}

test('a return comes off its invoice, and what was paid over it is refunded', async ({ page }, info) => {
  const { projectId, send } = await api(page)
  const made = await invoiced(send, projectId, `CN-${info.project.name}`)
  await made.pay(22000)
  await send('POST', '/sales-returns', { shipmentLineId: made.shipment.lines[0].lineId, quantity: 1, returnedOn: today, reason: '주문 착오', requestId: crypto.randomUUID(), replace: false })
  await signIn(page)
  await page.goto(`projects/${projectId}/billing`)
  const number = made.invoice.invoiceNumber
  await onInvoice(page, number, k('Credit note on {number}', { number }))
  const panel = page.getByRole('region', { name: k('Credit notes for {number}', { number }) })
  await panel.getByRole('checkbox').first().check()
  await panel.getByLabel(k('Reason'), { exact: true }).first().fill('반품')
  await expect(panel.getByRole('group', { name: k('Payments to release') })).toBeVisible()
  await looksRight(page, 'credit note')
  await panel.getByRole('button', { name: k('Release payments and issue credit note') }).click()
  await expect(panel.getByRole('table', { name: k('Credit notes') }).getByText('5,500')).toBeVisible()
  expect(await made.now()).toMatchObject({ balance: 0, paidAmount: 16500 })
  await panel.getByRole('link', { name: /인쇄/ }).first().click()
  await expect(page.getByText('5,500').first()).toBeVisible()
  await looksRight(page, 'credit note print')

  await page.goto(`projects/${projectId}/billing/receivables`)
  const refunds = page.getByRole('region', { name: k('Refunds') })
  const payment = refunds.getByLabel(k('Payment to refund'))
  const option = payment.locator('option').filter({ hasText: `CN-${info.project.name}상점` })
  await payment.selectOption(await option.getAttribute('value') as string)
  await refunds.getByLabel(k('Reason to refund')).fill('반품 환불')
  await looksRight(page, 'refund')
  await refunds.getByRole('button', { name: k('Refund'), exact: true }).click()
  const row = refunds.getByRole('table', { name: k('Refunds') }).getByRole('row').filter({ hasText: `CN-${info.project.name}상점` })
  await expect(row.getByText('5,500')).toBeVisible()
  const owed = await send('GET', `/receivables?projectId=${projectId}`) as { partnerId: string; unapplied: number }[]
  expect(owed.find((one) => one.partnerId === made.partnerId)?.unapplied ?? 0).toBe(0)
})

test('a price reduction and a write-off settle an invoice, and the write-off can be taken back', async ({ page }, info) => {
  const { projectId, send } = await api(page)
  const made = await invoiced(send, projectId, `WO-${info.project.name}`)
  const number = made.invoice.invoiceNumber
  await signIn(page)
  await page.goto(`projects/${projectId}/billing`)
  await onInvoice(page, number, k('Credit note on {number}', { number }))
  const notes = page.getByRole('region', { name: k('Credit notes for {number}', { number }) })
  await notes.getByRole('button', { name: k('Reduce the price instead') }).click()
  await notes.getByLabel(k('Rate off the whole invoice (%)')).fill('10')
  await looksRight(page, 'price reduction')
  await notes.getByRole('group', { name: k('Price reduction') }).getByRole('button').last().click()
  await expect.poll(async () => (await made.now()).balance).toBe(19800)
  await notes.getByRole('button', { name: k('Close'), exact: true }).click()

  await onInvoice(page, number, k('Write off {number}', { number }))
  const off = page.getByRole('region', { name: k('Write-offs for {number}', { number }) })
  await off.getByLabel(k('Reason to write off')).fill('폐업')
  await off.getByRole('button', { name: k('Write off'), exact: true }).click()
  await expect.poll(async () => (await made.now()).balance).toBe(0)
  await looksRight(page, 'write-off')
  await off.locator('input[placeholder]').last().fill('다시 거래')
  await off.getByRole('button', { name: k('Cancel write-off') }).click()
  await expect.poll(async () => (await made.now()).balance).toBe(19800)
})

test('what a supplier credited for a return settles their invoice without money', async ({ page }, info) => {
  const { projectId, send } = await api(page)
  const name = `OF-${info.project.name}`
  const { itemId } = await send('POST', '/items', { projectId, itemCode: name, itemName: name, unitId: 'unit_ea' })
  const { partnerId } = await send('POST', '/partners', { projectId, partnerName: `${name}제당`, customer: false, supplier: true })
  const order = await send('POST', '/purchase-orders', { projectId, supplierName: `${name}제당`, supplierId: partnerId, lines: [{ itemId, quantity: 10, unitPrice: 1000 }] })
  await send('POST', `/purchase-orders/${order.purchaseOrderId}/order`)
  const received = await send('POST', `/purchase-orders/${order.purchaseOrderId}/receipts`, { requestId: crypto.randomUUID(), lines: [{ lineId: order.lines[0].lineId, quantity: 10 }] })
  const bill = await send('POST', '/purchase-invoices', { projectId, partnerId, receiptIds: [received.receipts[0].receiptId], issueDate: today, taxType: 'taxable', requestId: crypto.randomUUID() })
  const back = await send('POST', `/purchase-orders/${order.purchaseOrderId}/returns`, { requestId: crypto.randomUUID(), lineId: order.lines[0].lineId,
    inventoryId: received.receipts[0].inventoryId, quantity: 2, reason: '파손', replacement: false })

  await signIn(page)
  // The credit is recorded on the order, where the return is.
  await page.goto(`projects/${projectId}/inventory?tab=purchasing&order=${order.purchaseOrderId}`)
  const detail = page.getByRole('region', { name: k('Purchase order {orderNumber}', { orderNumber: back.orderNumber ?? order.orderNumber }) })
  await detail.getByRole('button', { name: k('Record credit') }).click()
  await detail.getByLabel(k('Amount credited')).fill('2200')
  await looksRight(page, 'supplier credit')
  await detail.getByRole('button', { name: k('Save credit') }).click()
  await expect(detail.getByRole('button', { name: k('Change credit') })).toBeVisible()

  await page.goto(`projects/${projectId}/billing/payables`)
  const form = page.getByRole('form', { name: k('Settle with return credits') })
  if (!await form.isVisible()) await page.locator('.billing-open').click()
  await form.getByRole('combobox', { name: k('Supplier') }).selectOption(partnerId)
  await expect(form.getByLabel(k('Use of the credit on {number}', { number: order.orderNumber }))).toHaveValue(/2,?200/)
  await looksRight(page, 'offset')
  await form.getByRole('button', { name: k('Record the offset') }).click()
  await expect(form.getByRole('status')).toBeVisible()
  expect(await send('GET', `/purchase-invoices/${bill.invoiceId}`)).toMatchObject({ balance: 8800 })
})

test('a bank file is matched, recorded, and not recorded again', async ({ page }, info) => {
  const { projectId, send } = await api(page)
  const made = await invoiced(send, projectId, `BK-${info.project.name}`)
  const file = { name: 'bank.csv', mimeType: 'text/csv', buffer: Buffer.from(`거래일,입금액,입금자\n${today},"22,000",BK-${info.project.name}상점\n${today},"1,000",모르는 사람\n`) }
  await signIn(page)
  await page.goto(`projects/${projectId}/billing/receivables`)
  const bank = page.getByRole('region', { name: k('Bank deposits') })
  await bank.locator('input[type=file]').setInputFiles(file)
  await expect(bank.getByRole('table', { name: k('Deposits') }).getByText('22,000')).toBeVisible()
  await looksRight(page, 'bank file')
  await bank.getByRole('button', { name: k('Record {count} deposits', { count: 1 }) }).click()
  await expect.poll(async () => (await made.now()).balance).toBe(0)
  const payments = async () => ((await send('GET', `/customer-payments?projectId=${projectId}`)) as { partnerId: string }[]).filter((one) => one.partnerId === made.partnerId).length
  expect(await payments()).toBe(1)
  await bank.locator('input[type=file]').setInputFiles({ ...file, name: 'again.csv' })
  await expect(bank.getByText(k('already recorded'))).toBeVisible()
  await expect(bank.getByRole('button', { name: k('Record {count} deposits', { count: 0 }) })).toBeDisabled()
  expect(await payments()).toBe(1)
})

test('the journal and the tax file are downloaded, and the journal balances', async ({ page }, info) => {
  const { projectId, send } = await api(page)
  await invoiced(send, projectId, `EX-${info.project.name}`)
  await signIn(page)
  await page.goto(`projects/${projectId}/billing`)
  const text = async (region: string, button: string) => {
    const box = page.getByRole('region', { name: region })
    const [file] = await Promise.all([page.waitForEvent('download'), box.getByRole('button', { name: button }).click()])
    const chunks: Buffer[] = []
    for await (const part of await file.createReadStream()) chunks.push(part as Buffer)
    return Buffer.concat(chunks).toString('utf8')
  }
  const journal = await text(k('Accounting export'), k('Download journal CSV'))
  expect(journal).toContain(`EX-${info.project.name}상점`)
  const [head, ...lines] = journal.replace(/^\uFEFF/, '').trim().split(/\r?\n/).map((line) => line.split(','))
  const sum = (title: RegExp) => lines.reduce((all, line) => all + Number(line[head.findIndex((one) => title.test(one))] || 0), 0)
  expect(sum(/차변|debit/i)).toBeGreaterThan(0)
  expect(sum(/차변|debit/i)).toBe(sum(/대변|credit/i))
  expect(await text(k('Tax invoice export'), k('Download CSV'))).toContain(`EX-${info.project.name}상점`)
})
