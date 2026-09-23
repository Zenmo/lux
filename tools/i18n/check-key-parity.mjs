// A-19-B — key parity between the UI-string table and the code that reads it.
//
//   usage:  node tools/i18n/check-key-parity.mjs [--src frontend/src]
//
// Two directions, both red:
//   MISSING  a key handed to `t('…')` / `tf('…')` that `labels-data.mjs` does not have  -> the UI would
//            render `undefined` (TypeScript catches the literal calls; this catches them without a
//            toolchain, in under a second, and it is the check CI can afford to run on every push)
//   ORPHAN   a key in `labels-data.mjs` that appears nowhere under frontend/src    -> a dead row that
//            still costs Auke a line to review on the worksheet
//
// The tree had 12 orphans when this check was written (measured on 53a4278) and 36 when the unit was
// rebased onto main (measured on 545a518, 26 Jul: the taste round of that day removed two screens and
// hardcoded one button label). They are listed in `tools/i18n/known-orphans.json`, grouped by reason,
// so the debt is frozen at 36 and visible, and a THIRTY-SEVENTH turns CI red. This unit is fenced out
// of `frontend/**` and could fix none of them.
//
// The ORPHAN direction deliberately looks for the key as a QUOTED STRING anywhere in the source, not
// only inside a `t(...)` call: 130 of the 238 rows are reached indirectly, through a `labelKey:` /
// `noteKey:` field on a definition object (`t(def.labelKey)`), and a check that only understood
// `t('literal')` would call every one of them dead.
//
// Exit 0 = both directions clean. Exit 1 = at least one problem. Exit 2 = setup problem.

import fs from 'node:fs'
import path from 'node:path'
import { parseLabels, abs, LABELS_PATH } from './labels-lib.mjs'

const args = process.argv.slice(2)
const srcRel = args.includes('--src') ? args[args.indexOf('--src') + 1] : 'frontend/src'
const SRC = abs(srcRel)
const EXT = new Set(['.svelte', '.ts', '.js', '.mjs'])
const SKIP_DIRS = new Set(['node_modules', 'dist', 'build', '.svelte-kit'])

if (!fs.existsSync(SRC)) {
  console.error(`no source tree at ${srcRel}`)
  process.exit(2)
}

function walk(dir, out = []) {
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    if (e.isDirectory()) {
      if (!SKIP_DIRS.has(e.name)) walk(path.join(dir, e.name), out)
    } else if (EXT.has(path.extname(e.name))) {
      out.push(path.join(dir, e.name))
    }
  }
  return out
}

const { rows } = await parseLabels()
const known = new Set(rows.map((r) => r.key))

