import { spawn, spawnSync } from 'node:child_process'
import { existsSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { setTimeout as delay } from 'node:timers/promises'

const backend = fileURLToPath(new URL('../backend/', import.meta.url))
const frontend = fileURLToPath(new URL('../frontend/', import.meta.url))
const windows = process.platform === 'win32'
const children = []
let stopping = false

function stop(code) {
  if (stopping) return
  stopping = true
  for (const child of children) {
    if (!child.pid || child.exitCode !== null) continue
    if (windows) spawnSync('taskkill', ['/pid', String(child.pid), '/T', '/F'], { stdio: 'ignore' })
    else { try { process.kill(-child.pid, 'SIGTERM') } catch {} }
  }
  process.exit(code)
}

function start(command, args, cwd) {
  const child = spawn(command, args, { cwd, stdio: 'inherit', detached: !windows })
  children.push(child)
  child.on('error', err => { console.error(err.message); stop(1) })
  child.on('exit', code => stop(code ?? 1))
}
process.on('SIGINT', () => stop(0))
process.on('SIGTERM', () => stop(0))

if (!existsSync(frontend + 'node_modules/vite/bin/vite.js')) {
  console.error('Install frontend dependencies first: cd frontend, then run npm ci.')
  process.exit(1)
}
const port = process.env.SERVER_PORT || '8080'
if (!/^\d+$/.test(port) || Number(port) < 1 || Number(port) > 65535) {
  console.error('SERVER_PORT must be a port number between 1 and 65535.')
  process.exit(1)
}
start(windows ? 'cmd.exe' : 'sh', windows ? ['/d', '/c', 'mvnw.cmd', 'spring-boot:run'] : ['mvnw', 'spring-boot:run'], backend)
process.env.API_TARGET = 'http://127.0.0.1:' + port
while (!stopping) {
  try {
    const response = await fetch(process.env.API_TARGET + '/api/health', { signal: AbortSignal.timeout(1200) })
    if (response.ok && (await response.json()).status === 'UP') break
  } catch { /* The backend may still be compiling or starting. */ }
  await delay(500)
}
start(process.execPath, ['node_modules/vite/bin/vite.js'], frontend)
