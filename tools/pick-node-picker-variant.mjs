// pick-node-picker-variant.mjs — lift ONE GridNode pop-up design out of the comparison branch (issue #151).
//
//   usage:  node tools/pick-node-picker-variant.mjs <a|b|c> [--dry-run]
//
// The comparison branch (`FrontendUIfixes_151_gridnode_downstream_list`) carries three designs, a switch, a
// query parameter, an env var, three vite mode files and a three-server dev runner. None of that belongs in
// main. This script removes all of it and leaves the chosen design as an ordinary feature:
//
//   • the two rejected components are deleted;
//   • NodePicker.svelte becomes a thin wrapper that renders the chosen design and nothing else — same props,
//     same events, same file path, so App.svelte is not touched and the diff against main stays small;
//   • variant.ts, the three .env.variant-* files, the four dev:variant* scripts, this script and
//     dev-variants.mjs are deleted;
//   • every `map.node.*` label row the surviving design does not read is dropped from the string table and
//     from the frozen-Dutch manifest — which rows those are depends on which design stayed, so it is
//     measured against the remaining source rather than listed here.
//
// The intended flow (the "replicate a single variant into a new branch" half of the issue):
//
//   git switch -c FrontendUIfixes_151_variantB FrontendUIfixes_151_gridnode_downstream_list
//   node tools/pick-node-picker-variant.mjs b
//   node tools/i18n/generate-i18n-docs.mjs
//   npm run check
//   git commit -am "GridNode downstream pop-up (design B)"
//
// It rewrites the working tree and commits nothing: `git diff` is the review, `git checkout .` is the undo.
//
// Exit 0 = done. Exit 1 = refused (see the message). Exit 2 = setup problem.
import { readFileSync, readdirSync, writeFileSync, rmSync, existsSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const REPO = resolve(dirname(fileURLToPath(import.meta.url)), '..')
const PICKER = join(REPO, 'frontend', 'src', 'lib', 'components', 'map', 'nodePicker')
const LABELS = join(REPO, 'frontend', 'src', 'lib', 'i18n', 'labels.ts')
const DEMO_PKG = join(REPO, 'demo', 'frontend', 'package.json')
const ROOT_PKG = join(REPO, 'package.json')
const LAUNCH = join(REPO, '.claude', 'launch.json')
const FREEZE = join(REPO, 'tools', 'i18n', 'nl-freeze.json')

const VARIANTS = { a: 'Lijst', b: 'Belastingkaarten', c: 'Schema' }

const args = process.argv.slice(2)
const dryRun = args.includes('--dry-run')
const pick = args.find((a) => !a.startsWith('-'))?.toLowerCase()

if (!pick || !(pick in VARIANTS)) {
  console.error('usage: node tools/pick-node-picker-variant.mjs <a|b|c> [--dry-run]')
  console.error(`       a = ${VARIANTS.a}   b = ${VARIANTS.b}   c = ${VARIANTS.c}`)
  process.exit(2)
}
if (!existsSync(PICKER)) {
  console.error(`cannot find ${PICKER} — has a design already been picked on this branch?`)
  process.exit(1)
}

const UP = pick.toUpperCase()
const planned = []

/** Queue a whole-file write; `--dry-run` prints instead of writing. */
function write(path, text) {
  planned.push({ kind: 'write', path })
  if (!dryRun) writeFileSync(path, text)
}
function remove(path) {
  if (!existsSync(path)) return
  planned.push({ kind: 'delete', path })
  if (!dryRun) rmSync(path, { force: true })
}
const read = (path) => readFileSync(path, 'utf8')

// ── 1. the dispatcher becomes a plain wrapper ────────────────────────────────────────────────────────────
// It keeps its NAME and its PATH so App.svelte does not change: one import, one mount site, one prop list,
// whichever design won. What disappears is everything that made it a switch.
const WRAPPER = `<script lang="ts">
  // The GridNode pop-up (issue #151): what hangs DIRECTLY under the clicked grid node.
  //
  // Design ${UP} — "${VARIANTS[pick]}" — chosen out of the three that ran side by side on
  // \`FrontendUIfixes_151_gridnode_downstream_list\`, and lifted out of that branch with
  // \`tools/pick-node-picker-variant.mjs ${pick}\`. This file is the seam that survived: it turns the props
  // App.svelte has into the \`Downstream\` object the design renders, and does nothing else.
  import { downstreamOf, type GeoLike, type ResultsLike } from './downstream'
  import NodePicker${UP} from './NodePicker${UP}.svelte'

  let { nodeId, geo, data = null, selectedId = null, onpick, onclose }: {
    /** The clicked grid node. */
    nodeId: string
    /** \`GET /geo\` — the topology this pop-up reads. */
    geo: GeoLike | null | undefined
    /** The bulk results payload, for capacity/peaks. null in the static snapshot. */
    data?: ResultsLike | null
    /** Which row is currently the results scope. */
    selectedId?: string | null
    onpick?: (sel: { type: 'node' | 'gc'; id: string }) => void
    onclose?: () => void
  } = $props()

  const down = $derived(downstreamOf(nodeId, geo, data))
</script>

<NodePicker${UP} {down} {selectedId} {onpick} {onclose} />
`
write(join(PICKER, 'NodePicker.svelte'), WRAPPER)

// ── 2. the rejected designs, the switch and the two dev harnesses ────────────────────────────────────────
const gone = new Set()
const dropSource = (path) => { gone.add(path); remove(path) }
for (const v of Object.keys(VARIANTS)) {
  if (v !== pick) dropSource(join(PICKER, `NodePicker${v.toUpperCase()}.svelte`))
}
dropSource(join(PICKER, 'variant.ts'))
remove(join(REPO, 'tools', 'dev-variants.mjs'))
for (const v of Object.keys(VARIANTS)) remove(join(REPO, 'demo', 'frontend', `.env.variant-${v}`))
// And itself: a branch that carries one design has nothing left to pick. Node has already read this file
// into memory, so removing it mid-run is safe on every platform.
remove(join(REPO, 'tools', 'pick-node-picker-variant.mjs'))

// ── 3. the npm scripts ───────────────────────────────────────────────────────────────────────────────────
{
  const pkg = JSON.parse(read(DEMO_PKG))
  for (const k of Object.keys(pkg.scripts)) if (/^dev:variant/.test(k)) delete pkg.scripts[k]
  write(DEMO_PKG, JSON.stringify(pkg, null, 2) + '\n')
}
{
  const pkg = JSON.parse(read(ROOT_PKG))
  delete pkg.scripts['dev:variants']
  write(ROOT_PKG, JSON.stringify(pkg, null, 2) + '\n')
}

// ── 4. the three preview entries in .claude/launch.json ──────────────────────────────────────────────────
// Not tracked by git in this repo (.claude/worktrees/ is ignored, launch.json is not), so it is edited only
// when it is actually there and it is never an error if it is not.
if (existsSync(LAUNCH)) {
  const launch = JSON.parse(read(LAUNCH))
  const before = launch.configurations.length
  launch.configurations = launch.configurations.filter((c) => !/^lux-frontend-variant-/.test(c.name ?? ''))
  if (launch.configurations.length !== before) write(LAUNCH, JSON.stringify(launch, null, 2) + '\n')
}

// ── 5. the `map.node.*` rows the surviving design does not read ──────────────────────────────────────────
// Not a fixed list. Three rows describe the comparison strip, and the rest split unevenly over the designs:
// `map.node.up` and the two fold labels are C's, `map.node.load` is A's and C's, `map.node.search` is B's.
// Which rows go therefore depends on which design stayed, and hard-coding that per variant is a table that
// would rot the first time a design gains or loses a line. So: read the tree as it will look after this run
// and drop every `map.node.*` key that no longer appears in it — the same question `check-key-parity.mjs`
// asks, asked here first so its answer is already clean.
{
  /** Every source file that will still be there afterwards, with the new wrapper standing in for the old one. */
  const survivingSource = (() => {
    const parts = [WRAPPER]
    const walk = (dir) => {
      for (const entry of readdirSync(dir, { withFileTypes: true })) {
        const p = join(dir, entry.name)
        if (entry.isDirectory()) { walk(p); continue }
        if (gone.has(p) || p === join(PICKER, 'NodePicker.svelte') || p === LABELS) continue
        if (/\.(svelte|ts|js)$/.test(p)) parts.push(read(p))
      }
    }
    walk(join(REPO, 'frontend', 'src'))
    return parts.join('\n')
  })()

  let labels = read(LABELS)
  /** Cut one row, plus the JSDoc line directly above it when there is one, so no orphan comment is left. */
  const strip = (key) => {
    const line = labels.split('\n').find((l) => l.includes(`'${key}':`))
    if (!line) return false
    const idx = labels.indexOf(line)
    const head = labels.lastIndexOf('\n', idx - 2)
    const prev = labels.slice(head + 1, idx)
    const from = /^\s*\/\*\*.*\*\/\s*$/.test(prev) ? head + 1 : idx
    labels = labels.slice(0, from) + labels.slice(idx + line.length + 1)
    return true
  }

  const keys = [...labels.matchAll(/^\s*'(map\.node\.[^']+)':/gm)].map((m) => m[1])
  // Last row first: each cut also takes the comment above it, and going bottom-up keeps every remaining
  // row's own comment where the next cut expects to find it.
  const dead = keys.filter((k) => !survivingSource.includes(`'${k}'`)).reverse()
  for (const k of dead) strip(k)
  write(LABELS, labels)

  // …and out of the frozen-Dutch manifest in the same breath. Removing rows without this would leave one
  // REMOVED finding each for `freeze-nl.mjs --check`, and the obvious fix for those (`--write`) would also
  // re-bless every OTHER row that has drifted on main — the one thing that guard exists to prevent. Dropping
  // exactly the keys this script removed keeps the manifest honest and needs no approval step.
  const frozenRaw = read(FREEZE)
  const frozen = JSON.parse(frozenRaw)
  for (const key of dead) delete frozen.rows[key]
  const eol = frozenRaw.includes('\r\n') ? '\r\n' : '\n'
  write(FREEZE, JSON.stringify(frozen, null, 2).split('\n').join(eol) + eol)
  console.log(`dropped ${dead.length} label row(s) design ${UP} does not read: ${dead.join(', ')}`)
  console.log('')
}

// ── report ───────────────────────────────────────────────────────────────────────────────────────────────
console.log(`${dryRun ? 'WOULD APPLY' : 'applied'} — design ${UP} "${VARIANTS[pick]}" is now the only one:`)
for (const p of planned) console.log(`  ${p.kind.padEnd(6)} ${p.path.slice(REPO.length + 1).replace(/\\/g, '/')}`)
console.log('')
console.log('next:')
console.log('  node tools/i18n/generate-i18n-docs.mjs   # refresh the TRANSLATIONS.md mirror')
console.log('  node tools/i18n/check-key-parity.mjs')
console.log('  npm run check')
console.log('  # and drop the "Comparing the three GridNode pop-up designs" section from README.md by hand')
console.log('')
console.log('nl-freeze.json is already updated — do NOT run `freeze-nl.mjs --write`: it would also re-bless')
console.log('the rows that drifted on main, which is exactly what that guard is there to catch.')
