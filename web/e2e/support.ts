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

/** None of the WCAG 2.1 A and AA problems axe finds, and nothing wider than the window. */
export async function looksRight(page: Page, where = page.url()) {
  const { violations } = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa']).analyze()
  expect.soft(violations.map((one) => `${one.id}: ${one.nodes.map((node) => `${node.target} (${node.any[0]?.message ?? node.failureSummary})`).join(' ')}`), where).toEqual([])
  expect.soft(await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth), where).toBeLessThanOrEqual(0)
}
