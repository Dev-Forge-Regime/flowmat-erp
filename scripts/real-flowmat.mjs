// The ERP with a real FlowMat (docs/real-flowmat.md), started by scripts/with-real-flowmat.sh.
import assert from 'node:assert/strict'
import { execFileSync } from 'node:child_process'
import { randomUUID } from 'node:crypto'

const { FLOWMAT, ERP, FLOWMAT_PID, FLOWMAT_DB } = process.env
const tag = Date.now().toString(36)
const today = new Date(Date.now() + 9 * 3600_000).toISOString().slice(0, 10)

async function call(base, token, method, path, body) {
  const answer = await fetch(base + path, {
    method, headers: { 'Content-Type': 'application/json', ...(token && { Authorization: `Bearer ${token}` }) },
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  const text = await answer.text()
  const parsed = text ? JSON.parse(text) : {}
  return { status: answer.status, data: parsed.data, message: parsed.message }
}
const as = (base, token) => async (method, path, body) => {
  const answer = await call(base, token, method, path, body)
  assert.equal(answer.status, 200, `${method} ${path}: ${answer.status} ${answer.message}`)
  return answer.data
}
const step = async (name, work) => { const answer = await work(); console.log(`ok: ${name}`); return answer }
const signIn = async (userIdOrEmail) => (await as(FLOWMAT)('POST', '/auth/login', { userIdOrEmail, password: 'demo1234' })).accessToken
const sql = (statement) => execFileSync('docker', ['exec', FLOWMAT_DB, 'psql', '-q', '-U', 'flowmat', '-d', 'flowmat', '-v', 'ON_ERROR_STOP=1', '-c', statement])
function person(user, project, role) {
  sql(`insert into users(user_id,user_name,user_email,user_pwd,user_birth,user_tel) select '${user}','${user}','${user}@test.local',user_pwd,user_birth,user_tel
    from users where user_id='demo-owner'`)
  if (role) sql(`insert into project_member(project_member_id,project_id,user_id,project_role) values('${user}','${project}','${user}','${role}')`)
}

const owner = await signIn('demo-owner')
const flowMat = as(FLOWMAT, owner)
const open = async (name) => (await flowMat('POST', '/projects', { projectName: `${name} ${tag}`, ownerId: 'demo-owner' })).projectId
const project = await open('ERP')

await step('FlowMat answers with what the client reads', async () => {
  assert.equal((await flowMat('GET', '/users/me')).userId, 'demo-owner')
  assert.equal(typeof (await flowMat('GET', '/users/me/permissions')).canManageMasterData, 'boolean')
  const facts = await flowMat('GET', `/projects/${project}`)
  assert.equal(facts.timeZone, 'Asia/Seoul')
  assert.ok('organizationId' in facts)
  const edition = await flowMat('GET', `/projects/${project}/edition`)
  assert.deepEqual([edition.erp, edition.mes, edition.flow], [true, true, true])
  const members = await flowMat('GET', `/project-members?projectId=${project}`)
  assert.deepEqual(members.map((one) => [one.userId, one.projectRole, one.memberStatus]), [['demo-owner', 'owner', 'active']])
  assert.equal((await call(FLOWMAT, owner, 'GET', '/projects/none')).status, 404)
  assert.equal((await call(FLOWMAT, 'nonsense', 'GET', '/users/me')).status, 401)
})

/** Buys, sells and collects through one of the two, and gives the figures it ended with. */
async function journey(base, projectId) {
  const send = as(base, owner)
  const requestId = () => randomUUID()
  await send('PUT', `/billing-profiles/${projectId}`, { companyName: 'Journey', businessNumber: '123-45-67891' })
  const mill = (await send('POST', '/partners', { projectId, partnerName: 'Mill', customer: false, supplier: true })).partnerId
  const bakery = (await send('POST', '/partners', { projectId, partnerName: 'Bakery', customer: true })).partnerId
  const flour = (await send('POST', '/items', { projectId, itemCode: 'FLOUR', itemName: '밀가루', itemType: 'raw_material', unitId: 'unit_kg' })).itemId
  const draft = await send('POST', '/purchase-orders', { projectId, supplierName: 'Mill', lines: [{ itemId: flour, quantity: 10, unitPrice: 812.5 }] })
  await send('POST', `/purchase-orders/${draft.purchaseOrderId}/order`)
  const received = await send('POST', `/purchase-orders/${draft.purchaseOrderId}/receipts`,
    { requestId: requestId(), lines: [{ lineId: draft.lines[0].lineId, quantity: 10, location: 'RM' }] })
  const { receiptId, inventoryId } = received.receipts[0]
  const bill = await send('POST', '/purchase-invoices', { projectId, partnerId: mill, receiptIds: [receiptId], issueDate: today, taxType: 'taxable', requestId: requestId() })
  await send('POST', '/supplier-payments', { projectId, partnerId: mill, paidOn: today, amount: bill.totalAmount, method: 'bank_transfer', requestId: requestId() })
  const order = await send('POST', '/sales-orders', { projectId, partnerId: bakery, orderDate: today, lines: [{ itemId: flour, quantity: 3, unitPrice: 1333 }] })
  await send('POST', `/sales-orders/${order.salesOrderId}/confirm`, { expectedVersion: 0 })
  const shipment = await send('POST', '/sales-shipments',
    { salesOrderId: order.salesOrderId, shippedOn: today, requestId: requestId(), lines: [{ orderLineId: order.lines[0].lineId, inventoryId, quantity: 3 }] })
  const invoice = await send('POST', '/sales-invoices',
    { projectId, partnerId: bakery, shipmentIds: [shipment.shipmentId], issueDate: today, taxType: 'taxable', requestId: requestId() })
  await send('POST', '/customer-payments', { projectId, partnerId: bakery, receivedOn: today, amount: invoice.totalAmount, method: 'bank_transfer', requestId: requestId() })
  const ledger = await send('GET', `/inventory-transactions?projectId=${projectId}`)
  return {
    numbers: [draft, order, shipment, bill, invoice].map((one) => one.orderNumber ?? one.shipmentNumber ?? one.invoiceNumber),
    bill: [bill.supplyAmount, bill.taxAmount, bill.totalAmount, (await send('GET', `/purchase-invoices/${bill.invoiceId}`)).balance].map(Number),
    invoice: [invoice.supplyAmount, invoice.taxAmount, invoice.totalAmount, (await send('GET', `/sales-invoices/${invoice.invoiceId}`)).balance].map(Number),
    stock: Number((await send('GET', `/inventories/${inventoryId}`)).quantity),
    ledger: ledger.map((one) => `${one.transactionType} ${Number(one.quantityDelta)}`).sort(),
  }
}

await step('bought, sold and collected, with the figures FlowMat\'s own ERP gives', async () => {
  const here = await journey(ERP, project)
  assert.equal(here.stock, 7)
  assert.equal(here.invoice.at(-1), 0)
  assert.ok(here.ledger.length >= 2)
  assert.deepEqual(here, await journey(FLOWMAT, await open('Own')))
  assert.deepEqual(await flowMat('GET', `/partners?projectId=${project}`), [], 'nothing of it is in FlowMat')
  console.log(JSON.stringify(here))
})

await step('a viewer reads and does not write, and an outsider does neither', async () => {
  person(`view-${tag}`, project, 'viewer')
  person(`out-${tag}`)
  const [viewer, outsider] = [await signIn(`view-${tag}`), await signIn(`out-${tag}`)]
  const partner = { projectId: project, partnerName: 'Theirs', customer: true }
  assert.equal((await as(ERP, viewer)('GET', `/partners?projectId=${project}`)).length, 2)
  assert.equal((await call(ERP, viewer, 'POST', '/partners', partner)).status, 403)
  for (const [method, path, body] of [['GET', `/partners?projectId=${project}`], ['POST', '/partners', partner]]) {
    const [here, there] = [await call(ERP, outsider, method, path, body), await call(FLOWMAT, outsider, method, path, body)]
    assert.equal(here.status, 403)
    assert.deepEqual(here, there, 'the same refusal as FlowMat\'s own')
  }
  assert.equal((await call(ERP, outsider, 'PUT', '/units/unit_ea', {})).status, 403)
  assert.equal((await call(ERP, undefined, 'GET', '/units')).status, 401)
  assert.equal((await call(ERP, 'nonsense', 'GET', '/units')).status, 401)
  sql(`update project_member set member_status='removed' where project_member_id='view-${tag}'`)
  assert.equal((await call(ERP, viewer, 'GET', `/partners?projectId=${project}`)).status, 403)
})

await step('a project without ERP is refused as FlowMat refuses it', async () => {
  const without = await open('No ERP')
  await flowMat('PUT', `/projects/${without}/edition`, { erp: false, mes: true, flow: true, expectedVersion: 0 })
  const [here, there] = [await call(ERP, owner, 'GET', `/partners?projectId=${without}`), await call(FLOWMAT, owner, 'GET', `/partners?projectId=${without}`)]
  assert.equal(here.status, 403)
  assert.deepEqual(here, there)
})

await step('while FlowMat hangs nothing is written, and it goes on afterwards', async () => {
  const partner = { projectId: project, partnerName: 'Later', customer: true }
  process.kill(Number(FLOWMAT_PID), 'SIGSTOP')
  try {
    const since = Date.now()
    assert.equal((await call(ERP, owner, 'POST', '/partners', partner)).status, 502)
    assert.ok(Date.now() - since < 10_000)
  } finally {
    process.kill(Number(FLOWMAT_PID), 'SIGCONT')
  }
  assert.equal((await as(ERP, owner)('GET', `/partners?projectId=${project}`)).length, 2)
  await as(ERP, owner)('POST', '/partners', partner)
})
console.log('All good.')
