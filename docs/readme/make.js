// Paints the pictures of the README. Light, fonts and drawings come from the landing page's build, which takes them from the app; screens come from
// the screenshot tests. First: site/build.py, and :app:testDebugUnitTest --tests '*.ScreenShots.*' --tests '*CertificatePagesTest*'.
// usage: node docs/readme/make.js [name...]   Needs Playwright.
const { chromium } = require('playwright'), http = require('http'), fs = require('fs'), path = require('path');
const root = path.resolve(__dirname, '../..'), only = process.argv.slice(2), out = path.join(__dirname, 'img'); fs.mkdirSync(out, { recursive: true });
const page = fs.readFileSync(root + '/site/page.js', 'utf8'), cut = (a, b) => page.slice(page.indexOf(a), page.indexOf(b));
const kit = cut('const root =', '// ---- The light') + cut('const VERT', '/** Rise') + cut('let serial', '// ---- The page');
const types = { html: 'text/html', js: 'text/javascript', webp: 'image/webp', png: 'image/png', woff2: 'font/woff2' };
const server = http.createServer((q, r) => {
  const u = decodeURIComponent(q.url.split('?')[0]).slice(1), f = u == 'kit.js' ? null : [__dirname, root + '/build/site', root + '/app/build/outputs/screenshots'].map(d => path.join(d, u)).find(p => fs.existsSync(p));
  r.setHeader('content-type', types[u.split('.').pop()] || 'text/plain'); if (u == 'kit.js') r.end(kit); else if (f) r.end(fs.readFileSync(f)); else { r.statusCode = 404; r.end(); }
});
server.listen(0, async () => {
  const b = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader'] });
  const p = await b.newPage({ viewport: { width: 1000, height: 900 }, deviceScaleFactor: 2 }); p.on('pageerror', e => { console.error(e); process.exitCode = 1; });
  await p.goto(`http://localhost:${server.address().port}/pictures.html${only.length ? '?only=' + only : ''}`); await p.waitForFunction(() => window.ready, null, { timeout: 90000 });
  for (const id of await p.$$eval('body>[id]', l => l.map(e => e.id))) if (!only.length || only.includes(id)) {
    const png = await p.locator('#' + id).screenshot({ omitBackground: true });
    // WebP keeps the round corners transparent, so the picture sits well on a light and on a dark page.
    const url = await p.evaluate(async d => { const i = new Image(); i.src = 'data:image/png;base64,' + d; await i.decode(); const c = document.createElement('canvas'); c.width = i.width; c.height = i.height; c.getContext('2d').drawImage(i, 0, 0); return c.toDataURL('image/webp', .9); }, png.toString('base64'));
    const data = Buffer.from(url.split(',')[1], 'base64'); fs.writeFileSync(`${out}/${id}.webp`, data); console.log(id, Math.round(data.length / 1024) + ' KB');
  }
  await b.close(); server.close();
});
