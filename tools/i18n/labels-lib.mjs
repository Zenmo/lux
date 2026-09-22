// Shared library for the UI-string loop (unit A-19-B, option B of
// `lux-vault/Plans/Research - UI text management (NL-EN).md` §3).
//
// One master, one generated mirror:
//   frontend/src/lib/i18n/labels.ts                 THE MASTER (261 rows, nl + en)
//   lux-vault/Plans/Worksheet - UI terms NL-EN.md   generated table body, Auke's editing surface
//
// A second mirror, `frontend/src/lib/i18n/TRANSLATIONS.md`, was dropped on 31 Aug 2026 — it re-rendered
// the master for readers who can read the master.
//
// The master is parsed line by line on purpose: no TypeScript toolchain, no `npm install`, so the
// generator and every check run on a bare `node` in CI in well under a second.
//
// PARSING RULES (they decide what the generated tables look like, so they are stated, not implied):
//   * A label row is  'key': { nl: <string literal>, en: <string literal> },  with either quote
//     style and standard backslash escapes. It may be on ONE line or WRAPPED over several: the
//     Prettier commit (bea25b0) wrapped 700 of the 1170 rows, and a one-line-only parser read the
//     file as empty. The row is collected by counting braces, skipping string literals whole, so a
//     `}` inside a value cannot end it early.
//   * A row whose values are not plain string literals (a template literal, a concatenation, a
//     third field) is still UNREADABLE, and since 26 Jul `parseLabels` THROWS on one instead of
//     skipping it: the silent skip cost a rebase 10 invisible rows and two false "MISSING key"
//     reports.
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
export const WORKSHEET_PATH = 'lux-vault/Plans/Worksheet - UI terms NL-EN.md'
export const FREEZE_PATH = 'tools/i18n/nl-freeze.json'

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
const KEY = String.raw`'[^']+'|"[^"]+"`
/**
 * One whole row. It may span several lines — `\s` matches the newlines, and the trailing comma the
 * formatter adds before the closing brace is optional. `d` is on so [rewriteEnglish] can find the
 * `en:` literal by offset and swap it without reflowing the row around it.
 */
const ROW_RE = new RegExp(
  String.raw`^(\s*)(${KEY}):(\s*)\{\s*nl:\s*(${STR})\s*,\s*en:\s*(${STR})\s*,?\s*\}(\s*,?\s*)$`,
  'd',
)
/** A line that OPENS a row — used to find one, and to make an unreadable row loud, not silent. */
const ROW_START_RE = new RegExp(String.raw`^\s*(${KEY}):\s*\{`)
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
  // Double by default, to match the formatter; single only where that avoids escaping.
  const useSingle = value.includes('"') && !value.includes("'")
  const q = useSingle ? "'" : '"'
  const escaped = value
    .replace(/\\/g, '\\\\')
    .replace(new RegExp(q, 'g'), '\\' + q)
    .replace(/\n/g, '\\n')
    .replace(/\r/g, '\\r')
    .replace(/\t/g, '\\t')
  return q + escaped + q
}

/**
 * The lines of one row, from the line that opens it to the one that closes its brace.
 *
 * Counts braces rather than looking for a closing line, so a `}` inside a string value cannot end
 * the row early — string literals are skipped whole. Returns null if the brace never closes.
 *
 * @returns {{text: string, end: number} | null}
 */
