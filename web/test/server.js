// Serves a folder, and the sound packs beside it, the way GitHub Pages does: one range of bytes per request, nothing more. Usage: node server.js <folder> <port> [delay ms]
const http = require('http'), fs = require('fs'), path = require('path');
const [, , folder, port, delay] = process.argv, packs = path.join(__dirname, '../../sounds/packs');
const types = { '.html': 'text/html', '.js': 'text/javascript', '.mjs': 'text/javascript', '.wasm': 'application/wasm', '.json': 'application/json', '.css': 'text/css', '.webp': 'image/webp', '.png': 'image/png', '.svg': 'image/svg+xml' };
http.createServer((q, r) => setTimeout(() => {
  let u = decodeURIComponent(q.url.split('?')[0]); if (u.endsWith('/')) u += 'index.html';
  const f = u.endsWith('.ssp') ? path.join(packs, path.basename(u)) : path.join(folder, path.normalize(u));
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
