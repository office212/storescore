// Browsers that Playwright does not drive, through the protocol that every browser has: Safari as people have it, on a Mac and in the iPhone that Apple's
// tools imitate there, and WebKitGTK. They get as much of Playwright's way of speaking as journey.js and changes.js use.
const { spawn, execFileSync } = require('child_process'), fs = require('fs'), os = require('os'), path = require('path');
const DRIVERS = {
  safari: { start: port => ['safaridriver', '-p', port], wish: { browserName: 'safari' } },
  // Its Safari has to be there already, or the driver waits for it until it gives up.
  iphone: { start: port => ['safaridriver', '-p', port], wish: { browserName: 'safari', platformName: 'iOS', 'safari:useSimulator': true, 'safari:deviceUDID': process.env.IPHONE }, finger: true, before: () => execFileSync('xcrun', ['simctl', 'launch', process.env.IPHONE, 'com.apple.mobilesafari'], { stdio: 'ignore' }) },
  gtk: { start: port => ['WebKitWebDriver', '--port=' + port], wish: { 'webkitgtk:browserOptions': { binary: process.env.MINIBROWSER || '/usr/lib/x86_64-linux-gnu/webkit2gtk-4.1/MiniBrowser', args: ['--automation'] } } },
};
const wait = ms => new Promise(f => setTimeout(f, ms));
// What the page says and what goes wrong in it is picked up with the next question.
const SAID = `window.said = []; for (const k of ['log', 'info', 'warn', 'error']) { const old = console[k]; console[k] = (...a) => { said.push([k === 'warn' ? 'warning' : k, a.map(String).join(' ')]); old.apply(console, a); }; }
let seen = 0; addEventListener('error', e => said.push(['pageerror', e.message + (seen++ < 4 ? '\\n' + (e.error?.stack ?? 'no stack') : '')]));
{ const old = HTMLCanvasElement.prototype.getContext; let n = 0; const t0 = performance.now();
  HTMLCanvasElement.prototype.getContext = function (kind, attrs) {
    const known = this.numbered, g = old.call(this, kind, attrs), at = Math.round(performance.now() - t0); if (known) return g;
    const no = this.numbered = ++n; if (!/webgl/.test(kind)) return g;
    console.log('GL', no, at, kind, JSON.stringify(attrs), this.width + 'x' + this.height, g ? 'given, lost: ' + g.isContextLost() + ' ' + g.getParameter(g.VERSION) + ' ' + g.getParameter(g.RENDERER) + ' error ' + g.getError() : 'nothing');
    for (const e of ['webglcontextcreationerror', 'webglcontextlost', 'webglcontextrestored']) this.addEventListener(e, x => console.log('GL', no, Math.round(performance.now() - t0), e, x.statusMessage || ''));
    return g; }; } addEventListener('unhandledrejection', e => said.push(['pageerror', String(e.reason?.stack ?? e.reason)]));`;

exports.launch = async name => {
  const port = 4600 + process.pid % 300, base = `http://127.0.0.1:${port}`, how = DRIVERS[name], [program, ...args] = how.start(String(port));
  const driver = spawn(program, args, { stdio: 'ignore' });
  const call = async (method, at, body) => {
    const r = await fetch(base + at, { method, headers: { 'content-type': 'application/json' }, body: body && JSON.stringify(body), signal: AbortSignal.timeout(180000) }).catch(e => { throw new Error(`${method} ${at}: ${e.cause ?? e}`); }), j = await r.json();
    if (j.value?.error) throw new Error(`${j.value.error}: ${j.value.message}`); return j.value;
  };
  for (let i = 0; ; i++) try { await call('GET', '/status'); break; } catch (e) { if (i > 50) throw e; await wait(200); }
  let s; for (let i = 1; !s; i++) try { how.before?.(); s = await call('POST', '/session', { capabilities: { alwaysMatch: how.wish } }); } catch (e) { if (i === 3) throw e; console.log(e.message.slice(0, 300)); await wait(3000); }
  const at = '/session/' + s.sessionId; console.log(s.capabilities.browserName, s.capabilities.browserVersion);
  await call('POST', at + '/timeouts', { script: 120000, pageLoad: 60000 });
  const page = async (scripts, size) => {
    const ears = { console: [], pageerror: [], download: [] }, on = (what, f) => ears[what]?.push(f);
    const evaluate = async (f, arg) => {
      const r = await call('POST', at + '/execute/async', { args: [arg ?? null], script: `const done = arguments[arguments.length - 1], arg = arguments[0], end = x => done({ ...x, said: (window.said ?? []).splice(0) });
        Promise.resolve().then(() => ${typeof f === 'function' ? `(${f})(arg)` : f}).then(ok => end({ ok: ok ?? null }), e => end({ bad: String(e?.stack ?? e) }));` });
      for (const [k, text] of r.said) if (k === 'pageerror') ears.pageerror.forEach(e => e({ message: text })); else ears.console.forEach(e => e({ type: () => k, text: () => text }));
      if (r.bad) throw new Error('page.evaluate: ' + r.bad); return r.ok;
    };
    const click = (x, y) => call('POST', at + '/actions', { actions: [{ type: 'pointer', id: 'hand', parameters: { pointerType: how.finger ? 'touch' : 'mouse' }, actions: [
      { type: 'pointerMove', duration: 0, x: Math.round(x), y: Math.round(y) }, { type: 'pointerDown', button: 0 }, { type: 'pause', duration: 60 }, { type: 'pointerUp', button: 0 }] }] });
    // Safari puts files where a person would find them.
    const folder = path.join(os.homedir(), 'Downloads'), files = () => { try { return fs.readdirSync(folder).filter(f => !f.endsWith('.download')); } catch (e) { return []; } }, old = new Set(files());
    const looking = setInterval(() => { for (const f of files()) if (!old.has(f)) { old.add(f); ears.download.forEach(e => e({ suggestedFilename: () => f, saveAs: async to => { await wait(500); await fs.promises.copyFile(path.join(folder, f), to); } })); } }, 300); looking.unref();
    const p = {
      on, evaluate, mouse: { click }, title: () => call('GET', at + '/title'),
      async goto(url) {
        // Nothing can be put into a page before it starts, except by whoever serves it.
        await fetch(new URL('/inject', url), { method: 'POST', body: [SAID, ...scripts].join('\n') }); await call('POST', at + '/url', { url });
        const [w, h] = await evaluate(() => [outerWidth - innerWidth, outerHeight - innerHeight]); await call('POST', at + '/window/rect', { width: size.width + Math.max(0, w), height: size.height + Math.max(0, h) }).catch(() => { });
      },
      async waitForFunction(f, arg, { timeout = 30000, polling = 100 } = {}) {
        for (const t = Date.now(); ;) { if (await evaluate(f, arg).catch(() => false)) return; if (Date.now() - t > timeout) throw new Error(`page.waitForFunction: Timeout ${timeout}ms exceeded.`); await wait(polling); }
      },
      async screenshot({ path: to } = {}) { const b = Buffer.from(await call('GET', at + '/screenshot'), 'base64'); if (to) fs.writeFileSync(to, b); return b; },
    };
    return p;
  };
  const newContext = async ({ viewport = { width: 1280, height: 800 } } = {}) => { const scripts = []; return { addInitScript: async f => { scripts.push(typeof f === 'function' ? `(${f})();` : f); }, newPage: () => page(scripts, viewport) }; };
  return { newContext, newPage: async () => (await newContext()).newPage(), close: async () => { await call('DELETE', at).catch(() => { }); driver.kill(); } };
};
