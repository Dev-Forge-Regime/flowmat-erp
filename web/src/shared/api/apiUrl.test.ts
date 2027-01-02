import { readdirSync, readFileSync } from 'node:fs'
import { join, relative } from 'node:path'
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

const filesBelow = (directory: string): string[] => readdirSync(directory, { withFileTypes: true }).flatMap((entry) =>
  entry.name === 'build' ? [] : entry.isDirectory() ? filesBelow(join(directory, entry.name)) : [join(directory, entry.name)])

it('has no endpoint of this service under a path that goes to FlowMat', () => {
  const modules = join(import.meta.dirname, '..', '..', '..', '..', 'modules')
  const endpoints = filesBelow(modules).filter((file) => file.endsWith('Controller.java')).flatMap((file) => {
    const source = readFileSync(file, 'utf8')
    const quoted = (annotation: string) => [...annotation.matchAll(/"(\/[^"]*)"/g)].map((one) => one[1])
    const start = source.search(/\bclass \w+/)
    const mappings = (part: string) => [...part.matchAll(/@\w*Mapping\(([^)]*)\)/g)].flatMap((one) => quoted(one[1]))
    const base = mappings(source.slice(0, start))
    // A class without a path of its own has them on its methods.
    return base.length > 0 ? base : mappings(source.slice(start))
  })
  expect(endpoints.length).toBeGreaterThan(50)
  expect(endpoints).toContain('/sales-orders')
  expect(endpoints.filter((path) => !apiUrl(path).startsWith('/erp-api/'))).toEqual([])
})

it('is the only way the screens call a server, but for the sign-in', () => {
  const src = join(import.meta.dirname, '..', '..')
  const around = filesBelow(src).filter((file) => /\.tsx?$/.test(file) && !file.includes('.test.'))
    .filter((file) => /\bfetch\(|XMLHttpRequest|EventSource|WebSocket|sendBeacon|['"`]\/(erp-)?api\b/.test(readFileSync(file, 'utf8')))
    .map((file) => relative(src, file).replaceAll('\\', '/')).sort()
  expect(around).toEqual(['entities/auth/api/useLoginMutation.ts', 'entities/auth/lib/authSession.ts', 'shared/api/httpClient.ts'])
})
