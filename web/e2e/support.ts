import { ko } from '../src/shared/i18n/ko'
import AxeBuilder from '@axe-core/playwright'
import { expect, type Page } from '@playwright/test'

export async function signIn(page: Page, user = 'kim') {
  await page.goto('./')
  await page.getByLabel('아이디 또는 이메일').fill(user)
  await page.getByLabel('비밀번호').fill('any')
  await page.getByRole('button', { name: '로그인', exact: true }).click()
  await expect(page.getByRole('link', { name: '한빛 상사' })).toBeVisible()
}

/** Calls the service as this user, to set up what a screen shows. */
export async function api(page: Page, user = 'kim') {
  const { data } = await (await page.request.post('/api/auth/login', { data: { userIdOrEmail: user, password: 'any' } })).json()
  const headers = { Authorization: `Bearer ${data.accessToken}` }
  const [{ projectId }] = (await (await page.request.get('/api/projects', { headers })).json()).data
  const send = async (method: string, path: string, body?: object) => {
    const answer = await page.request.fetch(`/erp-api${path}`, { method, headers, data: body })
    expect(answer.status(), `${method} ${path}: ${await answer.text()}`).toBe(200)
    return (await answer.json()).data
  }
  return { projectId: projectId as string, send }
}

/** None of the WCAG 2.1 A and AA problems axe finds, nothing wider than the window, and no English left in the Korean screens. */
export async function looksRight(page: Page, where = page.url()) {
  const { violations } = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa']).analyze()
  expect.soft(violations.map((one) => `${one.id}: ${one.nodes.map((node) => `${node.target} (${node.any[0]?.message ?? node.failureSummary})`).join(' ')}`), where).toEqual([])
  expect.soft(await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth), where).toBeLessThanOrEqual(0)
  // Three English words in a row are a text nobody translated.
  expect.soft((await page.locator('body').innerText()).match(/\b[A-Za-z]{2,} [a-z]{2,} [a-z]{2,}[^\n]*/g) ?? [], where).toEqual([])
}

/** What the screens say for this English key, so a test names a button as they do. */
export function k(key: string, values: Record<string, string | number> = {}): string {
  const text = ko[key]
  if (text === undefined) throw new Error(`Not a text of the screens: ${key}`)
  return text.replace(/\{(\w+)\}/g, (_, name: string) => String(values[name]))
}

export const today = new Date(Date.now() + 9 * 3600_000).toISOString().slice(0, 10)
type Send = Awaited<ReturnType<typeof api>>['send']

/** Ten in stock, four of them shipped to a customer of its own and invoiced at 22,000. */
export async function invoiced(send: Send, projectId: string, name: string) {
  const requestId = () => crypto.randomUUID()
  await send('PUT', `/billing-profiles/${projectId}`, { companyName: '한빛 상사', businessNumber: '123-45-67891',
    expectedVersion: (await send('GET', `/billing-profiles/${projectId}`))?.version })
  const { itemId } = await send('POST', '/items', { projectId, itemCode: name, itemName: name, unitId: 'unit_ea', resourceCategory: 'product' })
  const { inventoryId } = await send('POST', '/inventories', { projectId, itemId, quantity: 10, location: 'A-1' })
  const { partnerId } = await send('POST', '/partners', { projectId, partnerName: `${name}상점`, customer: true, supplier: false })
  const order = await send('POST', '/sales-orders', { projectId, partnerId, orderDate: today, lines: [{ itemId, quantity: 4, unitPrice: 5000 }] })
  await send('POST', `/sales-orders/${order.salesOrderId}/confirm`, { expectedVersion: order.version })
  const shipment = await send('POST', '/sales-shipments', { salesOrderId: order.salesOrderId, shippedOn: today, requestId: requestId(),
    lines: [{ orderLineId: order.lines[0].lineId, inventoryId, quantity: 4 }] })
  const invoice = await send('POST', '/sales-invoices', { projectId, partnerId, shipmentIds: [shipment.shipmentId], issueDate: today,
    taxType: 'taxable', requestId: requestId() })
  const now = async () => await send('GET', `/sales-invoices/${invoice.invoiceId}`) as { balance: number; paidAmount: number; totalAmount: number }
  const pay = (amount: number) => send('POST', '/customer-payments', { projectId, partnerId, receivedOn: today, amount, method: 'bank_transfer', requestId: requestId() })
  return { itemId, inventoryId, partnerId, order, shipment, invoice, now, pay }
}
