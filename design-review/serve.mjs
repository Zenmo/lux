/* ============================================================================
   design-review — dezelfde 40-regel server als het design-lab, met vier roots,
   zodat de presentatie de ECHTE tokens, fonts en beide labs live kan laden.

     /        -> design-review/            (deze presentatie)
     /lux/    -> frontend/src/lux/         (levende tokens en fonts)
     /lab1/   -> design-lab/               (ronde 1: de look)
     /lab2/   -> design-lab-choosing/      (ronde 2: het kiezen)

   Start met start.bat, of:  node design-review/serve.mjs   (poort 5183)
   ============================================================================ */
import { createServer } from 'node:http';
import { readFile } from 'node:fs/promises';
import { join, extname, normalize, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const HERE = dirname(fileURLToPath(import.meta.url));
const ROOTS = {
  '/lux/': join(HERE, '..', 'frontend', 'src', 'lux'),
  '/lab1/': join(HERE, '..', 'design-lab'),
  '/lab2/': join(HERE, '..', 'design-lab-choosing'),
};
const PORT = Number(process.env.PORT ?? 5183);

const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.mjs': 'text/javascript; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
  '.otf': 'font/otf',
  '.woff2': 'font/woff2',
  '.txt': 'text/plain; charset=utf-8',
  '.md': 'text/plain; charset=utf-8',
};

createServer(async (req, res) => {
  let path = decodeURIComponent(new URL(req.url, 'http://x').pathname);
  if (path === '/') path = '/index.html';

  let root = HERE;
  for (const [prefix, dir] of Object.entries(ROOTS)) {
    if (path.startsWith(prefix)) {
      root = dir;
      path = '/' + path.slice(prefix.length);
      if (path === '/' || path === '') path = '/index.html';
      break;
    }
  }
  const rel = normalize(path.slice(1)).replace(/^(\.\.[/\\])+/, '');
  const file = join(root, rel);

  try {
    const body = await readFile(file);
    res.writeHead(200, {
      'Content-Type': MIME[extname(file).toLowerCase()] ?? 'application/octet-stream',
      'Cache-Control': 'no-store',
    });
    res.end(body);
  } catch {
    res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
    res.end('404 — niet gevonden: ' + path);
  }
}).listen(PORT, () => {
  console.log('design-review op http://localhost:' + PORT + '/');
});
