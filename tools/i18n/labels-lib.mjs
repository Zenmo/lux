// Shared library for the UI-string loop (unit A-19-B, option B of
// `lux2-vault/About the code/Research - UI text management (NL-EN).md` §3).
//
// One master, two generated mirrors:
//   frontend/src/lib/i18n/labels.ts                 THE MASTER (261 rows, nl + en)
//   frontend/src/lib/i18n/TRANSLATIONS.md           generated mirror, for the team, in the repo
//   lux2-vault/Working now/Worksheets/Worksheet - UI terms NL-EN.md   generated table body, Auke's editing surface
//
// The master is parsed line by line on purpose: no TypeScript toolchain, no `npm install`, so the
// generator and every check run on a bare `node` in CI in well under a second.
//
// PARSING RULES (they decide what the generated tables look like, so they are stated, not implied):
//   * A label row is one line of the form  'key': { nl: <string literal>, en: <string literal> },
//     with either quote style and standard backslash escapes. Multi-line rows are not supported,
//     and since 26 Jul `parseLabels` THROWS on one instead of skipping it: the silent skip cost a
//     rebase 10 invisible rows and two false "MISSING key" reports. A long value stays on one long
//     line; that is the file's own style (several rows are already 300+ characters).
//   * A SECTION HEADER is either  // --- Title ---------   (dash-delimited banner), or a
//     ONE-LINE  // Title  comment. A comment block of two or more plain `//` lines is prose about
//     the section above it and is ignored. `/** ... */` doc comments are per-row notes and are
//     ignored as well.
//
// Encoding of a cell in a markdown table (both directions, lossless):
//   leading/trailing SPACE -> `␣` (one per space)   a GFM table cell cannot carry edge whitespace
//   newline                -> `⏎`                    a GFM table cell cannot carry a line break
//   pipe                   -> `\|`                   a bare pipe would split the cell
// No row uses the last two today; they exist so a future row cannot corrupt the sheet silently.

import fs from 'node:fs'
import path from 'node:path'
import crypto from 'node:crypto'
import { fileURLToPath } from 'node:url'

const HERE = path.dirname(fileURLToPath(import.meta.url))
export const REPO_ROOT = path.resolve(HERE, '..', '..')

export const LABELS_PATH = 'frontend/src/lib/i18n/labels.ts'
export const MIRROR_PATH = 'frontend/src/lib/i18n/TRANSLATIONS.md'
export const WORKSHEET_PATH = 'lux2-vault/Working now/Worksheets/Worksheet - UI terms NL-EN.md'
export const FREEZE_PATH = 'tools/i18n/nl-freeze.json'
// key -> which screen the string appears on. Rescued from the reading sheet that A-48 retired;
// see the note at WS_TABLE_HEAD below. Not derivable from `labels.ts`: two rows in one section
// can sit on different screens (`results.header.modeGroup` is Results panel, `results.mode.energy`
// is Chart registry), so it is data, not a rule.
export const SCREENS_PATH = 'tools/i18n/screens.json'

export const GENERATOR = 'tools/i18n/generate-i18n-docs.mjs'
export const IMPORTER = 'tools/i18n/import-worksheet.mjs'
export const FREEZER = 'tools/i18n/freeze-nl.mjs'

export const SPACE_MARK = '␣'
export const NEWLINE_MARK = '⏎'

export const abs = (rel) => path.join(REPO_ROOT, rel)

// ---------------------------------------------------------------------------------------------
// reading files, keeping the line ending the file already has (this repo checks out CRLF on
// Windows and LF on the CI runner; writing the foreign one would make `git diff` noisy locally)
// ---------------------------------------------------------------------------------------------

export function readText(relOrAbs) {
  const p = path.isAbsolute(relOrAbs) ? relOrAbs : abs(relOrAbs)
  return fs.readFileSync(p, 'utf8')
}

export function detectEol(text, fallback = '\n') {
  if (!text) return fallback
  return text.includes('\r\n') ? '\r\n' : '\n'
}

