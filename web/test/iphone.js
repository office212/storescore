// The iPhone that Apple's tools imitate on a Mac, used the way a person would: with the mouse in its window. Safari's own driver lifts the finger at another
// place than where it put it down. For Safari that is no touch, and without one it lets no sound out. IPHONE names the device. It gives as much of
// Playwright's way of speaking as journey.js and changes.js use.
const { execFileSync } = require('child_process'), http = require('http'), fs = require('fs'), os = require('os'), path = require('path'), wait = ms => new Promise(f => setTimeout(f, ms));
const simctl = (...a) => execFileSync('xcrun', ['simctl', ...a], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] });
// Says where the simulator's window is, or clicks at a place on the Mac's screen.
const HAND = `import CoreGraphics
import Foundation
let a = CommandLine.arguments
if a.count == 1 {
  let all = CGWindowListCopyWindowInfo([.optionOnScreenOnly, .excludeDesktopElements], kCGNullWindowID) as! [[String: Any]]
  for w in all where w[kCGWindowOwnerName as String] as? String == "Simulator" { let b = w[kCGWindowBounds as String] as! [String: Double]; print(b["X"]!, b["Y"]!, b["Width"]!, b["Height"]!) }
} else {
  let p = CGPoint(x: Double(a[1])!, y: Double(a[2])!)
  for (t, ms) in [(CGEventType.mouseMoved, 80), (.leftMouseDown, 80), (.leftMouseUp, 30)] { CGEvent(mouseEventSource: nil, mouseType: t, mouseCursorPosition: p, mouseButton: .left)!.post(tap: .cghidEventTap); usleep(UInt32(ms * 1000)) }
}`;
// Every page asks our side what it shall do, and answers. What it says and what goes wrong in it comes along.
const TALK = home => `window.said = []; for (const k of ['log', 'info', 'warn', 'error']) { const old = console[k]; console[k] = (...a) => { said.push([k === 'warn' ? 'warning' : k, a.map(String).join(' ')]); old.apply(console, a); }; }
addEventListener('error', e => said.push(['pageerror', e.message + '\\n' + (e.error?.stack ?? '')])); addEventListener('unhandledrejection', e => said.push(['pageerror', String(e.reason?.stack ?? e.reason)]));
(async () => { const me = Math.random(); for (;;) try {
  const r = await fetch('${home}/next?' + me); if (r.status === 410) return; const text = await r.text(); if (!text) continue; const { n, code } = JSON.parse(text);
  const out = await Promise.resolve().then(() => (0, eval)(code)).then(ok => ({ ok: ok ?? null }), e => ({ bad: String(e?.stack ?? e) })); await fetch('${home}/answer?' + me, { method: 'POST', body: JSON.stringify({ n, ...out, said: said.splice(0) }) });
} catch (e) { await new Promise(f => setTimeout(f, 300)); } })();`;
const BLANK = home => `<!doctype html><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover"><script>${TALK(home)}
window.touched = null; addEventListener('touchstart', e => { touched = [e.touches[0].clientX, e.touches[0].clientY]; });</script><body style="margin:0;height:100vh;background:#abc">`;

