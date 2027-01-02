import { expect, test } from '@playwright/test'
import { api, k, looksRight, signIn, today } from './support'

/** The day so many days after today. */
const after = (days: number) => new Date(Date.parse(today) + days * 86_400_000).toISOString().slice(0, 10)

test('company details and account codes somebody else saved meanwhile are shown, and what was typed stays', async ({ page }) => {
  const { projectId, send } = await api(page)
  const details = async (fields: object) => send('PUT', `/billing-profiles/${projectId}`, { companyName: '한빛 상사', businessNumber: '123-45-67891',
    ...fields, expectedVersion: (await send('GET', `/billing-profiles/${projectId}`))?.version })
  await details({ address: null })
  await signIn(page)
  await page.goto(`projects/${projectId}/billing`)
  const form = page.getByRole('form', { name: k('Company details') })
  await expect(form.getByLabel(k('Company name'))).toHaveValue('한빛 상사')
  await form.getByLabel(k('Company name')).fill('한빛 상회')
  await details({ address: '방앗간로 1' })
  await form.getByRole('button', { name: k('Save company details') }).click()
  await form.getByRole('button', { name: k('Read it again') }).click()
  await expect(form.getByRole('status')).toContainText('방앗간로 1')
  await expect(form.getByLabel(k('Company name'))).toHaveValue('한빛 상회')
  await looksRight(page, 'company details')
  await form.getByRole('button', { name: k('Save company details') }).click()
  await expect(form.getByRole('status')).toHaveText(k('Saved.'))
  expect(await send('GET', `/billing-profiles/${projectId}`)).toMatchObject({ companyName: '한빛 상회', address: '방앗간로 1' })

  const accounts = page.getByRole('form', { name: k('Account codes') })
  await page.getByText(k('Account codes'), { exact: true }).click()
  await accounts.getByLabel('매출', { exact: true }).fill('4010')
  const saved = await send('GET', `/accounting-profiles/${projectId}`)
  await send('PUT', `/accounting-profiles/${projectId}`, { ...saved, bankAccount: '1030', expectedVersion: saved.version })
  await accounts.getByRole('button', { name: k('Save account codes') }).click()
  await accounts.getByRole('button', { name: k('Read it again') }).click()
  await expect(accounts.getByRole('status')).toContainText('→ 1030')
  await accounts.getByRole('button', { name: k('Save account codes') }).click()
  await expect(accounts.getByRole('status')).toHaveText(k('Saved.'))
  expect(await send('GET', `/accounting-profiles/${projectId}`)).toMatchObject({ revenueAccount: '4010', bankAccount: '1030' })
  // Left as the other tests expect them.
  await details({})
  const last = await send('GET', `/accounting-profiles/${projectId}`)
  await send('PUT', `/accounting-profiles/${projectId}`, { ...saved, expectedVersion: last.version })
})

test('a quote is told how long stock that expires can leave', async ({ page }, info) => {
  const { projectId, send } = await api(page)
  const code = `SD-${info.project.name}`
  const { itemId } = await send('POST', '/items', { projectId, itemCode: code, itemName: code, unitId: 'unit_ea', resourceCategory: 'product', lotManageYn: 'Y' })
  const { lotId } = await send('POST', '/lots', { projectId, itemId, lotNo: `${code}-1`, expiryDate: after(3) })
  await send('POST', '/inventories', { projectId, itemId, quantity: 5, location: 'A-1', lotId })
  await signIn(page)
  await page.goto(`projects/${projectId}/sales`)
  const form = page.getByRole('form', { name: k('New quote') })
  // A phone folds the form away behind its button.
  const open = page.getByRole('button', { name: k('New quote') })
  await expect(form.or(open).first()).toBeVisible()
  if (!await form.isVisible()) await open.click()
  await form.getByLabel(k('Line {n} item', { n: 1 })).selectOption(itemId)
  await form.getByLabel(k('Line {n} quantity', { n: 1 })).fill('4')
  await form.getByRole('button', { name: k('Find the ship date') }).click()
  await expect(form.getByText(k('Only until {date}, as stock expires or is needed after it.', { date: after(3) }))).toBeVisible()
  await form.getByText(k('Stock day by day')).click()
  const row = form.getByRole('row').filter({ hasText: k('LOT {lot} expires', { lot: `${code}-1` }) })
  await expect(row).toContainText(after(4))
  await looksRight(page, 'ship dates')
})