export function writeText(relOrAbs, text) {
  const p = path.isAbsolute(relOrAbs) ? relOrAbs : abs(relOrAbs)
  fs.writeFileSync(p, text, 'utf8')
}

export const exists = (relOrAbs) =>
  fs.existsSync(path.isAbsolute(relOrAbs) ? relOrAbs : abs(relOrAbs))

// ---------------------------------------------------------------------------------------------
// the master: frontend/src/lib/i18n/labels.ts
// ---------------------------------------------------------------------------------------------

const STR = String.raw`'(?:[^'\\]|\\.)*'|"(?:[^"\\]|\\.)*"`
const ROW_RE = new RegExp(
  String.raw`^(\s*)('[^']+'):(\s*)\{\s*nl:\s*(${STR})\s*,\s*en:\s*(${STR})\s*\}(\s*,?\s*)$`,
)
/** Any line that opens a `'key': …` entry — used to make an unreadable row loud, not silent. */
const KEYED_LINE_RE = /^\s*'[^']+':/
const BANNER_RE = /^\s*\/\/\s*-{3,}\s*(.*?)\s*-{3,}\s*$/
const LINE_COMMENT_RE = /^\s*\/\//
const START_RE = /^export const LABELS\s*=\s*\{/
const END_RE = /^\}\s*as const satisfies/

/** Turn a JS string literal (either quote style) into its value. */
export function unquote(literal) {
  const body = literal.slice(1, -1)
  return body.replace(/\\(u\{[0-9a-fA-F]+\}|u[0-9a-fA-F]{4}|x[0-9a-fA-F]{2}|.)/g, (_, esc) => {
    if (esc[0] === 'u' || esc[0] === 'x') return String.fromCodePoint(parseInt(esc.replace(/[ux{}]/g, ''), 16))
    switch (esc) {
      case 'n': return '\n'
      case 'r': return '\r'
      case 't': return '\t'
      case 'b': return '\b'
      case 'f': return '\f'
      case 'v': return '\v'
      case '0': return '\0'
      default: return esc
    }
  })
}

/** Write a value back as a JS string literal, matching the style `labels.ts` already uses. */
export function quote(value) {
  const useDouble = value.includes("'") && !value.includes('"')
  const q = useDouble ? '"' : "'"
  const escaped = value
    .replace(/\\/g, '\\\\')
    .replace(new RegExp(q, 'g'), '\\' + q)
    .replace(/\n/g, '\\n')
    .replace(/\r/g, '\\r')
    .replace(/\t/g, '\\t')
  return q + escaped + q
}

/**
 * Parse the master.
 * @returns {{rows: {key:string,nl:string,en:string,section:string,line:number}[], sections: string[]}}
 */
export function parseLabels(text = readText(LABELS_PATH)) {
  const lines = text.split(/\r?\n/)
  const start = lines.findIndex((l) => START_RE.test(l))
  if (start < 0) throw new Error(`${LABELS_PATH}: no "export const LABELS = {" found`)
  const end = lines.findIndex((l, i) => i > start && END_RE.test(l))
  if (end < 0) throw new Error(`${LABELS_PATH}: no "} as const satisfies" found`)

  const rows = []
  const sections = []
  const unreadable = []
  let section = ''
  let i = start + 1
  while (i < end) {
    const line = lines[i]
    if (LINE_COMMENT_RE.test(line)) {
      let j = i
      while (j < end && LINE_COMMENT_RE.test(lines[j])) j++
      const run = lines.slice(i, j)
      const banner = BANNER_RE.exec(run[0])
      if (banner && banner[1]) {
        section = banner[1]
        sections.push(section)
      } else if (run.length === 1) {
        const title = run[0].replace(/^\s*\/\/\s?/, '').trimEnd()
        if (title) {
          section = title
          sections.push(section)
        }
      }
      i = j
      continue
    }
    const m = ROW_RE.exec(line)
    if (m) {
      rows.push({
        key: m[2].slice(1, -1),
        nl: unquote(m[4]),
        en: unquote(m[5]),
        section,
        line: i + 1,
      })
    } else if (KEYED_LINE_RE.test(line)) {
      // A line that starts a row but is not one this parser can read — the multi-line shape, a
      // third field, a template literal. Without this it would be SKIPPED IN SILENCE: the row
      // would vanish from both mirrors and from the freeze, and `check-key-parity.mjs` would
      // report the key its own table holds as MISSING. Measured on 26 Jul: main's 23-row tail
      // had 10 such rows and produced exactly that (2 keys "missing", 10 rows unfrozen), which
      // is why this is loud now.
      unreadable.push(i + 1)
    }
    i++
  }
  if (unreadable.length) {
    throw new Error(
      `${LABELS_PATH}: ${unreadable.length} row(s) this parser cannot read, at line(s) ` +
      `${unreadable.join(', ')}.\nA label row must be ONE line: 'key': { nl: '…', en: '…' },  ` +
      `— see the PARSING RULES at the top of tools/i18n/labels-lib.mjs. Join the string parts ` +
      `into one literal (the value may be as long as it likes) and re-run.`,
    )
  }
  if (rows.length === 0) throw new Error(`${LABELS_PATH}: parsed 0 rows — the row shape changed`)
  return { rows, sections }
}

