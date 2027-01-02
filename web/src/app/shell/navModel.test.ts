import { describe, expect, it } from 'vitest'
import { navGroups, pathInProject } from './navModel'

const edition = (erp: boolean, flow: boolean) => ({ projectId: 'p', erp, mes: true, flow, version: 1, updatedBy: null, updatedAt: null })
const labels = (groups: ReturnType<typeof navGroups>) => groups.flatMap((group) => group.items.map((item) => item.label))

describe('the main menu', () => {
  it('has only the screens that need no project when there is none', () => {
    expect(labels(navGroups('', undefined, false))).toEqual(['Start page'])
  })

  it('has the screens that are here, and FlowMat\'s settings at FlowMat\'s own address', () => {
    const groups = navGroups('p', edition(true, true), true)
    expect(labels(groups)).toEqual(['Start page', 'Overview', 'Sales and purchases', 'Sales', 'Invoices', 'Receivables',
      'Inventory', 'Partners', 'Payables', 'Expenses and cash book', 'Cash forecast', 'Settings (in FlowMat)'])
    expect(groups.flatMap((group) => group.items).filter((item) => item.flowMat).map((item) => item.to)).toEqual(['/projects/p/settings'])
  })
})

describe('a project\'s edition', () => {
  it('leaves out the ERP screens it has off, and until it is known', () => {
    expect(labels(navGroups('p', edition(false, true), true))).toEqual(['Start page', 'Overview', 'Inventory', 'Settings (in FlowMat)'])
    expect(labels(navGroups('p', undefined, false))).not.toContain('Partners')
  })
})

describe('choosing another project', () => {
  it('keeps the screen and drops the ids of the old project', () => {
    expect(pathInProject('/projects/a/inventory', 'b')).toBe('/projects/b/inventory')
    expect(pathInProject('/projects/a/runs/run-1', 'b')).toBe('/projects/b/runs')
    expect(pathInProject('/projects/a/billing/receivables', 'b')).toBe('/projects/b/billing/receivables')
    expect(pathInProject('/projects/a/billing', 'b')).toBe('/projects/b/billing')
    expect(pathInProject('/projects/a/workflows/w', 'b')).toBe('/')
  })

  it('stays on a screen that belongs to no project', () => {
    expect(pathInProject('/organizations', 'b')).toBeNull()
  })
})
