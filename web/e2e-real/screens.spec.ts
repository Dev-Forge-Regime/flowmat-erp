import { closeSync, openSync, readFileSync, rmSync } from 'node:fs'
import { expect, test, type BrowserContext, type Page } from '@playwright/test'

// The screens beside a real FlowMat (docs/real-flowmat.md). A token lasts 20 seconds here.
const { FLOWMAT = '', ERP = '', FLOWMAT_RUN = '' } = process.env
const tag = Date.now().toString(36)
const today = new Date(Date.now() + 9 * 3600_000).toISOString().slice(0, 10)
const wait = (ms: number) => new Promise((done) => setTimeout(done, ms))

async function token() {
  const answer = await fetch(`${FLOWMAT}/auth/login`, { method: 'POST', headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ userIdOrEmail: 'demo-owner', password: 'demo1234' }) })
  return (await answer.json()).data.accessToken as string
}
let bearer = { value: '', at: 0 }
async function send(base: string, method: string, path: string, body?: object) {
  if (Date.now() - bearer.at > 15_000) bearer = { value: await token(), at: Date.now() }
  const answer = await fetch(base + path, { method, headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${bearer.value}` },
    body: body && JSON.stringify(body) })
  const text = await answer.text()
  expect(answer.status, `${method} ${path}: ${text}`).toBe(200)
  return JSON.parse(text).data
}

const signedOut = (page: Page) => page.locator('input[type=password]')
async function signIn(page: Page, at: '/' | '/erp/') {
  await page.goto(at)
  // FlowMat's own form has no labels tied to its fields.
  await page.locator('input[type=password]').fill('demo1234')
  await page.locator('form').filter({ has: page.locator('input[type=password]') }).locator('input').first().fill('demo-owner')
  await page.locator('input[type=password]').press('Enter')
  await expect(signedOut(page)).toHaveCount(0)
}
const names = async () => (await send(ERP, 'GET', `/partners?projectId=${project}`) as { partnerName: string }[]).map((one) => one.partnerName)
const newPartner = (page: Page) => page.getByRole('form', { name: '새 거래처' })
async function fillPartner(page: Page, name: string) {
  await page.goto(`/erp/projects/${project}/partners`)
  await newPartner(page).getByLabel('이름', { exact: true }).fill(name)
  await newPartner(page).getByLabel('담당자').fill('홍길동')
}

let context: BrowserContext, project = '', other = ''
test.describe.configure({ mode: 'serial' })
test.beforeAll(async ({ browser }) => {
  context = await browser.newContext({ baseURL: process.env.SITE, locale: 'ko-KR', timezoneId: 'Asia/Seoul', viewport: { width: 1280, height: 900 } })
  const open = async (projectName: string) => (await send(FLOWMAT, 'POST', '/projects', { projectName, ownerId: 'demo-owner' })).projectId
  project = await open(`상사 ${tag}`)
  other = await open(`다른 곳 ${tag}`)
})
test.afterAll(async () => { rmSync(`${FLOWMAT_RUN}/down`, { force: true }); await context?.close() })

test('signed in on FlowMat is signed in here, and another project is another set of books', async () => {
  const [flowMat, erp] = [await context.newPage(), await context.newPage()]
  await signIn(flowMat, '/')
  await erp.goto('/erp/')
  await expect(erp.getByRole('link', { name: `상사 ${tag}` })).toBeVisible()
  await expect(signedOut(erp)).toHaveCount(0)
  await send(ERP, 'POST', '/partners', { projectId: other, partnerName: '저쪽 거래처', customer: true })
  await erp.goto(`/erp/projects/${project}/partners`)
  await expect(erp.getByText('아직 거래처가 없습니다. 첫 거래처를 넣으세요.')).toBeVisible()
  await erp.getByRole('combobox', { name: '지금 프로젝트' }).selectOption(other)
  await expect(erp).toHaveURL(new RegExp(`/projects/${other}/partners`))
  await expect(erp.getByText('저쪽 거래처')).toBeVisible()
})

test('a day\'s trade, from the item to the payment', async () => {
  const page = await context.newPage()
  const at = (path: string) => page.goto(`/erp/projects/${project}/${path}`)
  await at('partners')
  for (const [name, role] of [['한빛제당', '공급처'], ['서울상점', '고객']]) {
    const form = newPartner(page)
    await form.getByLabel('이름', { exact: true }).fill(name)
    await form.getByLabel(role === '고객' ? '공급처' : '고객', { exact: true }).uncheck()
    await form.getByLabel(role, { exact: true }).check()
    await form.getByRole('button', { name: '거래처 넣기' }).click()
    await expect(page.getByRole('table', { name: '거래처' }).getByText(name)).toBeVisible()
  }
  await at('inventory')
  await page.getByLabel('코드 *').fill('SUGAR')
  await page.getByLabel('이름 *').fill('설탕')
  await page.getByLabel('단위 *').selectOption('unit_kg')
  await page.getByRole('button', { name: '추가', exact: true }).click()
  await expect(page.getByRole('table', { name: '품목 목록' }).getByText('SUGAR')).toBeVisible()

  await at('inventory?tab=purchasing')
  const draft = page.getByRole('form', { name: '새 발주' })
  await draft.getByLabel('공급처', { exact: true }).fill('한빛제당')
  await draft.getByLabel('1번째 줄 품목').selectOption({ index: 1 })
  await draft.getByLabel('1번째 줄 수량').fill('10')
  await draft.getByLabel('1번째 줄 단가').fill('1000')
  await draft.getByRole('button', { name: '초안으로 저장' }).click()
  const order = page.getByRole('region', { name: /^발주 PO-/ })
  await page.getByRole('button', { name: /^PO-/ }).first().click()
  await order.getByRole('button', { name: '발주', exact: true }).click()
  await order.getByRole('button', { name: '입고', exact: true }).click()
  await order.getByLabel('SUGAR 입고').fill('10')
  await order.getByLabel('SUGAR의 위치').fill('A-1')
  await order.getByRole('button', { name: '입고 저장' }).click()
  await expect(order.getByRole('list', { name: '입고 내역' }).getByRole('listitem')).toHaveCount(1)

  await at('sales')
  const quote = page.getByRole('form', { name: '새 견적' })
  await quote.getByRole('combobox', { name: '고객', exact: true }).selectOption({ label: '서울상점' })
  await quote.getByLabel('1번 줄 품목').selectOption({ index: 1 })
  await quote.getByLabel('1번 줄 수량').fill('4')
  await quote.getByLabel('1번 줄 단가').fill('5000')
  await quote.getByRole('button', { name: '견적 넣기' }).click()
  await page.getByRole('button', { name: '수주 확정' }).click()
  await page.getByRole('button', { name: '출하하기' }).click()
  await expect(page.getByRole('table', { name: '출하 내역' }).getByText('20,000')).toBeVisible()

  await at('billing')
  await page.getByRole('form', { name: '회사 정보' }).getByLabel('상호').fill('한빛 상사')
  await page.getByRole('form', { name: '회사 정보' }).getByLabel('사업자등록번호').fill('123-45-67891')
  await page.getByRole('button', { name: '회사 정보 저장' }).click()
  await page.getByRole('button', { name: '새 매출 전표' }).click()
  const invoice = page.getByRole('region', { name: '새 매출 전표' })
  await invoice.getByRole('combobox', { name: '고객' }).selectOption({ label: '서울상점' })
  await invoice.getByRole('checkbox').check()
  await invoice.getByRole('button', { name: '전표 발행' }).click()
  await expect(page.getByRole('table', { name: '매출 전표', exact: true }).getByText('22,000').first()).toBeVisible()

  await at('billing/receivables')
  await page.locator('.billing-open').click()
  const paid = page.getByRole('form', { name: '입금 기록' })
  await paid.getByRole('combobox', { name: '고객' }).selectOption({ label: '서울상점' })
  await paid.getByLabel('금액(원)').fill('22000')
  await paid.getByRole('button', { name: '입금 기록' }).click()
  await expect(paid.getByRole('status')).toBeVisible()
  const owed = await send(ERP, 'GET', `/receivables?projectId=${project}&asOf=${today}`) as { balance: number }[]
  expect(owed.reduce((sum, one) => sum + one.balance, 0)).toBe(0)
  // None of it is in FlowMat's own ERP.
  expect(await send(FLOWMAT, 'GET', `/partners?projectId=${project}`)).toEqual([])
  await page.close()
})

test('a form left until the token has run out is saved once, as typed', async () => {
  const page = await context.newPage()
  const refreshed = page.waitForResponse((one) => one.url().endsWith('/api/auth/refresh') && one.request().method() === 'POST', { timeout: 60_000 })
  await fillPartner(page, '오래 적은 거래처')
  await refreshed
  const again = page.waitForResponse((one) => one.url().endsWith('/api/auth/refresh'), { timeout: 60_000 })
  await wait(25_000)
  await expect(newPartner(page).getByLabel('담당자')).toHaveValue('홍길동')
  await newPartner(page).getByRole('button', { name: '거래처 넣기' }).click()
  await again
  await expect(page.getByRole('table', { name: '거래처' }).getByText('오래 적은 거래처')).toBeVisible()
  expect((await names()).filter((one) => one === '오래 적은 거래처')).toHaveLength(1)
  await page.close()
})

test('while FlowMat is down nothing is saved and nothing typed is lost, and afterwards it is saved once', async () => {
  const page = await context.newPage()
  await fillPartner(page, '꺼진 사이 거래처')
  const save = newPartner(page).getByRole('button', { name: '거래처 넣기' })
  closeSync(openSync(`${FLOWMAT_RUN}/down`, 'w'))
  process.kill(Number(readFileSync(`${FLOWMAT_RUN}/flowmat.pid`, 'utf8')), 'SIGKILL')
  await wait(1000)
  await save.click()
  const said = newPartner(page).getByRole('alert')
  await expect(said).toHaveText('FlowMat이 응답하지 않아 처리하지 않았습니다. 잠시 뒤 다시 해 보세요.', { timeout: 30_000 })
  // The same once the token has run out and cannot be renewed: the form stays, and so does the sign-in.
  await wait(21_000)
  await save.click()
  await expect(save).toBeEnabled({ timeout: 30_000 })
  await expect(said).toBeVisible()
  await expect(newPartner(page).getByLabel('담당자')).toHaveValue('홍길동')
  // A page opened meanwhile says why it waits, and opens by itself at its own address afterwards.
  const reading = await context.newPage()
  await reading.goto(`/erp/projects/${project}/partners`)
  await expect(reading.getByText('로그아웃된 것이 아니며', { exact: false })).toBeVisible()
  await expect(signedOut(reading)).toHaveCount(0)
  rmSync(`${FLOWMAT_RUN}/down`)
  await expect.poll(() => fetch(`${FLOWMAT}/actuator/health/readiness`).then((one) => one.status, () => 0), { timeout: 120_000 }).toBe(200)
  await expect(newPartner(page).getByLabel('이름', { exact: true })).toHaveValue('꺼진 사이 거래처')
  await save.click()
  await expect(page.getByRole('table', { name: '거래처' }).getByText('꺼진 사이 거래처')).toBeVisible()
  expect((await names()).filter((one) => one === '꺼진 사이 거래처')).toHaveLength(1)
  await expect(reading.getByRole('table', { name: '거래처' }).getByText('꺼진 사이 거래처')).toBeVisible({ timeout: 30_000 })
  await expect(reading).toHaveURL(new RegExp(`/projects/${project}/partners$`))
  await reading.close()
  await page.close()
})

test('a payment whose answer is lost on the way is recorded once when sent again', async () => {
  const page = await context.newPage()
  const count = async () => (await send(ERP, 'GET', `/customer-payments?projectId=${project}`) as unknown[]).length
  const before = await count()
  await page.goto(`/erp/projects/${project}/billing/receivables`)
  await page.locator('.billing-open').click()
  const paid = page.getByRole('form', { name: '입금 기록' })
  await paid.getByRole('combobox', { name: '고객' }).selectOption({ label: '서울상점' })
  await paid.getByLabel('금액(원)').fill('700')
  await page.route('**/erp-api/customer-payments', async (route) => {
    if (route.request().method() !== 'POST') return route.continue()
    await route.fetch()
    await route.abort('connectionreset')
  })
  await paid.getByRole('button', { name: '입금 기록' }).click()
  await expect(paid.getByRole('alert')).toHaveText('서버의 응답을 받지 못했습니다. 저장됐는지 먼저 확인한 뒤 다시 하세요.')
  await expect(paid.getByLabel('금액(원)')).toHaveValue('700')
  await page.unroute('**/erp-api/customer-payments')
  await paid.getByRole('button', { name: '입금 기록' }).click()
  await expect(paid.getByRole('status')).toBeVisible()
  expect(await count()).toBe(before + 1)
  await page.close()
})

test('signing out here signs FlowMat out, and the other way round', async () => {
  const [flowMat, erp] = [await context.newPage(), await context.newPage()]
  await flowMat.goto(`/projects/${project}/partners`)
  await erp.goto(`/erp/projects/${project}/partners`)
  await expect(erp.getByRole('heading', { level: 1, name: '거래처' })).toBeVisible()
  await flowMat.locator('.shell-account__toggle').click()
  await flowMat.getByRole('button', { name: '로그아웃' }).click()
  await expect(signedOut(flowMat)).toBeVisible()
  // By itself, without a reload.
  await expect(signedOut(erp)).toBeVisible()

  await signIn(erp, '/erp/')
  await flowMat.goto(`/projects/${project}/partners`)
  await expect(flowMat.getByRole('heading', { level: 1, name: '거래처' })).toBeVisible()
  await erp.goto(`/erp/projects/${project}/partners`)
  await erp.locator('.shell-account__toggle').click()
  await erp.getByRole('button', { name: '로그아웃' }).click()
  await expect(signedOut(erp)).toBeVisible()
  // FlowMat's open page does not notice until its token runs out or it is loaded again (docs/real-flowmat.md).
  await flowMat.reload()
  await expect(signedOut(flowMat)).toBeVisible()
})
