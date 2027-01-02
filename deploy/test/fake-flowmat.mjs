// The part of FlowMat the ERP asks, for scripts/try-install.sh: the token is the user's id, and kim owns project p1.
import { createServer } from 'node:http'

const answers = {
  '/api/users/me': (user) => ({ userId: user }),
  '/api/projects/p1': () => ({ projectId: 'p1', timeZone: 'Asia/Seoul', organizationId: 'org' }),
  '/api/projects/p1/edition': () => ({ erp: true, mes: true, flow: true }),
  '/api/project-members?projectId=p1': () => [{ userId: 'kim', projectRole: 'owner', memberStatus: 'active' }],
}

createServer((request, response) => {
  if (!request.url.startsWith('/api/')) return response.end('made-up FlowMat')
  const user = /^Bearer (\w+)$/.exec(request.headers.authorization ?? '')?.[1]
  const answer = answers[request.url]
  const status = !user ? 401 : !answer ? 404 : user === 'kim' || request.url === '/api/users/me' ? 200 : 403
  response.writeHead(status, { 'Content-Type': 'application/json' })
  response.end(JSON.stringify(status === 200 ? { success: true, data: answer(user) } : { success: false, message: 'No.' }))
}).listen(8080)