exports.launch = async () => {
  const id = process.env.IPHONE, box = fs.mkdtempSync(path.join(os.tmpdir(), 'iphone-')), hand = path.join(box, 'hand'); fs.writeFileSync(hand + '.swift', HAND); execFileSync('swiftc', ['-O', '-o', hand, hand + '.swift'], { stdio: 'inherit' });
  let page = null, job = null, asking = null, count = 0; const seen = new Set();
  const give = () => { if (job && !job.given && asking) { job.given = true; asking.end(JSON.stringify({ n: job.n, code: job.code })); asking = null; } };
  const server = http.createServer((q, r) => {
    r.setHeader('access-control-allow-origin', '*'); r.setHeader('cache-control', 'no-store'); const who = q.url.split('?')[1];
    if (q.url === '/') { r.setHeader('content-type', 'text/html'); return r.end(BLANK(home)); }
    if (who && !seen.has(who)) { seen.add(who); page = who; asking = null; }
    if (who !== page) { r.writeHead(410); return r.end(); }
    if (q.url.startsWith('/next')) { asking = r; const t = setTimeout(() => { if (asking === r) { asking = null; r.end(); } }, 8000); r.on('close', () => { clearTimeout(t); if (asking === r) asking = null; }); return give(); }
    let body = ''; q.on('data', d => { body += d; }).on('end', () => { r.end(); const a = JSON.parse(body); if (a.n !== job?.n) return; const j = job; job = null; j.ok(a); });
  });
  await new Promise(ok => server.listen(0, '127.0.0.1', ok)); const home = `http://127.0.0.1:${server.address().port}`;
  const ears = { console: [], pageerror: [], download: [] };
  const evaluate = async (f, arg, ms = 180000) => {
    const code = typeof f === 'function' ? `(${f})(${JSON.stringify(arg ?? null)})` : f; let t;
    const r = await new Promise((ok, bad) => { job = { n: ++count, code, ok }; t = setTimeout(() => { job = null; bad(new Error('page.evaluate: the page does not answer')); }, ms); give(); }); clearTimeout(t);
    for (const [k, text] of r.said) if (k === 'pageerror') ears.pageerror.forEach(e => e({ message: text })); else ears.console.forEach(e => e({ type: () => k, text: () => text }));
    if (r.bad) throw new Error('page.evaluate: ' + r.bad); return r.ok;
  };
  /** Another page takes the place of this one. */
  const go = async (url, first) => {
    const old = page; for (let n = 1; ; n++) {
      // A slow Mac needs so long to start Safari that the first try may fail.
      try { if (first) simctl('openurl', id, url); else await evaluate(`setTimeout(() => { location.href = ${JSON.stringify(url)}; }, 50); 0`); } catch (e) { console.log(e.message.split('\n').slice(0, 2).join(' ')); }
      for (const t = Date.now(); page === old && Date.now() - t < 40000;) await wait(100); if (page !== old) return; if (n === 5) throw new Error('page.goto: nothing opens ' + url);
    }
  };
  // Where is the page on the Mac's screen? Two touches tell.
  await go(home + '/', true); await wait(2000);
  const windows = execFileSync(hand, { encoding: 'utf8' }).trim().split('\n').map(l => l.split(' ').map(Number)).sort((a, b) => b[2] * b[3] - a[2] * a[3]), [X, Y, W, H] = windows[0]; console.log('the window', X, Y, W, H);
  const touch = async (x, y) => { for (let n = 1; n < 8; n++) { await evaluate('touched = null'); execFileSync(hand, [String(x), String(y)]); await wait(700); const r = await evaluate('touched'); if (r) return r; console.log('nothing felt at', x, y); } throw new Error('the iPhone feels no touch'); };
  const p1 = [X + W * .35, Y + H * .4], p2 = [X + W * .65, Y + H * .65], q1 = await touch(...p1), q2 = await touch(...p2), scale = (p2[1] - p1[1]) / (q2[1] - q1[1]), left = p1[0] - q1[0] * scale, top = p1[1] - q1[1] * scale;
  console.log('Safari on an iPhone', await evaluate('navigator.userAgent.match(/Version\\/([0-9.]+)/)?.[1]'), 'scale', scale.toFixed(3));
  const newContext = async () => { const scripts = []; return { addInitScript: async f => { scripts.push(typeof f === 'function' ? `(${f})();` : f); }, newPage: async () => ({
    on: (what, f) => ears[what]?.push(f), evaluate, title: () => evaluate('document.title'),
    mouse: { click: async (x, y) => { execFileSync(hand, [String(left + x * scale), String(top + y * scale)]); } },
    async goto(url) { await fetch(new URL('/inject', url), { method: 'POST', body: [TALK(home), ...scripts].join('\n') }); await go(url); },
    async waitForFunction(f, arg, { timeout = 30000, polling = 100 } = {}) { for (const t = Date.now(); ;) { if (await evaluate(f, arg, 20000).catch(() => false)) return; if (Date.now() - t > timeout) throw new Error(`page.waitForFunction: Timeout ${timeout}ms exceeded.`); await wait(polling); } },
    async screenshot({ path: to = path.join(box, 'shot.png') } = {}) { simctl('io', id, 'screenshot', to); return fs.readFileSync(to); },
  }) }; };
  return { newContext, newPage: async () => (await newContext()).newPage(), close: async () => { await evaluate(`setTimeout(() => { location.href = 'about:blank'; }, 50); 0`, null, 10000).catch(() => { }); await wait(500); server.close(); server.closeAllConnections(); fs.rmSync(box, { recursive: true, force: true }); } };
};
