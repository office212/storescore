// Serves the page, the sound packs beside it and the tests under test/, the way GitHub Pages does: one range of bytes per request, nothing more.
// Usage: node server.js <folder> <port> [delay ms]. A GET of /off and /on takes the packs away and brings them back.
const http = require('http'), fs = require('fs'), path = require('path');
const [, , folder, port, delay] = process.argv, packs = path.join(__dirname, '../../sounds/packs'); let off = false;
const types = { '.html': 'text/html', '.js': 'text/javascript', '.mjs': 'text/javascript', '.wasm': 'application/wasm', '.json': 'application/json', '.css': 'text/css', '.webp': 'image/webp', '.png': 'image/png', '.svg': 'image/svg+xml', '.webmanifest': 'application/manifest+json' };
http.createServer((q, r) => setTimeout(() => {
  let u = decodeURIComponent(q.url.split('?')[0]); if (u.endsWith('/')) u += 'index.html';
  if (u === '/off' || u === '/on') { off = u === '/off'; r.writeHead(204); return r.end(); }
  if (off && u.endsWith('.ssp')) return q.socket.destroy();
  const f = u.endsWith('.ssp') ? path.join(packs, path.basename(u)) : u.startsWith('/test/') ? path.join(__dirname, path.basename(u)) : path.join(folder, path.normalize(u));
  fs.stat(f, (e, s) => {
    if (e || !s.isFile()) { r.writeHead(404); return r.end(); }
    const h = { 'content-type': types[path.extname(f)] || 'application/octet-stream', 'accept-ranges': 'bytes', 'cache-control': 'max-age=600' };
    const m = /^bytes=(\d+)-(\d*)$/.exec(q.headers.range || '');
    if (!m) { r.writeHead(200, { ...h, 'content-length': s.size }); return fs.createReadStream(f).pipe(r); }
    const a = +m[1], z = Math.min(m[2] ? +m[2] : s.size - 1, s.size - 1);
    if (a > z) { r.writeHead(416, { 'content-range': `bytes */${s.size}` }); return r.end(); }
    r.writeHead(206, { ...h, 'content-length': z - a + 1, 'content-range': `bytes ${a}-${z}/${s.size}` }); fs.createReadStream(f, { start: a, end: z }).pipe(r);
  });
}, +delay || 0)).listen(+port, '127.0.0.1');