/** Replace the `en:` value of the named keys in `labels.ts`, touching nothing else. */
export function rewriteEnglish(text, changes) {
  const eol = detectEol(text)
  const lines = text.split(/\r?\n/)
  let applied = 0
  for (let i = 0; i < lines.length; i++) {
    const m = ROW_RE.exec(lines[i])
    if (!m) continue
    const key = m[2].slice(1, -1)
    if (!Object.prototype.hasOwnProperty.call(changes, key)) continue
    lines[i] = `${m[1]}${m[2]}:${m[3]}{ nl: ${m[4]}, en: ${quote(changes[key])} }${m[6]}`
    applied++
  }
  return { text: lines.join(eol), applied }
}

// ---------------------------------------------------------------------------------------------
// markdown cells
// ---------------------------------------------------------------------------------------------

export function encodeCell(value) {
  let s = value.replace(/\|/g, '\\|').replace(/\n/g, NEWLINE_MARK)
  const lead = /^ +/.exec(s)
  const trail = / +$/.exec(s)
  if (lead) s = SPACE_MARK.repeat(lead[0].length) + s.slice(lead[0].length)
  if (trail) s = s.slice(0, trail.index) + SPACE_MARK.repeat(trail[0].length)
  return s
}

export function decodeCell(cell) {
  let s = cell.trim()
  const lead = new RegExp(`^${SPACE_MARK}+`).exec(s)
  const trail = new RegExp(`${SPACE_MARK}+$`).exec(s)
  if (lead) s = ' '.repeat(lead[0].length) + s.slice(lead[0].length)
  if (trail) s = s.slice(0, trail.index) + ' '.repeat(trail[0].length)
  return s.replace(new RegExp(NEWLINE_MARK, 'g'), '\n').replace(/\\\|/g, '|')
}

/** Split one markdown table row into its cells, honouring `\|`. */
export function splitRow(line) {
  const body = line.trim().replace(/^\|/, '').replace(/\|$/, '')
  const cells = []
  let cur = ''
  for (let i = 0; i < body.length; i++) {
    if (body[i] === '\\' && body[i + 1] === '|') {
      cur += '\\|'
      i++
    } else if (body[i] === '|') {
      cells.push(cur)
      cur = ''
    } else {
      cur += body[i]
    }
  }
  cells.push(cur)
  return cells
}

export const TABLE_HEAD = '| # | Key | Nederlands | English |'
export const TABLE_RULE = '| --: | --- | --- | --- |'