// A key handed to t()/tf() DIRECTLY: `t('common.year')`.
const CALL_RE = /\btf?\(\s*(['"])([^'"]+)\1/g
// A key handed to it through an EXPRESSION: `t(on ? 'common.on' : 'company.off')`, `t(x ?? 'a.b')`.
// CALL_RE only sees a quote immediately after the bracket, so a key chosen inside the argument was
// invisible here — and `company.off` was deleted as unused while Checkbox.svelte had been calling it
// that way all along, which threw on every checkbox in the app. This reads the call's own bracket span
// and takes every key-shaped literal out of it.
const CALL_OPEN_RE = /\btf?\(/g
const LITERAL_RE = /(['"`])([A-Za-z][\w.]*\.[\w.]+)\1/g

/** The source between a `t(` and its matching `)`, or '' when the brackets do not close. */
function callBody(text, openIndex) {
  let depth = 0
  for (let i = openIndex; i < text.length && i < openIndex + 4000; i++) {
    const ch = text[i]
    if (ch === '(') depth++
    else if (ch === ')') { if (--depth === 0) return text.slice(openIndex + 1, i) }
  }
  return ''
}

const files = walk(SRC)
const masterAbs = abs(LABELS_PATH)
const called = new Map() // key -> "file:line"
const mentioned = new Set()

for (const file of files) {
  const text = fs.readFileSync(file, 'utf8')
  const isMaster = path.resolve(file) === path.resolve(masterAbs)
  const lineOf = (idx) => text.slice(0, idx).split('\n').length

  if (!isMaster) {
    const where = (idx) => `${path.relative(abs('.'), file).replace(/\\/g, '/')}:${lineOf(idx)}`
    for (const m of text.matchAll(CALL_RE)) {
      if (!called.has(m[2])) called.set(m[2], where(m.index))
    }
    for (const open of text.matchAll(CALL_OPEN_RE)) {
      const body = callBody(text, open.index + open[0].length - 1)
      for (const lit of body.matchAll(LITERAL_RE)) {
        if (!called.has(lit[2])) called.set(lit[2], where(open.index))
      }
    }
    for (const m of text.matchAll(LITERAL_RE)) mentioned.add(m[2])
  }
}

const ORPHANS_PATH = 'tools/i18n/known-orphans.json'

/**
 * The allow-list, read from `groups: [{ reason, keys }]`. A key can only be frozen inside a group,
 * so it cannot be frozen without a written reason — the 26 Jul rebase had to freeze 24 more, and a
 * flat list of 36 bare strings would have said nothing about why any of them is dead. A stray flat
 * `keys` array (the shape before that rebase) is still read, so an older file does not silently
 * become an empty allow-list.
 */
function readAllowed() {
  if (!fs.existsSync(abs(ORPHANS_PATH))) return new Set()
  const json = JSON.parse(fs.readFileSync(abs(ORPHANS_PATH), 'utf8'))
  const out = new Set(Array.isArray(json.keys) ? json.keys : [])
  for (const g of json.groups ?? []) {
    if (!g.reason || !String(g.reason).trim()) {
      console.error(`${ORPHANS_PATH}: a group has no reason — every frozen orphan needs one`)
      process.exit(2)
    }
    for (const k of g.keys ?? []) out.add(k)
  }
  return out
}
const allowed = readAllowed()

const missing = [...called.entries()].filter(([key]) => !known.has(key))
const orphans = rows.filter((r) => !mentioned.has(r.key))
const newOrphans = orphans.filter((r) => !allowed.has(r.key))
const stale = [...allowed].filter((k) => !orphans.some((r) => r.key === k))

console.log(`scanned ${files.length} file(s) under ${srcRel}`)
console.log(`table   ${rows.length} keys in ${LABELS_PATH}`)
console.log(`calls   ${called.size} distinct literal t()/tf() keys`)
console.log(`orphans ${orphans.length} (${allowed.size} known, listed in ${ORPHANS_PATH})`)

for (const key of stale) {
  console.log(`WARN    \`${key}\` is listed in ${ORPHANS_PATH} but IS used now — delete its line there`)
}

if (missing.length) {
  console.error('')
  console.error(`MISSING — ${missing.length} key(s) are read by the code but are not in ${LABELS_PATH}:`)
  for (const [key, where] of missing) console.error(`  \`${key}\`  ${where}`)
}
if (newOrphans.length) {
  console.error('')
  console.error(`ORPHAN — ${newOrphans.length} NEW key(s) are in ${LABELS_PATH} but appear nowhere under ${srcRel}:`)
  for (const r of newOrphans) console.error(`  \`${r.key}\`  (${LABELS_PATH}:${r.line})  "${r.nl}"`)
}

if (missing.length || newOrphans.length) {
  console.error('')
  console.error('Fix the code or the table, then re-run. A row nobody reads is a row Auke reviews for nothing.')
  console.error(`(If a new orphan is deliberate, it belongs in ${ORPHANS_PATH} with a reason, in the same commit.)`)
  process.exit(1)
}

console.log(`ok      every t()/tf() key exists; ${rows.length - orphans.length} of ${rows.length} table keys are used, ${orphans.length} known-dead`)
process.exit(0)
