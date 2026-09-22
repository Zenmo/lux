// What does this script do?
// -> It transforms a Markdown table with translations to the format for use in JavaScript.
// -> The Markdown table is generated using generate-i18n-docs.mjs
//
//   usage:  node tools/i18n/import-worksheet.mjs                 dry run: say what would change
//           node tools/i18n/import-worksheet.mjs --write         apply the English column
//           node tools/i18n/import-worksheet.mjs --sheet <path>  read a different sheet
//           node tools/i18n/import-worksheet.mjs --labels <path> write a different master (testing)
//
// This is the only sanctioned way an Obsidian edit reaches the running app. It refuses the whole
// import when any row fails a REFUSAL check — never a half-applied sheet.
//
// The refusal list is Weblate's, the reference implementation of translation checks
// (https://docs.weblate.org/en/latest/user/checks.html), plus one that is ours alone:
//
//   REFUSE  placeholder parity        {n} {id} … must be the same set in Dutch and English
//   REFUSE  edge-space parity         a leading/trailing space (`␣`) in one column and not the other
//   REFUSE  newline parity            a line break (`⏎`) in one column and not the other
//   REFUSE  ellipsis parity           `…` in one column and not the other
//   REFUSE  double space              two spaces in a row inside a cell
//   REFUSE  NBSP                      a non-breaking space (U+00A0 / U+202F / U+2007) anywhere
//   REFUSE  frozen Dutch              the Dutch cell differs from tools/i18n/nl-freeze.json
//   REFUSE  structure                 unknown key, missing key, duplicate key, empty cell
//   WARN    English identical to Dutch (13 rows are like that on purpose — see PR #42)
//   WARN    "..." typed where the table uses a real ellipsis `…`
//
// Exit 0 = nothing to do, or applied. Exit 1 = refused. Exit 2 = setup problem.

import {
  parseLabels, parseTable, readText, writeText, rewriteEnglish, readFreeze, sha256, exists,
  LABELS_PATH, WORKSHEET_PATH, FREEZE_PATH, FREEZER, GENERATOR, IMPORTER,
} from './labels-lib.mjs'

const args = process.argv.slice(2)
const flag = (name, fallback) => {
  const i = args.indexOf(name)
  return i >= 0 && args[i + 1] ? args[i + 1] : fallback
}
const write = args.includes('--write')
const sheetPath = flag('--sheet', WORKSHEET_PATH)
const labelsPath = flag('--labels', LABELS_PATH)

if (!exists(sheetPath)) {
  if (sheetPath === WORKSHEET_PATH) {
    // The vault sheet is not on every branch (it was written after `a16/bilingual` forked).
    console.log(`skip   ${WORKSHEET_PATH} — not on this branch, nothing to import`)
    process.exit(0)
  }
  console.error(`no sheet at ${sheetPath}`)
  process.exit(2)
}
if (!exists(labelsPath)) {
  console.error(`no master at ${labelsPath}`)
  process.exit(2)
}

const masterText = readText(labelsPath)
const master = (await parseLabels(labelsPath)).rows
const byKey = new Map(master.map((r) => [r.key, r]))

let sheet
try {
  sheet = parseTable(readText(sheetPath))
} catch (e) {
  console.error(`${sheetPath}: ${e.message}`)
  process.exit(2)
}

const frozen = exists(FREEZE_PATH) ? readFreeze() : null
if (!frozen) {
  console.error(`no ${FREEZE_PATH} — the frozen-Dutch guard cannot run, so the import is refused.`)
  console.error(`Create it once with \`node ${FREEZER} --write\`.`)
  process.exit(2)
}

const PLACEHOLDER = /\{(\w+)\}/g
const NBSP = /[   ]/
const refusals = []
const warnings = []
const changes = {}

const refuse = (row, check, why) => refusals.push({ key: row.key, line: row.line, check, why })
const warn = (row, check, why) => warnings.push({ key: row.key, line: row.line, check, why })

const placeholders = (s) => [...s.matchAll(PLACEHOLDER)].map((m) => m[0]).sort().join(' ')
const edges = (s) => `${s.startsWith(' ') ? 'L' : '-'}${s.endsWith(' ') ? 'T' : '-'}`
const newlines = (s) => (s.match(/\n/g) ?? []).length

// --- structure -------------------------------------------------------------------------------

if (sheet.length !== master.length) {
  refusals.push({
    key: '(sheet)',
    line: 0,
    check: 'structure',
    why: `the sheet has ${sheet.length} rows, ${labelsPath} has ${master.length} — regenerate the sheet with \`node ${GENERATOR}\` before editing`,
  })
}

