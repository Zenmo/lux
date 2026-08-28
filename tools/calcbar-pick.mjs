#!/usr/bin/env node
// ============================================================================================
// calcbar-pick — keep ONE design of the Calculate-year module and delete the lab around it.
//
//   node tools/calcbar-pick.mjs v2            keep variant v2, delete the other faces and the lab
//   node tools/calcbar-pick.mjs v2 --dry-run  print what it would do, change nothing
//   node tools/calcbar-pick.mjs --list        the variants it can pick from
//
// WHY THIS EXISTS. Issue #160 asked for several designs to compare AND for a way to lift exactly
// one of them onto a branch that can be merged into main. Comparing wants four faces, a picker and
// a `?calcbar=` parameter in the tree; merging wants none of that — main should get one control,
// not a lab. This script is the second half: run it, commit, and the branch carries a plain module
// with a single design in it.
//
// HOW IT WORKS — line tags, not an AST. Three tags, and every line that carries one carries it at
// the END of the line:
//
//   calcbar:<id>       belongs to one face.  Kept for the id you picked, dropped for the others.
//   calcbar:lab        belongs to the lab.   Always dropped.
//   calcbar:default    names the face the module draws when nobody asked for one. Kept, with the
//                      component name and the file it imports repointed at your pick.
//
// Untagged lines are never touched, and only ONE file carries tags at all. That is a rule you can
// check by eye, which matters more here than cleverness: this script's output is what somebody
// merges into main.
//
// Adding a fifth design later: one tagged line per face per file, tag at the end of the line. A
// line carrying two faces, or a face spread over two lines, is the one thing that would break this.
// ============================================================================================
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const DIR = path.join(ROOT, 'frontend', 'src', 'lib', 'components', 'calcbar')
/** The only file that carries tags. Everything else in the module either ships or is lab. */
const TAGGED = ['CalculateBar.svelte']
/** The lab itself: deleted whole, never edited. `types.ts` is deliberately NOT in here — it is the
    contract the surviving face implements, and it is what lets this be a deletion, not a diff. */
const LAB_FILES = ['CalcBarLab.svelte', 'VariantPicker.svelte', 'variants.ts']
const TAG = /calcbar:([a-z0-9]+)/i

const args = process.argv.slice(2)
const dry = args.includes('--dry-run')
const listing = args.includes('--list')
const wanted = args.find((a) => !a.startsWith('-'))

const fail = (msg) => { console.error(msg); process.exit(1) }
const file = (f) => path.join(DIR, f)
const read = (f) => fs.readFileSync(file(f), 'utf8')
const rel = (f) => path.relative(ROOT, file(f)).split(path.sep).join('/')
const lines = (text) => text.split(/\r?\n/)

if (!fs.existsSync(DIR)) fail(`no calcbar module at ${path.relative(ROOT, DIR)}`)
if (!fs.existsSync(file('variants.ts'))) fail('no variants.ts — this branch has already been picked')

// The registry is the source of truth for which ids exist; read it the way a human would.
const variants = [...read('variants.ts').matchAll(/\{\s*id:\s*'([^']+)'\s*,\s*name:\s*'([^']+)'/g)]
  .map(([, id, name]) => ({ id, name }))
if (variants.length === 0) fail('could not read any variant out of variants.ts')

if (listing || !wanted) {
  console.log(`variants in ${path.relative(ROOT, DIR)}:`)
  for (const v of variants) console.log(`  ${v.id.padEnd(4)} ${v.name}`)
  console.log('\nusage: node tools/calcbar-pick.mjs <id> [--dry-run]')
  // Asking for the list is not an error; calling it with nothing at all is.
  process.exit(listing ? 0 : 1)
}

const keep = variants.find((v) => v.id === wanted || v.name.toLowerCase() === wanted.toLowerCase())
if (!keep) fail(`unknown variant "${wanted}" — known: ${variants.map((v) => v.id).join(', ')}`)
if (!fs.existsSync(file('CalcBarLab.svelte'))) fail('CalcBarLab.svelte is gone — nothing to pick from')

/**
 * The component a face is written in, and the file it lives in, read off its own import line in the
 * lab. Never guessed from the id: the registry says which faces exist, the lab says what they are.
 */
function faceOf(id) {
  const line = lines(read('CalcBarLab.svelte'))
    .find((l) => l.includes(`calcbar:${id}`) && l.trimStart().startsWith('import'))
  const m = line && line.match(/^\s*import\s+(\w+)\s+from\s+'\.\/([^']+)'/)
  if (!m) fail(`no import line tagged calcbar:${id} in CalcBarLab.svelte`)
  return { component: m[1], file: m[2] }
}

