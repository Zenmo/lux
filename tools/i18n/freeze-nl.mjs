// A-19-B — the frozen-Dutch guard.
//
//   usage:  node tools/i18n/freeze-nl.mjs --check      exit 1 if any Dutch text changed
//           node tools/i18n/freeze-nl.mjs --write      re-freeze (only after Auke approved the change)
//
// PR #42 (A-16, the bilingual UI) claims the Dutch column is byte-identical to what shipped before
// it: 238 rows of Dutch, of which the "remake" ones are verbatim AnyLogic source text. That claim is
// worth exactly as much as the machine that protects it. This script is that machine: it stores one
// sha256 per row plus one digest over the whole column in `tools/i18n/nl-freeze.json`, and CI fails
// if a single Dutch character moved.
//
// The escape hatch is deliberate and loud: a Dutch change needs `--write`, which is a separate,
// reviewable commit that says in its message which rows were re-frozen and who approved it.
//
// Exit 0 = the Dutch column is untouched. Exit 1 = it moved. Exit 2 = setup problem.

import {
  parseLabels, buildFreeze, readFreeze, readText, writeText, detectEol, exists,
  LABELS_PATH, FREEZE_PATH, FREEZER, sha256,
} from './labels-lib.mjs'

const args = process.argv.slice(2)
const write = args.includes('--write')
const check = args.includes('--check') || !write

if (!exists(LABELS_PATH)) {
  console.error(`cannot read the master ${LABELS_PATH}`)
  process.exit(2)
}

const { rows } = await parseLabels()
const fresh = buildFreeze(rows)

const manifest = {
  what: 'sha256 of the Dutch text of every row of the UI-string table, one entry per key.',
  why: 'PR #42 claims the Dutch column is byte-identical to what shipped before it; this file is what makes that claim checkable instead of trusted.',
  master: LABELS_PATH,
  guard: `${FREEZER} --check (wired into .github/workflows/ci.yml)`,
  rewriteWith: `${FREEZER} --write — only after the Dutch change itself was approved`,
  algorithm: 'sha256 of the UTF-8 bytes of the Dutch string, hex; digest = sha256 over "<key> <nl>" of every row in table order',
  ...fresh,
}

if (write) {
  const eol = exists(FREEZE_PATH) ? detectEol(readText(FREEZE_PATH)) : detectEol(readText(LABELS_PATH))
  const before = exists(FREEZE_PATH) ? readFreeze() : null
  writeText(FREEZE_PATH, JSON.stringify(manifest, null, 2).split('\n').join(eol) + eol)
  let moved = 0
  if (before) {
    for (const r of rows) if (before.rows[r.key] !== fresh.rows[r.key]) moved++
  }
  console.log(`wrote  ${FREEZE_PATH} — ${rows.length} rows frozen${before ? `, ${moved} row(s) re-frozen` : ''}`)
  console.log(`digest ${fresh.digest}`)
  process.exit(0)
}

if (!exists(FREEZE_PATH)) {
  console.error(`no ${FREEZE_PATH} — run \`node ${FREEZER} --write\` once to create it`)
  process.exit(2)
}

const frozen = readFreeze()
const problems = []

if (frozen.rowCount !== rows.length) {
  problems.push(
    `row count: the manifest froze ${frozen.rowCount} rows, ${LABELS_PATH} now has ${rows.length}`,
  )
}
for (const r of rows) {
  const want = frozen.rows[r.key]
  if (want === undefined) {
    problems.push(`new row  \`${r.key}\` (line ${r.line}) is not in the manifest — Dutch "${r.nl}"`)
  } else if (want !== sha256(r.nl)) {
    problems.push(`CHANGED  \`${r.key}\` (line ${r.line}) — the Dutch is now "${r.nl}"`)
  }
}
for (const key of Object.keys(frozen.rows)) {
  if (!rows.some((r) => r.key === key)) problems.push(`REMOVED  \`${key}\` — frozen, but gone from ${LABELS_PATH}`)
}

if (problems.length) {
  console.error(`FROZEN DUTCH BROKEN — ${problems.length} problem(s) in ${LABELS_PATH}:`)
  for (const p of problems) console.error(`  ${p}`)
  console.error('')
  console.error('The Dutch column of the UI-string table is frozen: for the "remake" rows it is verbatim')
  console.error('AnyLogic source text, and changing it silently breaks the parity claim of PR #42.')
  console.error(`If the change is deliberate and approved, run \`node ${FREEZER} --write\` and commit it on its own.`)
  process.exit(1)
}

console.log(`ok     ${LABELS_PATH} — all ${rows.length} Dutch texts match ${FREEZE_PATH}`)
console.log(`digest ${frozen.digest}`)
process.exit(0)
