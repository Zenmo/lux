#!/usr/bin/env node
// ÉÉN "VEROUDERD RESULTAAT"-ONTWERP OOGSTEN — issue #140.
//
// Zelfde rol, en met opzet dezelfde vorm, als `tools/calcbar-pick.mjs` voor issue #160 (PR #164).
//
// De vergelijkingstak (FrontendUIfixes_stale-results-140) draagt vijf ontwerpen naast elkaar plus de
// picker om ertussen te wisselen. Naar main mag daar precies één van, zonder lab. Dit script maakt die
// tak: het zet het gekozen ontwerp vast, gooit de andere vier weg en haalt de picker uit App.svelte.
//
//   node tools/stalechrome-pick.mjs veil
//   node tools/stalechrome-pick.mjs veil --branch FrontendUIfixes_stale-veil   (eigen taknaam)
//   node tools/stalechrome-pick.mjs veil --no-branch                           (alleen bewerken)
//   node tools/stalechrome-pick.mjs --list                                     (wat valt er te kiezen)
//
// HOE HET ZO SAAI BLIJFT. Alles wat dit script aanraakt, is per ontwerp op ZIJN EIGEN REGEL gezet en draagt een
// merk: `// face-import: <id>` bij de imports, `// face-row: <id>` bij de registry-rijen (die over
// meerdere regels lopen — daarom telt het script daar accolades) en `stalechrome:picker` bij de twee
// regels van de picker in App.svelte. Er wordt dus niets geraden en niets herschreven wat een mens niet
// zelf in vijf minuten zou doen; het script doet het alleen zonder een regel over te slaan.
//
// WAT ER BLIJFT STAAN, en met opzet: `types.ts`, `variants.svelte.ts` (nu met één rij en een vastgezet
// `FORCED_FACE`) en `StaleChrome.svelte` — dezelfde driedeling die `components/calcbar/` na zijn keuze
// overhield: module, contract, face. ResultsPanel raakt er precies één component mee aan in plaats van vijf
// stijlblokken erin te krijgen.

import { readFileSync, writeFileSync, rmSync, existsSync } from 'node:fs'
import { execFileSync } from 'node:child_process'
import { fileURLToPath } from 'node:url'
import { dirname, join, resolve } from 'node:path'

const ROOT = resolve(dirname(fileURLToPath(import.meta.url)), '..')
const REGISTRY = join(ROOT, 'frontend/src/lib/components/output/stale/variants.svelte.ts')
const APP = join(ROOT, 'frontend/src/lib/App.svelte')
const STALE_DIR = join(ROOT, 'frontend/src/lib/components/output/stale')

const read = (p) => readFileSync(p, 'utf8')
const write = (p, s) => writeFileSync(p, s, 'utf8')
const die = (msg) => { console.error(`\n  ✗ ${msg}\n`); process.exit(1) }

// ---------------------------------------------------------------- welke ontwerpen staan er in de registry?
/** Leest de ids uit de `// face-row:`-merken, zodat de registry de enige waarheid blijft. */
function variantIds(src) {
  return [...src.matchAll(/\/\/ face-row: ([\w-]+)/g)].map((m) => m[1])
}

/** Het bestand achter één `// face-import:`-merk, zodat het script niet hoeft te raden hoe het heet. */
function importFileOf(src, id) {
  const re = new RegExp(`^import\\s+\\w+\\s+from\\s+'\\.\\/([\\w.]+\\.svelte)'.*\\/\\/ face-import: ${id}\\s*$`, 'm')
  return src.match(re)?.[1] ?? null
}

// ---------------------------------------------------------------- de twee snoeioperaties op de registry
/**
 * Gooit de importregel van één ontwerp weg — één regel, herkend aan zijn merk. `[ \t]*` en niet `\s*` vóór de
 * regelovergang: `\s` telt de regelovergang zelf mee, en dan slikt het patroon ook de lege regel die na de
 * laatste import hoort te blijven staan.
 */
function dropImport(src, id) {
  const re = new RegExp(`^import .*\\/\\/ face-import: ${id}[ \\t]*\\r?\\n`, 'm')
  if (!re.test(src)) die(`geen importregel met merk "face-import: ${id}" gevonden in ${REGISTRY}`)
  return src.replace(re, '')
}

/**
 * Gooit de registry-RIJ van één ontwerp weg. Een rij loopt over meerdere regels, dus hier wordt vanaf de
 * openende accolade geteld tot de bijbehorende sluitende — dat is robuuster dan een regel-patroon en overleeft
 * het herschikken of opnieuw uitvullen van de rijen.
 */
