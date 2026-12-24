// Serves the page, the sound packs beside it and the tests under test/, the way GitHub Pages does: one range of bytes per request, texts
// packed, nothing more. Only the tests' own scripts say that they may run beside a page that shares memory: WebKit asks for that before it lets them into a worker.
// Usage: node server.js <folder> <port> [delay ms]. A GET of /off and /on takes the packs away and brings them back; after /hold?<pattern> only half
// of whatever matches arrives until /go, and nothing at all of a range. After /line?<bytes in a millisecond> all packs together come as slowly as that. What is posted to /inject runs in the page before anything of its own. APART=1 sends what lets a page share memory between its threads.
const http = require('http'), fs = require('fs'), path = require('path'), zlib = require('zlib');
const BESIDE = { 'cross-origin-embedder-policy': 'require-corp', 'cross-origin-resource-policy': 'same-origin' }, APART = process.env.APART ? { 'cross-origin-opener-policy': 'same-origin', 'cross-origin-embedder-policy': 'require-corp' } : {};
const [, , folder, port, delay] = process.argv, packs = path.join(__dirname, '../../sounds/packs'); let off = false, held = null, holds = null, first = '';
/** The packs that are on a slow line, a little of each by turns. */
const line = []; let pace = 0, due = 0;
const send = () => {
  for (const now = Date.now(); line.length && due <= now;) { const x = line.shift(), b = x.bytes.subarray(x.at, x.at += 4096); if (x.r.destroyed) continue; x.r.write(b); due = Math.max(due, now - 20) + b.length / pace; if (x.at < x.bytes.length) line.push(x); else x.r.end(); }
  if (line.length) setTimeout(send, 4);
};
const types = { '.html': 'text/html', '.js': 'text/javascript', '.mjs': 'text/javascript', '.wasm': 'application/wasm', '.json': 'application/json', '.css': 'text/css', '.webp': 'image/webp', '.png': 'image/png', '.svg': 'image/svg+xml', '.webmanifest': 'application/manifest+json' };
http.createServer((q, r) => setTimeout(() => {
  let u = decodeURIComponent(q.url.split('?')[0]); if (u.endsWith('/')) u += 'index.html';
  if (u === '/line') { pace = +q.url.split('?')[1] || 0; r.writeHead(204); return r.end(); }
  if (u === '/off' || u === '/on') { off = u === '/off'; r.writeHead(204); return r.end(); }
  if (u === '/hold' || u === '/go') { const go = held ?? []; held = u === '/hold' ? [] : null; holds = new RegExp(decodeURIComponent(q.url.split('?')[1] ?? '')); go.forEach(f => f()); r.writeHead(204); return r.end(); }
  if (u === '/inject') { first = ''; q.on('data', d => { first += d; }).on('end', () => { r.writeHead(204); r.end(); }); return; }
  if (off && u.endsWith('.ssp')) return q.socket.destroy();
  const f = u.endsWith('.ssp') ? path.join(packs, path.basename(u)) : u.startsWith('/test/') ? path.join(__dirname, path.basename(u)) : path.join(folder, path.normalize(u));
  fs.stat(f, (e, s) => {
    if (e || !s.isFile()) { r.writeHead(404); return r.end(); }
    const h = { 'content-type': types[path.extname(f)] || 'application/octet-stream', 'accept-ranges': 'bytes', 'cache-control': 'max-age=600', ...APART, ...(/^\/test\/.*js$/.test(u) ? BESIDE : {}) };
    const m = /^bytes=(\d+)-(\d*)$/.exec(q.headers.range || '');
    if (/^text|json/.test(h['content-type']) && !m) {
      let text = fs.readFileSync(f, 'utf8'); if (first && u.endsWith('.html')) text = text.replace('<script', () => `<script>${first}</script><script`);
      const packed = /gzip/.test(q.headers['accept-encoding']); r.writeHead(200, { ...h, vary: 'accept-encoding', ...(packed ? { 'content-encoding': 'gzip' } : {}) }); return r.end(packed ? zlib.gzipSync(text) : text);
    }
    if (!m) {
      const half = held && holds.test(u) ? s.size >> 1 : 0, rest = () => fs.createReadStream(f, { start: half }).pipe(r); r.writeHead(200, { ...h, 'content-length': s.size });
      if (half) fs.createReadStream(f, { end: half - 1 }).on('end', () => { if (held) held.push(rest); else rest(); }).pipe(r, { end: false }); else rest(); return;
    }
    const a = +m[1], z = Math.min(m[2] ? +m[2] : s.size - 1, s.size - 1);
    if (a > z) { r.writeHead(416, { 'content-range': `bytes */${s.size}` }); return r.end(); }
    const answer = () => {
      r.writeHead(206, { ...h, 'content-length': z - a + 1, 'content-range': `bytes ${a}-${z}/${s.size}` }); if (!pace || !u.endsWith('.ssp')) return fs.createReadStream(f, { start: a, end: z }).pipe(r);
      const bytes = Buffer.alloc(z - a + 1), n = fs.openSync(f); fs.readSync(n, bytes, 0, bytes.length, a); fs.closeSync(n); line.push({ r, bytes, at: 0 }); if (line.length === 1) send();
    };
    if (held && holds.test(u)) held.push(answer); else answer();
  });
}, +delay || 0)).listen(+port, '127.0.0.1');
