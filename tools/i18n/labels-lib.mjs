// Utility functions to check translations

import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath, pathToFileURL } from 'node:url'

const HERE = path.dirname(fileURLToPath(import.meta.url))
export const REPO_ROOT = path.resolve(HERE, '..', '..')

export const LABELS_PATH = 'frontend/src/lib/i18n/labels-data.mjs'

export const abs = (rel) => path.join(REPO_ROOT, rel)

// ---------------------------------------------------------------------------------------------
// reading files, keeping the line ending the file already has (this repo checks out CRLF on
// Windows and LF on the CI runner; writing the foreign one would make `git diff` noisy locally)
// ---------------------------------------------------------------------------------------------

export function readText(relOrAbs) {
  const p = path.isAbsolute(relOrAbs) ? relOrAbs : abs(relOrAbs)
  return fs.readFileSync(p, 'utf8')
}

// ---------------------------------------------------------------------------------------------
// the master: frontend/src/lib/i18n/labels-data.mjs
// ---------------------------------------------------------------------------------------------

const BANNER_RE = /^\s*\/\/\s*-{3,}\s*(.*?)\s*-{3,}\s*$/
const LINE_COMMENT_RE = /^\s*\/\//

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