const kept = faceOf(keep.id)
const drop = variants.filter((v) => v.id !== keep.id)

/** The identifier the `calcbar:default` lines point at today, so the rewrite has an aim. */
const defaultImport = lines(read('CalculateBar.svelte'))
  .find((l) => l.includes('calcbar:default') && l.trimStart().startsWith('import'))
const defaultComponent = defaultImport && defaultImport.match(/^\s*import\s+(\w+)\s/)?.[1]
if (!defaultComponent) fail('no import line tagged calcbar:default in CalculateBar.svelte')

/** One pass over one file: drop the lab and the faces you did not pick, repoint the default. */
function rewrite(text) {
  const eol = text.includes('\r\n') ? '\r\n' : '\n'
  return lines(text)
    .filter((line) => {
      const tag = line.match(TAG)?.[1].toLowerCase()
      if (!tag || tag === 'default') return true
      return tag !== 'lab' && tag === keep.id
    })
    .map((line) => {
      if (!line.includes('calcbar:default')) return line
      // Two kinds of default line, both one-liners: the import (component name AND file) and the
      // call in the markup (component name only). Replaced by name; nothing else on the line moves.
      return line
        .replace(new RegExp(`\\b${defaultComponent}\\b`, 'g'), kept.component)
        .replace(/from '\.\/[^']+'/, `from './${kept.file}'`)
    })
    // Deleting whole lines leaves the gaps they sat in. Collapse a run of three or more newlines
    // back to two, so the picked file does not read as if something had been torn out of it.
    .join('\n')
    .replace(/\n{3,}/g, '\n\n')
    .split('\n')
    .join(eol)
}

const edits = TAGGED
  .map((f) => ({ f, before: read(f) }))
  .map(({ f, before }) => ({ f, before, after: rewrite(before) }))
  .filter(({ before, after }) => before !== after)
const deletions = [
  ...drop.map((v) => faceOf(v.id).file),
  ...LAB_FILES.filter((f) => fs.existsSync(file(f))),
]

console.log(`keep   ${keep.id} (${keep.name}) — ${kept.component} in ${kept.file}`)
console.log(`drop   ${drop.length ? drop.map((v) => v.id).join(', ') + ', and ' : ''}the lab`)
for (const { f } of edits) console.log(`edit   ${rel(f)}`)
for (const f of deletions) console.log(`delete ${rel(f)}`)

if (dry) { console.log('\n--dry-run: nothing written'); process.exit(0) }

for (const { f, after } of edits) fs.writeFileSync(file(f), after)
for (const f of deletions) fs.rmSync(file(f))

console.log(`
done — one design, no lab, no ?calcbar=.

Next:
  1. trim the two files that still describe a choice nobody can make any more:
       ${rel('README.md')}          (the whole comparison section)
       ${rel('CalculateBar.svelte')}  (the last paragraph of its header)
     Keep the header of ${kept.file} as it is - the design argument
     for what shipped is the part worth having in main.
  2. npm run check --workspace demo/frontend
  3. git switch -c FrontendUIfixes_calculate-year-${keep.id} && git add -A && git commit`)
