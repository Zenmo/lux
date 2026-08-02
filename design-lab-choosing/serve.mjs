/* ============================================================================
   design-lab-choosing — a small static file server, so the try-out page can load
   the app's REAL design tokens and REAL fonts instead of a copy of them.

   Why a server at all: a page opened straight off disk (file://) cannot load
   @font-face files in Chrome, so the two house fonts would silently fall back
   and every mechanism would be judged in the wrong typeface.

   Two roots:
     /       -> design-lab-choosing/        (this folder: the page, the model, the CSS)
     /lux/   -> frontend/src/lux/           (the live token files and fonts)

   Port 5181, so round 1 (design-lab, port 5180) can stay open next to it.

   Nothing here is part of the app. Start it with start.bat, or:
       node design-lab-choosing/serve.mjs
   ============================================================================ */
import { createServer } from 'node:http';
import { readFile } from 'node:fs/promises';
import { join, extname, normalize, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const HERE = dirname(fileURLToPath(import.meta.url));
const LUX = join(HERE, '..', 'frontend', 'src', 'lux');
const PORT = Number(process.env.PORT ?? 5181);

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
    // No fall-back to anything: a wrong address must LOOK wrong. (The app's own
    // dev server silently serves the app instead, which is how you end up
    // judging the shipped screen by accident.) A mechanism file that has not
    // been written yet therefore 404s here, loudly, and the lab draws an empty
    // slot for it rather than pretending.
    res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
    res.end(`404 — not found in the design lab: ${path}\n`);
  }
});

// Round 1 runs on 5180 and something else may already own 5181; say so in words
// instead of dying in a stack trace.
server.on('error', (err) => {
  if (err && err.code === 'EADDRINUSE') {
    console.error(`\n  Port ${PORT} is already taken, so the choosing lab did not start.`);
    console.error(`  Close whatever is on ${PORT} (another copy of this window?), or run it elsewhere:`);
    console.error(`      PORT=5182 node serve.mjs      (PowerShell:  $env:PORT=5182; node serve.mjs)\n`);
  } else {
    console.error(`\n  The choosing lab could not start: ${err && err.message ? err.message : err}\n`);
  }
  process.exit(1);
});

server.listen(PORT, () => {
  console.log(`\n  design lab — choosing  ->  http://localhost:${PORT}/`);
  console.log(`  tokens+fonts served live from frontend/src/lux/`);
  console.log(`  stop with Ctrl+C\n`);
});
