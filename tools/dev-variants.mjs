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
// vite servers holding two ports until somebody notices the next `--strictPort` failure.
//
// WHAT IT SPAWNS, AND WHY NOT `npm run`. Two reasons, both Windows, and the second is the load-bearing one:
//   1. `npm` is `npm.cmd` there, and since the fix for CVE-2024-27980 node refuses to spawn a .cmd without
//      `shell: true` — it throws EINVAL. (Measured: node 26.7 on Windows 10.)
//   2. Turning the shell on would fix the spawn and break the shutdown. `child.kill()` would then kill
//      cmd.exe and leave the vite process it wrapped holding its port — the one thing this script exists to
//      prevent.
// So it runs vite's own entry point on THIS node instead: one process per design, directly killable, no
// shell anywhere. The FLAGS still come from the `dev:variant-*` scripts in demo/frontend/package.json, so
// those stay the single place a port or a mode is written down and this file cannot drift from them.
//
// Deleted by tools/pick-node-picker-variant.mjs when a design is lifted into its own branch.
import { spawn } from 'node:child_process'
import { existsSync, readFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const REPO = resolve(dirname(fileURLToPath(import.meta.url)), '..')
const CWD = join(REPO, 'demo', 'frontend')
const PKG = join(CWD, 'package.json')

/** The design roster. Ports and flags are READ from the npm scripts below, never repeated here. */
const NAMES = { a: 'A — Lijst', b: 'B — Belastingkaarten', c: 'C — Schema' }

if (!existsSync(PKG)) {
  console.error(`cannot find ${PKG} — run this from a checkout of the repo`)
  process.exit(2)
}

const scripts = JSON.parse(readFileSync(PKG, 'utf8')).scripts ?? {}
const VARIANTS = []
for (const [id, name] of Object.entries(NAMES)) {
  const script = scripts[`dev:variant-${id}`]
  if (!script) continue
  const args = script.trim().split(/\s+/)
  if (args.shift() !== 'vite') {
    console.error(`refusing: demo/frontend "dev:variant-${id}" is "${script}", which does not start with vite.`)
    console.error('This runner executes vite directly (see the header); teach it the new shape, or start the')
    console.error('servers one per terminal with `npm run dev:variant-<id>`.')
    process.exit(2)
  }
  const port = Number(args[args.indexOf('--port') + 1])
  VARIANTS.push({ id, name, args, port: Number.isFinite(port) ? port : null })
}
if (!VARIANTS.length) {
  console.error(`no dev:variant-* scripts in ${PKG} — has a design already been picked on this branch?`)
  process.exit(2)
}

const asked = process.argv.slice(2).map((a) => a.toLowerCase())
const picked = asked.length ? VARIANTS.filter((v) => asked.includes(v.id)) : VARIANTS
if (!picked.length) {
  console.error(`unknown design(s): ${asked.join(', ')} — expected some of ${VARIANTS.map((v) => v.id).join(', ')}`)
  process.exit(2)
}

let VITE
try {
  // Resolved FROM demo/frontend, so it finds the same vite `npm run dev` there would use, hoisted to the
  // workspace root or not. Via package.json and its own `bin` field, NOT `vite/bin/vite.js` directly: vite 8
  // ships an `exports` map that does not list the bin subpath, so resolving it straight is blocked, while
  // `./package.json` is exported precisely so a tool can ask the package where its things are.
  const req = createRequire(PKG)
  const manifest = req.resolve('vite/package.json')
  const bin = JSON.parse(readFileSync(manifest, 'utf8')).bin
  VITE = resolve(dirname(manifest), typeof bin === 'string' ? bin : bin.vite)
} catch {
  console.error('cannot resolve vite — run `npm install --include=dev` in the repo root first')
  process.exit(2)
}

const children = []
let stopping = false

/** Stop every child once, then leave with the first non-zero code we saw. */
function stopAll(code) {
  if (stopping) return
  stopping = true
  for (const c of children) {
    try { c.kill() } catch { /* already gone */ }
  }
  // Give them a beat to release their ports before the next `--strictPort` run asks for them.
  setTimeout(() => process.exit(code), 300)
}

for (const v of picked) {
  const child = spawn(process.execPath, [VITE, ...v.args], { cwd: CWD, stdio: ['ignore', 'pipe', 'pipe'] })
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

  child.on('error', (err) => {
    console.error(`${tag} could not start design ${v.name}: ${err.message}`)
    stopAll(1)
  })
  child.on('exit', (code) => {
    if (!stopping) {
      console.error(`${tag} design ${v.name} exited with code ${code}`)
      stopAll(code ?? 1)
    }
  })
}

console.log('')
console.log('GridNode pop-up designs (issue #151) — one dev server per design:')
for (const v of picked) console.log(`  ${v.name.padEnd(24)} http://localhost:${v.port ?? '?'}/`)
console.log('')
console.log('Each URL also takes ?nodepicker=a|b|c to override its own design without restarting.')
console.log('The engine has to be running separately (demo/backend: gradlew :runCatalogServer).')
console.log('Ctrl-C stops all of them.')
console.log('')

for (const sig of ['SIGINT', 'SIGTERM']) process.on(sig, () => stopAll(0))
