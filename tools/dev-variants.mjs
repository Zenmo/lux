// dev-variants.mjs — the three GridNode pop-up designs of issue #151, each on its own localhost URL.
//
//   usage:  npm run dev:variants                 (from the repo root, or from demo/frontend)
//           node tools/dev-variants.mjs a c      (only these designs)
//
// The issue asks for "different local hosts URLs so someone can easily compare the difference in frontend
// UI/UX design". One vite dev server per design is the honest way to give that: three ports, three tabs, no
// query string to keep straight and no shared state between them, so a reload never lands you on the wrong
// design halfway through a comparison. Each server pins its design through a vite `--mode` file
// (`demo/frontend/.env.variant-<v>`), which is the only cross-platform way to set an env var in an npm script
// without adding a dependency to a repo that has none for it.
//
// WHY A SCRIPT AND NOT THREE TERMINALS: three terminals is what this replaces, and the part that actually
// matters is the shutdown — Ctrl-C here stops all three, so a comparison session cannot leave two orphaned
// vite servers holding 5202 and 5203 until somebody notices the next `--strictPort` failure.
//
// Deleted by tools/pick-node-picker-variant.mjs when a design is lifted into its own branch.
import { spawn } from 'node:child_process'
import { existsSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const REPO = resolve(dirname(fileURLToPath(import.meta.url)), '..')
const CWD = join(REPO, 'demo', 'frontend')

/** The design roster. Ports match the `--port` flags in demo/frontend/package.json — one place each. */
const VARIANTS = [
  { id: 'a', port: 5201, name: 'A — Lijst' },
  { id: 'b', port: 5202, name: 'B — Belastingkaarten' },
  { id: 'c', port: 5203, name: 'C — Schema' },
]

const asked = process.argv.slice(2).map((a) => a.toLowerCase())
const picked = asked.length ? VARIANTS.filter((v) => asked.includes(v.id)) : VARIANTS
if (!picked.length) {
  console.error(`unknown design(s): ${asked.join(', ')} — expected some of ${VARIANTS.map((v) => v.id).join(', ')}`)
  process.exit(2)
}
if (!existsSync(join(CWD, 'package.json'))) {
  console.error(`cannot find ${join(CWD, 'package.json')} — run this from a checkout of the repo`)
  process.exit(2)
}

// npm is a .cmd shim on Windows, which spawn() will not resolve without the extension.
const NPM = process.platform === 'win32' ? 'npm.cmd' : 'npm'

const children = []
let stopping = false

/** Stop every child once, then leave with the first non-zero code we saw. */
function stopAll(code) {
  if (stopping) return
  stopping = true
  for (const c of children) {
    // The vite processes are in this process's group; SIGTERM is enough on posix, and on Windows
    // child.kill() maps to TerminateProcess, which is what Ctrl-C in a terminal would have done anyway.
    try { c.kill() } catch { /* already gone */ }
  }
  // Give them a beat to release their ports before the next `--strictPort` run asks for them.
  setTimeout(() => process.exit(code), 300)
}

for (const v of picked) {
  const child = spawn(NPM, ['run', `dev:variant-${v.id}`], { cwd: CWD, stdio: ['ignore', 'pipe', 'pipe'], shell: false })
  children.push(child)

  const tag = `[${v.id}]`
  const relay = (stream, sink) => {
    let rest = ''
    stream.setEncoding('utf8')
    stream.on('data', (chunk) => {
      const lines = (rest + chunk).split(/\r?\n/)
      rest = lines.pop() ?? ''
      for (const line of lines) sink.write(`${tag} ${line}\n`)
    })
  }
  relay(child.stdout, process.stdout)
  relay(child.stderr, process.stderr)

  child.on('exit', (code) => {
    if (!stopping) {
      console.error(`${tag} design ${v.name} exited with code ${code}`)
      stopAll(code ?? 1)
    }
  })
}

console.log('')
console.log('GridNode pop-up designs (issue #151) — one dev server per design:')
for (const v of picked) console.log(`  ${v.name.padEnd(24)} http://localhost:${v.port}/`)
console.log('')
console.log('Each URL also takes ?nodepicker=a|b|c to override its own design without restarting.')
console.log('The engine has to be running separately (demo/backend: gradlew :runCatalogServer).')
console.log('Ctrl-C stops all of them.')
console.log('')

for (const sig of ['SIGINT', 'SIGTERM']) process.on(sig, () => stopAll(0))
