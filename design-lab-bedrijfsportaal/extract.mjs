/* ===========================================================================
   extract.mjs — lift ONE variant out of the lab as a self-contained bundle.

       node extract.mjs v2
       node extract.mjs v2 --out ../chosen_design
       node extract.mjs v2 --branch FrontendUIfixes_143_overlay

   WHY THIS EXISTS. From the issue: "make it also such that I can easily
   replicate a single variant into a new branch, so I can merge that branch
   into the main." Handing someone a multi-variant lab and telling them to
   delete three of them is not that. This writes a folder that contains the
   chosen design AND NOTHING ELSE — no other variant's code, no hub, no
   comparison machinery — runnable on its own port with `start.bat`, in the
   same shape as the `new_ui_design/` bundle the previous round shipped.

   It writes files and prints the git commands. It NEVER runs git itself:
   which branch this lands on, and when, is the reader's call.
   =========================================================================== */
import { mkdir, readFile, writeFile, cp, rm } from 'node:fs/promises'
import { existsSync } from 'node:fs'
import { join, dirname, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import { VARIANTS } from './variants/index.mjs'

const HERE = dirname(fileURLToPath(import.meta.url))

const argv = process.argv.slice(2)
const id = argv.find((a) => !a.startsWith('--'))
const flag = (name) => {
  const i = argv.indexOf('--' + name)
  return i >= 0 ? argv[i + 1] : null
}

const v = VARIANTS.find((x) => x.id === id || x.file === id)
if (!v) {
  console.error('\n  Which variant? Pass one of:\n')
  for (const x of VARIANTS) console.error('      node extract.mjs ' + x.id + '      ' + x.name)
  console.error('')
  process.exit(1)
}

const out = resolve(HERE, flag('out') || join('..', 'bedrijfsportaal_' + v.file))
const branch = flag('branch') || 'FrontendUIfixes_143_' + v.file.replace(/^v\d+-/, '')

if (existsSync(out)) {
  if (!argv.includes('--force')) {
    console.error('\n  ' + out + ' already exists.')
    console.error('  Pass --force to overwrite it, or --out <dir> to write somewhere else.\n')
    process.exit(1)
  }
  await rm(out, { recursive: true, force: true })
}

/* ── copy the parts this variant actually uses ───────────────────────────── */
await mkdir(out, { recursive: true })
for (const dir of ['lab', 'lux', 'assets']) await cp(join(HERE, dir), join(out, dir), { recursive: true })
await mkdir(join(out, 'variants'), { recursive: true })
for (const ext of ['.js', '.css']) {
  await cp(join(HERE, 'variants', v.file + ext), join(out, 'variants', v.file + ext))
}
await cp(join(HERE, 'lab.css'), join(out, 'lab.css'))
await cp(join(HERE, 'variant.html'), join(out, 'index.html'))
await cp(join(HERE, 'INVENTORY.md'), join(out, 'INVENTORY.md'))
await cp(join(HERE, 'NUMBERS.md'), join(out, 'NUMBERS.md'))

/* variants/index.mjs, cut down to this one variant on one port. */
await writeFile(join(out, 'variants', 'index.mjs'),
  '/* Cut out of the multi-variant lab by extract.mjs. One variant, one port. */\n' +
  'export const VARIANTS = ' + JSON.stringify([{ ...v, port: 5195 }], null, 2) + '\n' +
  'export const HUB_PORT = 5195\n')

/* A single-port server. The lab\'s own server minus the hub and the other listeners. */
const serve = (await readFile(join(HERE, 'serve.mjs'), 'utf8'))
  .replace(/^\/\*[\s\S]*?\*\/\n/, '/* ============================================================================\n' +
    '   ' + v.name + ' — a small static server, so the page can load the app\'s REAL\n' +
    '   design tokens and REAL fonts instead of a fallback typeface.\n' +
    '   Serves on http://localhost:5195/. Start it with start.bat, or:  node serve.mjs\n' +
    '   Nothing here is part of the app: no build, no dev server, no engine, no network.\n' +
    '   ============================================================================ */\n')
  .replace("if (path === '/') path = variant ? '/variant.html' : '/hub.html'", "if (path === '/') path = '/index.html'")
  .replace(/console\.log\('\\n {2}Bedrijfsportaal.*\n/, "console.log('\\n  " + v.name + " — bedrijfsportaal\\n')\n")
  .replace(/console\.log\('\\n {2}Compare two side by side on the hub[^\n]*\n/,
    "console.log('\\n  Stop with Ctrl-C.\\n')\n")
await writeFile(join(out, 'serve.mjs'), serve)

await writeFile(join(out, 'start.bat'),
  '@echo off\r\n' +
  'REM ' + v.name + ' — double-click this file. Serves on http://localhost:5195/ and opens it.\r\n' +
  'REM Close this window to stop.\r\n' +
  'title LUX - bedrijfsportaal - ' + v.name + '\r\n' +
  'cd /d "%~dp0"\r\n' +
  'where node >nul 2>nul\r\n' +
  'if errorlevel 1 (\r\n' +
  '  echo.\r\n' +
  '  echo   Node.js was not found on the PATH, so the page cannot be served.\r\n' +
  '  echo   Check with:  node -v\r\n' +
  '  echo.\r\n' +
  '  pause\r\n' +
  '  exit /b 1\r\n' +
  ')\r\n' +
  'start "" http://localhost:5195/\r\n' +
  'node serve.mjs\r\n' +
  'pause\r\n')

/* The bundle\'s own front page. */
const meta = [
  '# ' + v.name + ' — het bedrijfsportaal, één ontwerp',
  '',
  'Dit is variant **' + v.id + '** uit de ontwerpstudie van issue #143, losgetrokken uit de lab-map',
  'zodat er niets anders in staat: geen andere variant, geen hub, geen vergelijkmachinerie.',
  '',
  '> ' + v.tagline[0],
  '',
  '> *' + v.tagline[1] + '*',
  '',
  '## Draaien',
  '',
  'Dubbelklik `start.bat`, of:',
  '',
  '```',
  'node serve.mjs',
  '```',
  '',
  'Het draait op <http://localhost:5195/>. Een kleine server is nodig omdat Chrome geen',
  '`@font-face`-bestanden over `file://` laadt: zonder server zie je het ontwerp in de verkeerde',
  'letter, en dat is precies wat je niet wilt beoordelen.',
  '',
  'Diepe links: `?theme=dark`, `?lang=en`, `?bare=1` (zonder de labbalk), `?notes=1` (met de',
  'ontwerpnotities open).',
  '',
  '## Wat hier echt is en wat niet',
  '',
  '| | |',
  '|---|---|',
  '| echt | de 43 bedieningen — id\'s, groepen, bereiken, labels, en welke wél en niet werken. Uit `backend/UIService/.../catalog/CompanyCatalog.java`, die ze van het AnyLogic-scherm nam |',
  '| echt | de grafiekregistratie en haar drie modi, uit `frontend/src/lib/results.ts` |',
  '| echt | de kleuren en de fonts: `lux/` is een kopie van `frontend/src/lib/lux` |',
  '| stand-in | **elk getal**. Het bedrijf, de capaciteiten, het wagenpark en de 35 040 kwartieren komen uit een gezaaide generator in `lab/model.js`. Geen enkel getal komt uit een engine-run |',
  '',
  '`INVENTORY.md` is de checklist: alles wat het AnyLogic-origineel kon, met waar het in dit',
  'ontwerp terechtkomt. `NUMBERS.md` staat wat er gemeten is (contrast, tekstgrootte, klikdoelen).',
  '',
  '## Het ontwerpargument',
  '',
  'De kop van `variants/' + v.file + '.js` zegt waarom dit ontwerp is wat het is, en',
  '`LAB_META` onderaan hetzelfde bestand heeft `drive` (hoe je het bedient), `why[]` (de',
  'ontwerpargumenten) en `carries[]` (wat het meeneemt uit het origineel). Lees `why[]`: dat is het',
  'deel dat het waard is te bewaren als de implementatie een compromis afdwingt — kun je het',
  'mechanisme niet houden, houd dan de reden.',
  '',
  '## Naar de app brengen',
  '',
  'Niets hier is app-code. Het is een skelet: geen Svelte, geen ECharts, geen API. Wat overgaat:',
  '',
  '- de **indeling** en de **bedieningslogica** — wat waar staat, wat één klik diep is, wat samen op één scherm past;',
  '- de **regels** uit `why[]`;',
  '- de **woorden**: `lab/i18n.js` heeft NL en EN naast elkaar, klaar om rijen te worden in `frontend/src/lib/i18n/labels.ts`;',
  '- **niet** het tekenwerk in `lab/draw.js`. De app tekent met ECharts via `ChartPanel.svelte`; de SVG-rekenkunde hier is er alleen om echte vormen op het scherm te krijgen zonder buildstap.',
  '',
]
await writeFile(join(out, 'READ-ME-FIRST.md'), meta.join('\n'))

console.log('\n  ' + v.id + ' (' + v.name + ') written to:\n    ' + out + '\n')
console.log('  Run it:      cd ' + out + '  &&  node serve.mjs        -> http://localhost:5195/')
console.log('\n  Put it on its own branch (from the repo root, review the diff first):\n')
console.log('      git switch -c ' + branch)
console.log('      git add ' + (out.startsWith(resolve(HERE, '..')) ? out.slice(resolve(HERE, '..').length + 1) : out))
console.log('      git commit -m "' + v.name + ': bedrijfsportaal design (#143)"\n')