const seen = new Set()
for (const row of sheet) {
  if (seen.has(row.key)) refuse(row, 'structure', 'the same key appears twice in the sheet')
  seen.add(row.key)
  if (!byKey.has(row.key)) refuse(row, 'structure', `no such key in ${labelsPath}`)
}
for (const row of master) {
  if (!seen.has(row.key)) {
    refusals.push({ key: row.key, line: 0, check: 'structure', why: `row is missing from the sheet` })
  }
}

// --- per row ---------------------------------------------------------------------------------

for (const row of sheet) {
  const src = byKey.get(row.key)
  if (!src) continue

  if (row.nl.length === 0) refuse(row, 'structure', 'the Dutch cell is empty')
  if (row.en.length === 0) refuse(row, 'structure', 'the English cell is empty')

  // frozen Dutch — the parity claim of PR #42, guarded mechanically
  const want = frozen.rows[row.key]
  if (want === undefined) {
    refuse(row, 'frozen Dutch', `\`${row.key}\` is not in ${FREEZE_PATH}`)
  } else if (sha256(row.nl) !== want) {
    refuse(row, 'frozen Dutch', `the Dutch was edited to "${row.nl}" (master has "${src.nl}") — Dutch edits become a card on Auke's board, never a silent change`)
  }

  if (placeholders(row.nl) !== placeholders(row.en)) {
    refuse(row, 'placeholder parity', `Dutch has [${placeholders(row.nl) || 'none'}], English has [${placeholders(row.en) || 'none'}]`)
  }
  if (edges(row.nl) !== edges(row.en)) {
    refuse(row, 'edge-space parity', `Dutch edges ${edges(row.nl)}, English edges ${edges(row.en)} — the ␣ marks a space the runtime glues a value onto`)
  }
  if (newlines(row.nl) !== newlines(row.en)) {
    refuse(row, 'newline parity', `Dutch has ${newlines(row.nl)} line break(s), English has ${newlines(row.en)}`)
  }
  if (row.nl.includes('…') !== row.en.includes('…')) {
    refuse(row, 'ellipsis parity', `… is in the ${row.nl.includes('…') ? 'Dutch' : 'English'} only`)
  }
  for (const [col, value] of [['Dutch', row.nl], ['English', row.en]]) {
    if (/ {2}/.test(value)) refuse(row, 'double space', `two spaces in a row in the ${col}: "${value}"`)
    if (NBSP.test(value)) refuse(row, 'NBSP', `a non-breaking space in the ${col} — invisible, and it breaks string comparisons`)
  }

  if (row.en === row.nl) warn(row, 'en = nl', 'English is identical to Dutch (13 rows are like that on purpose: a proper name, a unit or an already-English word)')
  if (row.en.includes('...')) warn(row, 'ellipsis', 'three dots typed where the table uses a real "…"')

  if (row.en !== src.en) changes[row.key] = row.en
}

// --- verdict ---------------------------------------------------------------------------------

const changedKeys = Object.keys(changes)

console.log(`sheet  ${sheetPath} — ${sheet.length} rows`)
console.log(`master ${labelsPath} — ${master.length} rows`)
console.log(`edits  ${changedKeys.length} English cell(s) differ from the master`)

for (const w of warnings) console.log(`WARN   [${w.check}] \`${w.key}\` — ${w.why}`)

if (refusals.length) {
  console.error('')
  console.error(`REFUSED — ${refusals.length} problem(s); NOTHING was written to ${labelsPath}:`)
  for (const r of refusals) console.error(`  [${r.check}] \`${r.key}\`${r.line ? ` (sheet line ${r.line})` : ''} — ${r.why}`)
  console.error('')
  console.error('An import is all-or-nothing on purpose: a half-applied sheet is worse than none.')
  process.exit(1)
}

if (changedKeys.length === 0) {
  console.log(`ok     nothing to do — the sheet and the master already agree (${warnings.length} warning(s))`)
  process.exit(0)
}

for (const key of changedKeys) {
  console.log(`  \`${key}\``)
  console.log(`      was: ${JSON.stringify(byKey.get(key).en)}`)
  console.log(`      now: ${JSON.stringify(changes[key])}`)
}

if (!write) {
  console.log('')
  console.log(`dry run — all checks passed. Apply with \`node ${IMPORTER} --write\`, then run`)
  console.log(`\`node ${GENERATOR}\`, \`npm run check\` and \`npm run build\` before committing.`)
  process.exit(0)
}

const { text, applied } = rewriteEnglish(masterText, changes)
if (applied !== changedKeys.length) {
  console.error(`REFUSED — ${applied} of ${changedKeys.length} rows could be rewritten; nothing written.`)
  process.exit(1)
}
writeText(labelsPath, text)
console.log('')
console.log(`wrote  ${labelsPath} — ${applied} English cell(s) applied`)
console.log(`next   node ${GENERATOR} && (cd frontend && npm run check && npm run build)`)
process.exit(0)
