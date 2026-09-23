// Shared library for the UI-string loop (unit A-19-B, option B of
// `lux-vault/Plans/Research - UI text management (NL-EN).md` §3).
//
// One master, one generated mirror:
//   frontend/src/lib/i18n/labels-data.mjs          THE MASTER (one row per label, nl + en)
//   lux-vault/Plans/Worksheet - UI terms NL-EN.md  generated table body, Auke's editing surface
//
// A second mirror, `frontend/src/lib/i18n/TRANSLATIONS.md`, was dropped on 31 Aug 2026 — it re-rendered
// the master for readers who can read the master.
//
// The master is plain ESM with JSDoc types, so it is READ BY IMPORTING IT and inspecting the exported
// `LABELS` object: no TypeScript toolchain, no `npm install`, no row parsing. Quote style, line
// wrapping and escape sequences are the JavaScript engine's problem, not this file's. The only thing
// still read from the source text is trivia an import cannot carry: each row's line number and the
// `//` section banner above it.
//
// SECTION HEADERS (they decide what the generated tables look like, so they are stated, not implied):
//   * a dash-delimited banner  // --- Title ---------  , or
//   * a ONE-LINE  // Title  comment.
// A comment block of two or more plain `//` lines is prose about the section above it and is ignored.
// `/** ... */` doc comments are per-row notes and are ignored as well.
//
// Encoding of a cell in a markdown table (both directions, lossless):
//   leading/trailing SPACE -> `␣` (one per space)   a GFM table cell cannot carry edge whitespace
//   newline                -> `⏎`                    a GFM table cell cannot carry a line break
//   pipe                   -> `\|`                   a bare pipe would split the cell
// No row uses the last two today; they exist so a future row cannot corrupt the sheet silently.

import fs from 'node:fs'
import path from 'node:path'
import crypto from 'node:crypto'
import { fileURLToPath, pathToFileURL } from 'node:url'

const HERE = path.dirname(fileURLToPath(import.meta.url))
export const REPO_ROOT = path.resolve(HERE, '..', '..')

export const LABELS_PATH = 'frontend/src/lib/i18n/labels-data.mjs'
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
// the master: frontend/src/lib/i18n/labels-data.mjs
// ---------------------------------------------------------------------------------------------

const BANNER_RE = /^\s*\/\/\s*-{3,}\s*(.*?)\s*-{3,}\s*$/
const LINE_COMMENT_RE = /^\s*\/\//

