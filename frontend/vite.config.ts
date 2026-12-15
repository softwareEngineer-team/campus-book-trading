import { execFile } from 'node:child_process'
import { readFile } from 'node:fs/promises'
import { fileURLToPath, URL } from 'node:url'
import { promisify } from 'node:util'

import { defineConfig, type Plugin } from 'vite'
import vue from '@vitejs/plugin-vue'
import vueDevTools from 'vite-plugin-vue-devtools'

const backend = 'http://127.0.0.1:8080'

function localListingSession(): Plugin {
  const sessionFile = new URL('../backend/target/local-listing-session.txt', import.meta.url)
  const backendDirectory = fileURLToPath(new URL('../backend/', import.meta.url))
  const run = promisify(execFile)
  let refreshing: Promise<void> | undefined

  async function currentToken() {
    const token = (await readFile(sessionFile, 'utf8').catch(() => '')).trim()
    if (!/^[A-Za-z0-9_-]{43}$/.test(token)) return null

    const session = await fetch(backend + '/api/v1/auth/me', {
      headers: { Cookie: 'BOOK_SESSION=' + token },
      signal: AbortSignal.timeout(3000),
    })
    if (session.status === 401) return null
    if (!session.ok) throw new Error('Local session verification failed')
    return token
  }

  async function refreshSession() {
    const args = [
      '-B',
      '-ntp',
      '-Dtest=LocalListingSessionTest',
      '-Dlisting.local-session=true',
      'test',
    ]
    const options = { cwd: backendDirectory, timeout: 120_000, windowsHide: true }
    if (process.platform === 'win32') {
      await run('cmd.exe', ['/d', '/c', 'mvnw.cmd', ...args], options)
    } else {
      await run('./mvnw', args, options)
    }
  }

  return {
    name: 'local-listing-session',
    apply: 'serve',
    configureServer(server) {
      server.middlewares.use('/__local/listing-login', async (request, response) => {
        const loopback = ['127.0.0.1', '::1', '::ffff:127.0.0.1']
        const host = request.headers.host ?? ''
        const fetchSite = request.headers['sec-fetch-site']
        if (
          request.method !== 'POST' ||
          !loopback.includes(request.socket.remoteAddress ?? '') ||
          !/^(localhost|127\.0\.0\.1|\[::1\])(:\d+)?$/.test(host) ||
          (fetchSite !== undefined && fetchSite !== 'same-origin' && fetchSite !== 'none')
        ) {
          response.statusCode = 404
          response.end()
          return
        }

        response.setHeader('Cache-Control', 'no-store')
        const testCredentials = Buffer.from(
          'listing-browser-test@local.invalid:ListingDemo2026',
        ).toString('base64')
        if (request.headers.authorization !== 'Basic ' + testCredentials) {
          response.statusCode = 401
          response.end()
          return
        }
        try {
          let token = await currentToken()
          if (!token) {
            const health = await fetch(backend + '/actuator/health', {
              signal: AbortSignal.timeout(3000),
            })
            if (!health.ok) throw new Error('Backend unavailable')
            await (refreshing ??= refreshSession().finally(() => {
              refreshing = undefined
            }))
            token = await currentToken()
          }
          if (!token) throw new Error('New test session rejected')
          response.statusCode = 204
          response.setHeader(
            'Set-Cookie',
            'BOOK_SESSION=' + token + '; Path=/; HttpOnly; SameSite=Lax',
          )
          response.end()
        } catch {
          response.statusCode = 503
          response.setHeader('Content-Type', 'text/plain; charset=utf-8')
          response.end('暂时无法准备本地测试账号。请确认后端和本机 PostgreSQL 已启动，再刷新此页。')
        }
      })
    },
  }
}

export default defineConfig({
  plugins: [vue(), vueDevTools(), localListingSession()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    proxy: {
      '/api': {
        target: backend,
        changeOrigin: true,
      },
    },
  },
})