function dropRow(src, id) {
  const mark = src.indexOf(`// face-row: ${id}`)
  if (mark < 0) die(`geen registry-rij met merk "face-row: ${id}" gevonden in ${REGISTRY}`)
  const start = src.lastIndexOf('{', mark)
  if (start < 0) die(`kon het begin van de rij "${id}" niet vinden`)
  let depth = 0
  let end = -1
  for (let i = start; i < src.length; i++) {
    if (src[i] === '{') depth++
    else if (src[i] === '}') { depth--; if (depth === 0) { end = i; break } }
  }
  if (end < 0) die(`kon het einde van de rij "${id}" niet vinden`)
  // Tot en met de komma en de regelovergang erna, zodat er geen losse komma of lege regel achterblijft.
  let stop = end + 1
  if (src[stop] === ',') stop++
  while (stop < src.length && (src[stop] === ' ' || src[stop] === '\t')) stop++
  if (src[stop] === '\r') stop++
  if (src[stop] === '\n') stop++
  // En de inspringing vóór de rij, om dezelfde reden.
  let from = start
  while (from > 0 && (src[from - 1] === ' ' || src[from - 1] === '\t')) from--
  return src.slice(0, from) + src.slice(stop)
}

// ---------------------------------------------------------------- main
const args = process.argv.slice(2)
const registry0 = existsSync(REGISTRY) ? read(REGISTRY) : die(`${REGISTRY} bestaat niet — sta je op de goede tak?`)
const ids = variantIds(registry0)

if (args.includes('--list') || args.length === 0) {
  const forced = registry0.match(/export const FORCED_FACE: string \| null = (.+)$/m)?.[1] ?? '?'
  console.log(`\n  ontwerpen in ${'variants.svelte.ts'}: ${ids.join(', ') || '(geen)'}`)
  console.log(`  FORCED_FACE staat nu op: ${forced}`)
  console.log(`\n  gebruik: node tools/stalechrome-pick.mjs <id> [--branch <naam>] [--no-branch]\n`)
  process.exit(args.includes('--list') ? 0 : 1)
}

const pick = args[0]
if (!ids.includes(pick)) die(`"${pick}" is geen ontwerp. Er is te kiezen uit: ${ids.join(', ')}`)

const noBranch = args.includes('--no-branch')
const branchIdx = args.indexOf('--branch')
const branch = branchIdx >= 0 ? args[branchIdx + 1] : `FrontendUIfixes_stale-${pick}`
if (branchIdx >= 0 && !branch) die('--branch zonder naam')

// 1. de tak. Eerst, zodat een mislukte checkout niets bewerkts achterlaat.
if (!noBranch) {
  const dirty = execFileSync('git', ['status', '--porcelain'], { cwd: ROOT, encoding: 'utf8' }).trim()
  if (dirty) die(`de werkmap is niet schoon — commit of stash eerst:\n\n${dirty}\n`)
  execFileSync('git', ['checkout', '-b', branch], { cwd: ROOT, stdio: 'inherit' })
}

// 2. de registry: de vier andere ontwerpen eruit, het gekozen ontwerp vastgezet.
let registry = registry0
const dropped = ids.filter((id) => id !== pick)
const removedFiles = []
for (const id of dropped) {
  const file = importFileOf(registry, id)
  if (file) removedFiles.push(file)
  registry = dropRow(registry, id)
  registry = dropImport(registry, id)
}
const forcedRe = /export const FORCED_FACE: string \| null = .*$/m
if (!forcedRe.test(registry)) die('kon FORCED_FACE niet vinden in de registry')
registry = registry.replace(forcedRe, `export const FORCED_FACE: string | null = '${pick}'`)
write(REGISTRY, registry)

// 3. de bestanden van de weggegooide ontwerpen, plus de picker zelf.
for (const file of removedFiles) rmSync(join(STALE_DIR, file), { force: true })
rmSync(join(STALE_DIR, 'StaleChromePicker.svelte'), { force: true })

// 4. de twee regels van de picker in App.svelte.
const app = read(APP)
const appOut = app.split('\n').filter((l) => !l.includes('stalechrome:picker')).join('\n')
if (appOut === app) die('geen regel met merk "stalechrome:picker" gevonden in App.svelte')
write(APP, appOut)

// 5. en dit script — het hoort bij het harnas, niet bij het ontwerp.
rmSync(fileURLToPath(import.meta.url), { force: true })

console.log(`\n  ✓ ontwerp "${pick}" vastgezet${noBranch ? '' : ` op tak ${branch}`}`)
console.log(`    weg: ${dropped.join(', ')} (${removedFiles.length} componenten + de picker + dit script)`)
console.log(`    blijft: variants.svelte.ts (één rij), StaleChrome.svelte, ${removedFiles.length ? importFileOf(registry, pick) ?? '' : ''}`)
console.log(`\n  controleer met:  npm run check --workspace frontend`)
console.log(`  en commit dan de tak.\n`)
