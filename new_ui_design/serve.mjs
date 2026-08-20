/* ============================================================================
   new-compact — a small static file server, so the try-out page can load
   the app's REAL design tokens and REAL fonts instead of a copy of them.

   Why a server at all: a page opened straight off disk (file://) cannot load
   @font-face files in Chrome, so the two house fonts would silently fall back
   and every variant would be judged in the wrong typeface.

   Two roots:
     /       -> new-compact/                 (this folder: the page, the model, the CSS)
     /lux/   -> ./lux/                       (the token files and fonts, bundled)

   Port 5184: round 1 (design-lab) keeps 5180, round 2 (design-lab-choosing)
   keeps 5181, round 3 (design-lab-compact) keeps 5182 and the review site
   keeps 5183 — all five can be open side by side.

   Nothing here is part of the app. Start it with start.bat, or:
       node new-compact/serve.mjs
   ============================================================================ */
import { createServer } from 'node:http';
import { readFile } from 'node:fs/promises';
import { join, extname, normalize, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const HERE = dirname(fileURLToPath(import.meta.url));
/* In this bundle the token files travel WITH the page (copied out of
   frontend/src/lib/lux on main), so there is no repo above us to reach into. */
const LUX = join(HERE, 'lux');
const PORT = Number(process.env.PORT ?? 5184);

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
};

const server = createServer(async (req, res) => {
  let path = decodeURIComponent(new URL(req.url, 'http://x').pathname);
  if (path === '/') path = '/index.html';

  // /lux/... comes out of the frontend's own design-system folder, live.
  const fromLux = path.startsWith('/lux/');
  const rel = normalize(fromLux ? path.slice(5) : path.slice(1)).replace(/^(\.\.[/\\])+/, '');
  const file = join(fromLux ? LUX : HERE, rel);

  try {
    const body = await readFile(file);
    res.writeHead(200, {
      'Content-Type': MIME[extname(file).toLowerCase()] ?? 'application/octet-stream',
      'Cache-Control': 'no-store',
    });
    res.end(body);
  } catch {
    // No fall-back to anything: a wrong address must LOOK wrong. A variant file
    // that has not been written yet therefore 404s here, loudly, and the lab
    // draws an empty slot for it rather than pretending.
    res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
    res.end(`404 — not found in the design lab: ${path}\n`);
  }
});

server.on('error', (err) => {
  if (err && err.code === 'EADDRINUSE') {
    console.error(`\n  Port ${PORT} is already taken, so the new lab did not start.`);
    console.error(`  Close whatever is on ${PORT} (another copy of this window?), or run it elsewhere:`);
    console.error(`      PORT=5186 node serve.mjs      (PowerShell:  $env:PORT=5186; node serve.mjs)\n`);
  } else {
    console.error(`\n  The new lab could not start: ${err && err.message ? err.message : err}\n`);
  }
  process.exit(1);
});

server.listen(PORT, () => {
  console.log(`\n  new compact lab  ->  http://localhost:${PORT}/`);
  console.log(`  tokens+fonts served live from frontend/src/lux/`);
  console.log(`  stop with Ctrl+C\n`);
});
