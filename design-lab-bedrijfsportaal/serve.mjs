/* ===========================================================================
   The lab's server. One node process, five listeners.

     http://localhost:5190/   the hub — every variant side by side
     http://localhost:5191/   variant 1  Werkblad
     http://localhost:5192/   variant 2  Overlay
     http://localhost:5193/   variant 3  Lade
     http://localhost:5194/   variant 4  Vergelijker

   WHY A PORT PER VARIANT and not ?v=. The issue asks for "different local host
   URLs so someone can easily compare the difference": a port is a URL you can
   put in a second browser window, drag to a second monitor, bookmark, and hand
   to a colleague without explaining a query string. The `?v=` form still works
   on every port, so one window can flip between designs too.

   WHY A SERVER AT ALL. Chrome will not load @font-face over file://, so a page
   opened off disk would silently fall back and every variant would be judged
   in the wrong typeface. The two Holon faces are the house's, and they change
   how tight a layout can be.

   No network is used or needed: no CDN, no remote font, no fetch. Stop with
   Ctrl-C.
   =========================================================================== */
import { createServer } from 'node:http'
import { readFile } from 'node:fs/promises'
import { join, extname, normalize, dirname } from 'node:path'
import { fileURLToPath } from 'node:url'
import { VARIANTS, HUB_PORT } from './variants/index.mjs'

const HERE = dirname(fileURLToPath(import.meta.url))
const BASE = Number(process.env.PORT ?? HUB_PORT)

const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.mjs': 'text/javascript; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.otf': 'font/otf',
  '.woff2': 'font/woff2',
  '.txt': 'text/plain; charset=utf-8',
  '.md': 'text/plain; charset=utf-8',
}

/** One request handler, told which variant its port stands for (null = the hub). */
function handler(variant) {
  return async (req, res) => {
    let path = decodeURIComponent(new URL(req.url, 'http://x').pathname)
    if (path === '/') path = variant ? '/variant.html' : '/hub.html'

    // The one generated file: which design this port is showing.
    if (path === '/variant-id.js') {
      const body = 'export default ' + JSON.stringify(variant ? variant.id : null) + '\n'
      res.writeHead(200, { 'Content-Type': MIME['.js'], 'Cache-Control': 'no-store' })
      return res.end(body)
    }
    // The hub needs to know the whole map; it is data, so it is served as data.
    if (path === '/variants.json') {
      res.writeHead(200, { 'Content-Type': MIME['.json'], 'Cache-Control': 'no-store' })
      return res.end(JSON.stringify({ hub: BASE, variants: VARIANTS }))
    }

    const rel = normalize(path.slice(1)).replace(/^(\.\.[/\\])+/, '')
    const file = join(HERE, rel)
    try {
      const body = await readFile(file)
      res.writeHead(200, {
        'Content-Type': MIME[extname(file).toLowerCase()] ?? 'application/octet-stream',
        'Cache-Control': 'no-store',
      })
      res.end(body)
    } catch {
      // No fall-back to anything. A wrong address must LOOK wrong, so a variant
      // file that does not exist yet 404s loudly instead of silently rendering
      // somebody else's design.
      res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' })
      res.end('404 - not in the design lab: ' + path + '\n')
    }
  }
}

function listen(port, variant) {
  return new Promise((resolve) => {
    const s = createServer(handler(variant))
    s.on('error', (err) => {
      if (err && err.code === 'EADDRINUSE') {
        console.error('  ! port ' + port + ' is taken — ' +
          (variant ? 'variant ' + variant.id : 'the hub') + ' did not start.')
        console.error('    Close whatever is on ' + port + ', or start the lab elsewhere:')
        console.error('        PORT=5290 node serve.mjs     (PowerShell:  $env:PORT=5290; node serve.mjs)')
      } else {
        console.error('  ! ' + port + ': ' + (err && err.message ? err.message : err))
      }
      resolve(false)
    })
    s.listen(port, () => resolve(true))
  })
}

const offset = BASE - HUB_PORT
const started = []

/* SOLO MODE. `extract.mjs` writes a bundle whose variant list holds exactly one entry, on the same
   port as the hub — there is no hub to serve when there is only one design. Without this branch the
   two listeners would fight over the port and the second would print EADDRINUSE at every start. */
const solo = VARIANTS.length === 1 && VARIANTS[0].port === HUB_PORT

if (solo) {
  if (await listen(BASE, VARIANTS[0])) started.push([VARIANTS[0].name, BASE])
} else {
  if (await listen(BASE, null)) started.push(['hub', BASE])
  for (const v of VARIANTS) {
    if (await listen(v.port + offset, v)) started.push([v.id + ' ' + v.name, v.port + offset])
  }
}

if (!started.length) process.exit(1)
console.log('')
console.log('  ' + (solo ? VARIANTS[0].name + ' — ' : '') + 'Bedrijfsportaal — ontwerpstudie')
console.log('')
for (const [what, port] of started) {
  console.log('    http://localhost:' + port + '/    ' + what)
}
console.log('')
console.log(solo ? '  Stop with Ctrl-C.'
  : '  Compare two side by side on the hub. Stop with Ctrl-C.')
console.log('')
