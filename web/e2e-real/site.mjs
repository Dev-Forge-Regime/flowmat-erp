// One site for FlowMat and this service, as deploy/Caddyfile makes it: /erp/ and /erp-api/ here, everything else FlowMat's.
import { createReadStream, existsSync } from 'node:fs'
import { createServer, request } from 'node:http'
import { extname, join, normalize } from 'node:path'

const { FLOWMAT, ERP, SITE_PORT, FLOWMAT_SCREENS } = process.env
const types = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.css': 'text/css', '.svg': 'image/svg+xml', '.json': 'application/json', '.woff2': 'font/woff2' }

function pass(from, to, target) {
  const onward = request(target, { method: from.method, headers: from.headers }, (answer) => {
    to.writeHead(answer.statusCode, answer.headers)
    answer.pipe(to)
  })
  // What a proxy answers while what is behind it is down.
  onward.on('error', () => { if (!to.headersSent) to.writeHead(502); to.end() })
  from.pipe(onward)
}

createServer((from, to) => {
  if (from.url.startsWith('/erp-api/')) return pass(from, to, ERP + from.url.slice('/erp-api'.length))
  if (from.url.startsWith('/erp/')) return pass(from, to, ERP + from.url)
  if (from.url.startsWith('/api/')) return pass(from, to, FLOWMAT + from.url.slice('/api'.length))
  const path = join(FLOWMAT_SCREENS, normalize(new URL(from.url, 'http://site').pathname))
  const file = extname(path) && existsSync(path) ? path : join(FLOWMAT_SCREENS, 'index.html')
  to.writeHead(200, { 'Content-Type': types[extname(file)] ?? 'application/octet-stream' })
  createReadStream(file).pipe(to)
}).listen(Number(SITE_PORT), '127.0.0.1')
