// Answers the few FlowMat calls the service and its screens make. The password is ignored and the token is the user's id.
import { createServer } from 'node:http'

// A new project for each run, so a run does not meet what an earlier one left in the database.
const project = process.env.PROJECT ?? 'p1'
const roles = { kim: 'owner', park: 'viewer' }
const names = { kim: '김사장', park: '박보기' }
// The screens read the user's id from the token, as a JWT.
const tokenOf = (id) => `h.${Buffer.from(JSON.stringify({ sub: id })).toString('base64url')}.s`
const userOf = (token) => { try { return JSON.parse(Buffer.from(token.split('.')[1], 'base64url')).sub } catch { return undefined } }
let down = false

createServer((request, response) => {
  const url = new URL(request.url, 'http://fake')
  const answer = (status, data, headers = {}) => {
    response.writeHead(status, { 'Content-Type': 'application/json', ...headers })
    response.end(JSON.stringify({ success: status < 400, data, message: status < 400 ? null : 'Authentication is required.' }))
  }
  // A test turns the answers about projects off and on again.
  if (url.pathname === '/control') { down = url.searchParams.get('down') === '1'; return answer(200, null) }
  if (!url.pathname.startsWith('/api/')) {
    response.writeHead(200, { 'Content-Type': 'text/html' })
    return response.end('<title>made-up FlowMat</title>')
  }
  if (url.pathname === '/api/auth/csrf') return answer(200, 'csrf')
  if (url.pathname === '/api/auth/login') {
    let body = ''
    request.on('data', (part) => { body += part })
    request.on('end', () => {
      const id = JSON.parse(body).userIdOrEmail
      if (!roles[id]) return answer(401, null)
      answer(200, { accessToken: tokenOf(id) }, { 'Set-Cookie': `flowmat_rt=${id}; Path=/api/auth; HttpOnly` })
    })
    return
  }
  if (url.pathname === '/api/auth/refresh') {
    const id = /flowmat_rt=(\w+)/.exec(request.headers.cookie ?? '')?.[1]
    return roles[id] ? answer(200, { accessToken: tokenOf(id) }) : answer(401, null)
  }
  if (url.pathname === '/api/auth/logout') return answer(200, null, { 'Set-Cookie': 'flowmat_rt=; Path=/api/auth; Max-Age=0' })
  const user = userOf(request.headers.authorization?.slice('Bearer '.length) ?? '')
  if (!roles[user]) return answer(401, null)
  if (url.pathname === '/api/users/me') return answer(200, { userId: user, userName: names[user] })
  if (down) return answer(503, null)
  if (url.pathname === '/api/users/me/permissions') return answer(200, { canManageUsers: false, canManageTemplates: false, canManageMasterData: false })
  if (url.pathname === '/api/projects') return answer(200, [{ projectId: project, projectName: '한빛 상사', projectStatus: 'active' }])
  if (url.pathname === `/api/projects/${project}`) return answer(200, { projectId: project, timeZone: 'Asia/Seoul', organizationId: 'org' })
  if (url.pathname === `/api/projects/${project}/edition`) return answer(200, { projectId: project, erp: true, mes: true, flow: true, version: 0 })
  if (url.pathname === '/api/project-members' && url.searchParams.get('projectId') === project) {
    return answer(200, Object.entries(roles).map(([userId, projectRole]) => ({ userId, projectRole, memberStatus: 'active', userName: names[userId] })))
  }
  return answer(404, null)
}).listen(Number(process.env.PORT ?? 8190), '127.0.0.1')
