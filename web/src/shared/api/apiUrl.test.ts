import { expect, it } from 'vitest'
import { apiUrl } from './httpClient'

it('asks FlowMat about accounts and projects, and this service about everything else', () => {
  for (const path of ['/auth/login', '/users/me', '/projects', '/projects/p/edition', '/project-members?projectId=p']) {
    expect(apiUrl(path)).toBe(`/api${path}`)
  }
  for (const path of ['/items?projectId=p', '/sales-orders/search?projectId=p', '/today-work?projectId=p', '/units', '/inventories/projected']) {
    expect(apiUrl(path)).toBe(`/erp-api${path}`)
  }
})