function rowSpan(lines, start, limit) {
  let depth = 0
  for (let i = start; i < limit; i++) {
    const line = lines[i]
    for (let j = 0; j < line.length; j++) {
      const ch = line[j]
      if (ch === "'" || ch === '"') {
        // Skip the literal, honouring backslash escapes, so its braces and quotes do not count.
        const quoteChar = ch
        j++
        while (j < line.length && line[j] !== quoteChar) j += line[j] === '\\' ? 2 : 1
      } else if (ch === '{') {
        depth++
      } else if (ch === '}') {
        depth--
        if (depth === 0) return { text: lines.slice(start, i + 1).join('\n'), end: i }
      }
    }
  }
  return null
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
    if (ROW_START_RE.test(line)) {
      const span = rowSpan(lines, i, end)
      const m = span && ROW_RE.exec(span.text)
      if (m) {
        rows.push({
          key: m[2].slice(1, -1),
          nl: unquote(m[4]),
          en: unquote(m[5]),
          section,
          line: i + 1,
        })
      } else {
        // A row this parser cannot read — a third field, a template literal, a value that is not a
        // plain string literal. Without this it would be SKIPPED IN SILENCE: the row would vanish
        // from both mirrors and from the freeze, and `check-key-parity.mjs` would report the key its
        // own table holds as MISSING. Measured on 26 Jul: main's 23-row tail had 10 such rows and
        // produced exactly that (2 keys "missing", 10 rows unfrozen), which is why this is loud.
        unreadable.push(i + 1)
      }
      i = span ? span.end + 1 : i + 1
      continue
    }
    i++
  }
  if (unreadable.length) {
    throw new Error(
      `${LABELS_PATH}: ${unreadable.length} row(s) this parser cannot read, at line(s) ` +
      `${unreadable.join(', ')}.\nA label row is "key": { nl: <string>, en: <string> }, on one line ` +
      `or wrapped over several — see the PARSING RULES at the top of tools/i18n/labels-lib.mjs. ` +
      `Both values must be plain string literals: join template literals or concatenations into ` +
      `one literal (it may be as long as it likes) and re-run.`,
    )
  }
  if (rows.length === 0) throw new Error(`${LABELS_PATH}: parsed 0 rows — the row shape changed`)
  return { rows, sections }
}

/**
 * Replace the `en:` value of the named keys in `labels.ts`, touching nothing else.
 *
 * The row is edited IN PLACE: only the English string literal is swapped, and the whitespace around
 * it is left exactly as it was. That matters now the file is formatted — rebuilding the row as one
 * line would unwrap every wrapped row the importer happens to touch, and the formatter would wrap it
 * again on the next run, so an English edit would arrive as a reformatting diff.
 */
export function rewriteEnglish(text, changes) {
  const eol = detectEol(text)
  const lines = text.split(/\r?\n/)
  let applied = 0
  let i = 0
  while (i < lines.length) {
    if (!ROW_START_RE.test(lines[i])) {
      i++
      continue
    }
    const span = rowSpan(lines, i, lines.length)
    const m = span && ROW_RE.exec(span.text)
    if (!m) {
      i = span ? span.end + 1 : i + 1
      continue
    }
    const key = m[2].slice(1, -1)
    if (Object.prototype.hasOwnProperty.call(changes, key)) {
      // `d` on ROW_RE gives the English literal's offset inside the row, so the swap is exact.
      const [from, to] = m.indices[5]
      const rewritten = span.text.slice(0, from) + quote(changes[key]) + span.text.slice(to)
      lines.splice(i, span.end - i + 1, ...rewritten.split('\n'))
      applied++
      i += rewritten.split('\n').length
      continue
    }
    i = span.end + 1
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

/** Read a generated table back: every data row, in sheet order. */
export function parseTable(text) {
  const lines = text.split(/\r?\n/)
  const head = lines.findIndex((l) => l.trim() === TABLE_HEAD)
  if (head < 0) throw new Error(`no "${TABLE_HEAD}" line found — is this a generated sheet?`)
  const rows = []
  for (let i = head + 2; i < lines.length; i++) {
    const line = lines[i]
    if (!line.trim().startsWith('|')) continue
    const cells = splitRow(line)
    if (cells.length < 4) continue
    const num = cells[0].trim()
    if (!/^\d+$/.test(num)) continue // section header line
    const key = cells[1].trim().replace(/^`|`$/g, '')
    rows.push({ num: Number(num), key, nl: decodeCell(cells[2]), en: decodeCell(cells[3]), line: i + 1 })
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
