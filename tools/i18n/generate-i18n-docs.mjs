// A-19-B — regenerate both mirrors of the UI-string table from the master.
//
//   usage:  node tools/i18n/generate-i18n-docs.mjs            rewrite both mirrors
//           node tools/i18n/generate-i18n-docs.mjs --check     exit 1 if either has drifted
//
// Master  : frontend/src/lib/i18n/labels.ts
// Mirror  : frontend/src/lib/i18n/TRANSLATIONS.md               (whole file is generated)
// Worksheet: lux2-vault/Working now/Worksheets/Worksheet - UI terms NL-EN.md   (ONLY the table is generated —
//            everything above the `| # | Key | ... |` header line is Auke's prose and is copied
//            through byte for byte; the generator never touches it)
//
// Deterministic: same `labels.ts` in, same bytes out. That is what lets CI regenerate and fail on
// `git diff --exit-code`. Exit 0 = in sync / written. Exit 1 = drift (--check). Exit 2 = setup problem.

import {
  parseLabels, renderTable, renderWorksheetTable, readScreens, readText, writeText, detectEol, exists,
  LABELS_PATH, MIRROR_PATH, WORKSHEET_PATH, GENERATOR, IMPORTER, TABLE_HEAD, WS_TABLE_HEAD,
  SCREEN_UNKNOWN,
} from './labels-lib.mjs'

const args = process.argv.slice(2)
const check = args.includes('--check')
// For a session working under the `frontend/**` write fence of `.claude/settings.json`: regenerate
// the vault sheet only, and leave the mirror alone. CI never passes this — it must see both.
const skipFrontend = args.includes('--skip-frontend')

// The mirror's prose, reproduced byte for byte as A-16 hand-wrote it in PR #42.
//
// FENCED, 25 Jul 2026: `.claude/settings.json` (Auke's own commit cf7bb81) denies Edit/Write on
// `frontend/**`, so this unit could not change a single byte of the mirror. The deliverable asked
// for a header that NAMES THIS GENERATOR — the two commented lines below are that header, and
// switching them on is the whole of the follow-up commit once Auke lifts the fence. Until then the
// prose stays exactly as committed, which is what keeps CI's regenerate-and-diff green rather than
// red for a reason that has nothing to do with the strings.
const MIRROR_PROSE = [
  (rows) => `# UI strings — Dutch and English, all ${rows.length} rows`,
  '',
  // --- once frontend/** is writable again, these three lines replace the three below --------------
  // `GENERATED FILE — do not edit by hand. Written by \`${GENERATOR}\` from the master \`${LABELS_PATH}\`;`,
  // `CI regenerates it and fails on \`git diff --exit-code\`. Edit \`${WORKSHEET_PATH}\``,
  // `in the vault instead and let a session run \`${IMPORTER}\`.`,
  'Generated from `frontend/src/lib/i18n/labels.ts` (A-16 · make the interface bilingual).',
  'It is the review sheet for the English column: the Dutch is frozen, so mark only the EN cells you',
  'want changed and the change lands in `labels.ts` at the same key.',
  '',
  'Reading the table:',
  '',
  '- **`␣`** marks a leading or trailing SPACE that the string really has — those rows are glued to a',
  '  value at runtime (`Page ␣` + `3/7`), so the space must survive translation.',
  '- `{n}`, `{id}`, `{start}` … are placeholders the code fills in; they must appear in the English too.',
  '- Units (kW, kWh, MWh, kWp), function names (`f_setMapOverlay`) and endpoints (`/results`) are not',
  '  translated on purpose.',
  '',
]

function renderMirror(rows) {
  return MIRROR_PROSE.map((l) => (typeof l === 'function' ? l(rows) : l)).concat(renderTable(rows))
}

/**
 * The worksheet keeps its prose; only the table below the header line is replaced.
 *
 * Either header line marks where the prose ends: the four-column one a sheet written before A-48
 * still carries, or the five-column one written since. Without accepting both, the first run after
 * A-48 would throw on the very sheet it is meant to widen.
 */
function renderWorksheet(existing, rows, screens) {
  const lines = existing.split(/\r?\n/)
  let head = lines.findIndex((l) => l.trim() === WS_TABLE_HEAD)
  if (head < 0) head = lines.findIndex((l) => l.trim() === TABLE_HEAD)
  if (head < 0) {
    throw new Error(
      `${WORKSHEET_PATH}: neither "${WS_TABLE_HEAD}" nor "${TABLE_HEAD}" — cannot tell prose from table`,
    )
  }
  return lines.slice(0, head).concat(renderWorksheetTable(rows, screens))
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

if (skipFrontend) {
  console.log(`skip   ${MIRROR_PATH} — --skip-frontend (the .claude/settings.json write fence)`)
} else {
  targets.push(settle(MIRROR_PATH, renderMirror(rows), exists(MIRROR_PATH) ? readText(MIRROR_PATH) : master))
}

if (exists(WORKSHEET_PATH)) {
  const existing = readText(WORKSHEET_PATH)
  const screens = readScreens()
  targets.push(settle(WORKSHEET_PATH, renderWorksheet(existing, rows, screens), existing))
  // A row with no screen name is not an error — a key added since A-48 simply has not been placed
  // yet — but it must be VISIBLE, or the column quietly rots as the interface grows.
  const missing = rows.filter((r) => !screens[r.key])
  if (missing.length) {
    console.log(
      `note   ${missing.length} of ${rows.length} row(s) have no screen yet and show "${SCREEN_UNKNOWN}" ` +
      `— fill them in ${'tools/i18n/screens.json'}: ${missing.slice(0, 6).map((r) => r.key).join(', ')}` +
      `${missing.length > 6 ? ', …' : ''}`,
    )
  }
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
