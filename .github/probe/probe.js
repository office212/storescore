const http = require('http'), fs = require('fs'), { launch } = require('../../web/test/browser.js'), wait = ms => new Promise(f => setTimeout(f, ms));
(async () => {
  const port = 9900 + process.pid % 90, s = http.createServer((q, r) => { if (q.method === 'POST') { r.writeHead(204); return r.end(); } r.writeHead(200, { 'content-type': 'text/html' }); r.end(fs.readFileSync(__dirname + '/index.html')); }).listen(port, '127.0.0.1');
  const b = await launch(true); try { const p = await b.newPage(); await p.goto(`http://127.0.0.1:${port}/`); await wait(800); console.log((await p.evaluate(() => run())).join('\n')); } catch (e) { console.log(e.message); } finally { await b.close(); s.close(); process.exit(0); }
})();