// A-48, decided by Auke on 3 Aug 2026, option A. There used to be a second sheet in the vault,
// `Translations — all NL-EN pairs (best guess).md`, six columns wide and the only one that said
// WHICH SCREEN a row belongs to. Auke wanted to keep that column and drop the sheet — except the
// sheet he wanted dropped was the one the importer and CI read by name. So the column moved here
// instead: the worksheet is now five columns and the reading sheet is gone.
//
// The mirror in `frontend/**` stays FOUR columns on purpose. It is the team's review sheet in the
// repo; the screen names are Auke's editing aid, and widening a generated file that half a dozen
// notes quote would be churn for no reader.
export const WS_TABLE_HEAD = '| # | Key | Screen | Nederlands | English |'
export const WS_TABLE_RULE = '| --: | --- | --- | --- | --- |'

/** Shown in the Screen cell of a row that `screens.json` has no entry for. */
export const SCREEN_UNKNOWN = '—'

export function readScreens() {
  if (!exists(SCREENS_PATH)) return {}
  return JSON.parse(readText(SCREENS_PATH))
}

/** The generated table: header, rule, and one line per section header / label row. */
export function renderTable(rows) {
  const out = [TABLE_HEAD, TABLE_RULE]
  let section = null
  rows.forEach((row, i) => {
    if (row.section !== section) {
      section = row.section
      if (section) out.push(`| | **${section}** | | |`)
    }
    out.push(`| ${i + 1} | \`${row.key}\` | ${encodeCell(row.nl)} | ${encodeCell(row.en)} |`)
  })
  return out
}

/** The worksheet's table: the same rows, with the Screen column A-48 kept. */
export function renderWorksheetTable(rows, screens = readScreens()) {
  const out = [WS_TABLE_HEAD, WS_TABLE_RULE]
  let section = null
  rows.forEach((row, i) => {
    if (row.section !== section) {
      section = row.section
      if (section) out.push(`| | **${section}** | | | |`)
    }
    const screen = screens[row.key] || SCREEN_UNKNOWN
    out.push(`| ${i + 1} | \`${row.key}\` | ${screen} | ${encodeCell(row.nl)} | ${encodeCell(row.en)} |`)
  })
  return out
}

/**
 * Read a generated table back: every data row, in sheet order.
 *
 * Both shapes are accepted — the four-column mirror and the five-column worksheet — because the
 * importer must keep working on a branch where only one of the two has been regenerated yet.
 * The caller gets the same fields either way; `screen` is '' when the table has no such column.
 */
export function parseTable(text) {
  const lines = text.split(/\r?\n/)
  let head = lines.findIndex((l) => l.trim() === WS_TABLE_HEAD)
  const wide = head >= 0
  if (!wide) head = lines.findIndex((l) => l.trim() === TABLE_HEAD)
  if (head < 0) {
    throw new Error(`no "${TABLE_HEAD}" or "${WS_TABLE_HEAD}" line found — is this a generated sheet?`)
  }
  const need = wide ? 5 : 4
  const rows = []
  for (let i = head + 2; i < lines.length; i++) {
    const line = lines[i]
    if (!line.trim().startsWith('|')) continue
    const cells = splitRow(line)
    if (cells.length < need) continue
    const num = cells[0].trim()
    if (!/^\d+$/.test(num)) continue // section header line
    const key = cells[1].trim().replace(/^`|`$/g, '')
    rows.push({
      num: Number(num),
      key,
      screen: wide ? cells[2].trim() : '',
      nl: decodeCell(cells[wide ? 3 : 2]),
      en: decodeCell(cells[wide ? 4 : 3]),
      line: i + 1,
    })
  }
  return rows
}

// ---------------------------------------------------------------------------------------------
// the frozen-Dutch manifest
// ---------------------------------------------------------------------------------------------

export const sha256 = (s) => crypto.createHash('sha256').update(s, 'utf8').digest('hex')

export function buildFreeze(rows) {
  const map = {}
  for (const r of rows) map[r.key] = sha256(r.nl)
  const digest = sha256(rows.map((r) => `${r.key} ${r.nl}`).join(''))
  return { rowCount: rows.length, digest, rows: map }
}

export function readFreeze() {
  return JSON.parse(readText(FREEZE_PATH))
}
