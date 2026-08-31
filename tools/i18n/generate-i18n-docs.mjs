// A-19-B — regenerate the vault worksheet's table from the master.
//
//   usage:  node tools/i18n/generate-i18n-docs.mjs            rewrite the worksheet table
//           node tools/i18n/generate-i18n-docs.mjs --check     exit 1 if it has drifted
//
// Master   : frontend/src/lib/i18n/labels.ts
// Worksheet: lux-vault/Plans/Worksheet - UI terms NL-EN.md      (ONLY the table is generated —
//            everything above the `| # | Key | ... |` header line is Auke's prose and is copied
//            through byte for byte; the generator never touches it)
//
// The frontend mirror `frontend/src/lib/i18n/TRANSLATIONS.md` was dropped on 31 Aug 2026. It was a
// second rendering of `labels.ts`, which already reads as one line per label with both languages on
// it, and nothing but this generator ever touched it. With it went `--skip-frontend`, which only
// existed for the `frontend/**` write fence that `.claude/settings.json` no longer has.
//
// Deterministic: same `labels.ts` in, same bytes out. That is what lets CI regenerate and fail on
// `git diff --exit-code`. Exit 0 = in sync / written. Exit 1 = drift (--check). Exit 2 = setup problem.

import {
  parseLabels, renderTable, readText, writeText, detectEol, exists,
  LABELS_PATH, WORKSHEET_PATH, GENERATOR, TABLE_HEAD,
} from './labels-lib.mjs'

const args = process.argv.slice(2)
const check = args.includes('--check')

/** The worksheet keeps its prose; only the table below the header line is replaced. */
function renderWorksheet(existing, rows) {
  const lines = existing.split(/\r?\n/)
  const head = lines.findIndex((l) => l.trim() === TABLE_HEAD)
  if (head < 0) {
    throw new Error(`${WORKSHEET_PATH}: no "${TABLE_HEAD}" line — cannot tell prose from table`)
  }
  return lines.slice(0, head).concat(renderTable(rows))
}

function settle(rel, lines, eolSource) {
  const eol = detectEol(eolSource)
  const next = lines.join(eol) + eol
  const current = exists(rel) ? readText(rel) : null
  return { rel, next, current, changed: next !== current }
}

function report(target) {
  const cur = (target.current ?? '').split(/\r?\n/)
  const nxt = target.next.split(/\r?\n/)
  const diffs = []
  for (let i = 0; i < Math.max(cur.length, nxt.length); i++) {
    if (cur[i] !== nxt[i]) diffs.push({ line: i + 1, was: cur[i], now: nxt[i] })
  }
  console.error(`DRIFT  ${target.rel} — ${diffs.length} line(s) differ from what ${GENERATOR} produces:`)
  for (const d of diffs.slice(0, 12)) {
    console.error(`  line ${d.line}`)
    console.error(`    in the file : ${d.was === undefined ? '(no such line)' : JSON.stringify(d.was)}`)
    console.error(`    generated   : ${d.now === undefined ? '(no such line)' : JSON.stringify(d.now)}`)
  }
  if (diffs.length > 12) console.error(`  … and ${diffs.length - 12} more`)
}

let master
try {
  master = readText(LABELS_PATH)
} catch (e) {
  console.error(`cannot read the master ${LABELS_PATH}: ${e.message}`)
  process.exit(2)
}

const { rows } = parseLabels(master)
const targets = []

if (exists(WORKSHEET_PATH)) {
  const existing = readText(WORKSHEET_PATH)
  targets.push(settle(WORKSHEET_PATH, renderWorksheet(existing, rows), existing))
} else {
  console.log(`skip   ${WORKSHEET_PATH} — not on this branch (the vault sheet lives on main)`)
}

const drifted = targets.filter((t) => t.changed)

if (check) {
  for (const t of targets) {
    if (t.changed) report(t)
    else console.log(`ok     ${t.rel} — matches ${GENERATOR} (${rows.length} rows)`)
  }
  if (drifted.length) {
    console.error(`\n${drifted.length} of ${targets.length} generated file(s) drifted from ${LABELS_PATH}.`)
    console.error(`Fix: run \`node ${GENERATOR}\` and commit the result.`)
    process.exit(1)
  }
  console.log(`\n${targets.length} generated file(s) in sync with ${LABELS_PATH} — ${rows.length} rows.`)
  process.exit(0)
}

for (const t of targets) {
  if (t.changed) {
    writeText(t.rel, t.next)
    console.log(`wrote  ${t.rel} (${rows.length} rows)`)
  } else {
    console.log(`ok     ${t.rel} — already up to date (${rows.length} rows)`)
  }
}