/** Write a value back as a JS string literal, in the double-quoted style the master uses. */
export function quote(value) {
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

/** The absolute path of the master, from a repo-relative or absolute one. */
const masterAbs = (relOrAbs) => (path.isAbsolute(relOrAbs) ? relOrAbs : abs(relOrAbs))

/**
 * Import the master and return its exported `LABELS` object plus its keys in source order.
 *
 * This is a real `import()`: the engine has already turned the source into values, and all we do is
 * check the shape. Nothing here knows what a "row" looks like, which is the point.
 */
async function loadLabels(relOrAbs) {
  let mod
  try {
    mod = await import(pathToFileURL(masterAbs(relOrAbs)).href)
  } catch (e) {
    throw new Error(`${relOrAbs}: cannot import the master — ${e.message}`)
  }
  const labels = mod.LABELS ?? mod.default?.LABELS
  if (!labels || typeof labels !== 'object') {
    throw new Error(`${relOrAbs}: does not export a LABELS object`)
  }
  const keys = Object.keys(labels)
  if (keys.length === 0) throw new Error(`${relOrAbs}: LABELS is empty — the table shape changed`)
  for (const key of keys) {
    const row = labels[key]
    if (!row || typeof row.nl !== 'string' || typeof row.en !== 'string') {
      throw new Error(`${relOrAbs}: row "${key}" is not { nl: string, en: string }`)
    }
  }
  return { labels, keys }
}

/** The source offset at which each key is declared, in the order the keys are given. */
function locateKeys(text, keys, label) {
  const positions = new Map()
  let cursor = 0
  for (const key of keys) {
    const esc = key.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
    const re = new RegExp(`(["'])${esc}\\1\\s*:`, 'g')
    re.lastIndex = cursor
    const m = re.exec(text)
    if (!m) throw new Error(`${label}: cannot locate row "${key}" in the source`)
    positions.set(key, m.index)
    cursor = m.index + m[0].length
  }
  return positions
}

/** The active `//` section at every line (0-based line index -> section title). */
function sectionsByLine(lines) {
  const byLine = new Array(lines.length).fill('')
  let section = ''
  let i = 0
  while (i < lines.length) {
    if (LINE_COMMENT_RE.test(lines[i])) {
      let j = i
      while (j < lines.length && LINE_COMMENT_RE.test(lines[j])) j++
      const run = lines.slice(i, j)
      const banner = BANNER_RE.exec(run[0])
      if (banner && banner[1]) {
        section = banner[1]
      } else if (run.length === 1) {
        const title = run[0].replace(/^\s*\/\/\s?/, '').trimEnd()
        if (title) section = title
      }
      for (let k = i; k < j; k++) byLine[k] = section
      i = j
      continue
    }
    byLine[i] = section
    i++
  }
  return byLine
}

/** 0-based character offsets at which each line starts. */
function lineStarts(text) {
  const starts = [0]
  for (let i = 0; i < text.length; i++) if (text[i] === '\n') starts.push(i + 1)
  return starts
}

/** 1-based line number of a character offset, via binary search over `starts`. */
function lineAt(pos, starts) {
  let lo = 0
  let hi = starts.length - 1
  while (lo < hi) {
    const mid = (lo + hi + 1) >> 1
    if (starts[mid] <= pos) lo = mid
    else hi = mid - 1
  }
  return lo + 1
}

/**
 * Parse the master into rows, in source order.
 *
 * Values come from importing the module and reading `LABELS`; only `line` and `section` come from the
 * source text, because a comment and a position are not things a module export can carry.
 *
 * @returns {Promise<{rows: {key:string,nl:string,en:string,section:string,line:number}[]}>}
 */
export async function parseLabels(relOrAbs = LABELS_PATH) {
  const { labels, keys } = await loadLabels(relOrAbs)
  const text = readText(relOrAbs)
  const positions = locateKeys(text, keys, relOrAbs)
  const sectionAt = sectionsByLine(text.split(/\r?\n/))
  const starts = lineStarts(text)
  const rows = keys.map((key) => {
    const line = lineAt(positions.get(key), starts)
    return { key, nl: labels[key].nl, en: labels[key].en, section: sectionAt[line - 1] ?? '', line }
  })
  return { rows }
}

/**
 * Replace the `en:` value of the named keys in the master source, touching nothing else.
 *
 * The row layout is not assumed: the key is located, its `nl:` literal is skipped AS A LITERAL, and
 * the `en:` literal that follows is swapped out. Comments and the formatter's wrapping survive.
 */
export function rewriteEnglish(text, changes) {
  const edits = []
  for (const [key, value] of Object.entries(changes)) {
    const esc = key.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
    const keyRe = new RegExp(`(["'])${esc}\\1\\s*:`, 'g')
    const keyMatch = keyRe.exec(text)
    if (!keyMatch) continue
    const nlRe = /\bnl\s*:\s*(['"])((?:\\.|(?!\1)[\s\S])*)\1/g
    nlRe.lastIndex = keyRe.lastIndex
    if (!nlRe.exec(text)) continue
    const enRe = /\ben\s*:\s*(['"])((?:\\.|(?!\1)[\s\S])*)\1/g
    enRe.lastIndex = nlRe.lastIndex
    const enMatch = enRe.exec(text)
    if (!enMatch) continue
    const start = enMatch.index + enMatch[0].indexOf(enMatch[1])
    edits.push({ start, end: start + 2 + enMatch[2].length, text: quote(value) })
  }
  edits.sort((a, b) => b.start - a.start)
  let out = text
  for (const e of edits) out = out.slice(0, e.start) + e.text + out.slice(e.end)
  return { text: out, applied: edits.length }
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
  const digest = sha256(rows.map((r) => `${r.key}\x00${r.nl}`).join('\x01'))
  return { rowCount: rows.length, digest, rows: map }
}

export function readFreeze() {
  return JSON.parse(readText(FREEZE_PATH))
}
