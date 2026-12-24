// A person in front of the page, for the other tests: looks, clicks, types, listens and takes pictures.
const { visitor, phone: PHONE, name: BROWSER } = require('./browser.js'), drawing = require('./drawing.js'), { spawn } = require('child_process'), path = require('path'), fs = require('fs');
const ALL = 'const all = []; const walk = n => { for (const e of n.querySelectorAll("*")) { if (e.shadowRoot) walk(e.shadowRoot); all.push(e); } }; walk(document);';
// A button with several texts has a line for each; the first is its name.
const label = e => e.getAttribute('aria-label') ?? (e.children.length ? '' : e.textContent);

module.exports = async ({ folder, out, lang = 'en', phone, delay = 30, watch = true }) => {
  const port = 8200 + process.pid % 700, serve = () => spawn('node', [path.join(__dirname, 'server.js'), folder, port, String(delay)], { stdio: 'inherit' }); let server = serve();
  const { b, c, close } = await visitor({ ...(phone ? PHONE : { viewport: { width: 1280, height: 800 } }), locale: lang === 'he' ? 'he-IL' : 'en-US' });
  // Two ears right in front of the speaker: one for how loud it is now, one that notes every silence. See ear.js.
  await c.addInitScript(() => {
    if (!window.AudioWorklet) return; // The empty page before ours.
    const connect = AudioNode.prototype.connect, add = AudioWorklet.prototype.addModule; let now, notes;
    AudioWorklet.prototype.addModule = async function (...r) { await add.call(this, '/test/ear.js'); return add.apply(this, r); };
    AudioNode.prototype.connect = function (to, ...r) {
      const c = this.context; if (to !== c.destination) return connect.call(this, to, ...r);
      if (!now) { now = c.createAnalyser(); notes = new AudioWorkletNode(c, 'ear', { outputChannelCount: [2] }); connect.call(now, notes); connect.call(notes, to); }
      return connect.call(this, now);
    };
    window.loud = () => { if (!now) return 0; const x = new Float32Array(now.fftSize); now.getFloatTimeDomainData(x); return Math.max(...x.map(Math.abs)); };
    /** The longest silence since it was asked last, in milliseconds. */
    window.hush = () => new Promise(ok => { notes.port.onmessage = e => ok(e.data); notes.port.postMessage(0); });
  });
  if (BROWSER === 'safari') await c.addInitScript(drawing.watch);
  await new Promise(f => setTimeout(f, 300)); const errors = [];
  const v = {
    b, c, port, errors, late: 0, url: `http://127.0.0.1:${port}/`, wait: ms => new Promise(f => setTimeout(f, ms)),
    async page() {
      const p = await c.newPage();
      p.on('console', m => { if (/^late /.test(m.text())) v.late++; if (/GPU stall|WEBGL_debug|swiftshader|ERR_/i.test(m.text())) return; if (m.type() === 'error') errors.push(m.text()); if (watch) console.log('console', m.type(), m.text().slice(0, 900)); });
      p.on('pageerror', e => { errors.push(e.message); console.log('error', (e.stack || e.message).slice(0, 1500)); });
      return p;
    },
    /** Loads the page and waits until the first screen stands. Milliseconds. A Mac that imitates an iPhone draws everything without a graphics chip, and needs half a minute. */
    async open(p, url = v.url) { const t = Date.now(); await p.goto(url); await p.waitForFunction(() => document.getElementById('app')?.shadowRoot?.querySelector('canvas') && !document.getElementById('hello'), null, { timeout: BROWSER === 'iphone' ? 150000 : 45000 }); return Date.now() - t; },
    // Everything is drawn on one canvas. What can be pressed is found through what a screen reader is told, which follows the picture a moment later.
    look: (p, name) => p.evaluate(`(() => { ${ALL} const label = ${label}; for (const e of all) if (label(e).split('\\n')[0] === ${JSON.stringify(name)} && !e.closest('[inert]')) { const r = e.getBoundingClientRect(), y = r.y + r.height / 2; if (r.width && y > 0 && y < innerHeight) return { x: r.x, y: r.y, width: r.width, height: r.height }; } return null; })()`),
    /** Whether a text stands anywhere on the page. */
    says: (p, text) => p.evaluate(`(() => { ${ALL} const t = ${JSON.stringify(text)}; return all.some(e => (e.getAttribute('aria-label') || '').includes(t) || [...e.childNodes].some(n => n.nodeType === 3 && n.data.includes(t))); })()`),
    async saysSoon(p, text, ms = 6000) { for (const t = Date.now(); ;) { const r = await v.says(p, text); if (r || Date.now() - t > ms) return r; await v.wait(100); } },
    async where(p, name, ms = 6000) { for (const t = Date.now(); ;) { const r = await v.look(p, name); if (r || Date.now() - t > ms) return r; await v.wait(100); } },
    async press(p, name) { const r = await v.where(p, name); if (!r) { console.log('NOT FOUND', name, '\n' + (await v.tree(p)).slice(0, 900)); return false; } await v.touch(p, r.x + r.width / 2, r.y + r.height / 2); return true; },
    // Nothing arrives in a real Firefox when Playwright taps on it.
    touch: (p, x, y) => phone && BROWSER !== 'firefox' ? p.touchscreen.tap(x, y) : p.mouse.click(x, y),
    tree: p => p.evaluate(`(() => { ${ALL} const label = ${label}; return all.filter(e => e.closest('#reader') && label(e)).map(e => (e.closest('[inert]') ? '(' : '') + (e.getAttribute('role') ?? e.localName) + ':' + label(e).replaceAll('\\n', ' / ') + ['checked', 'current', 'disabled', 'valuetext'].map(a => e.getAttribute('aria-' + a)).map((x, i) => x && x !== 'false' ? ' [' + ['on', 'current', 'disabled', x][i] + ']' : '').join('')).join('\\n').slice(0, 6000); })()`),
    /** Bytes. An empty page is a small file. */
    async shot(p, name) { const b = BROWSER === 'safari' ? await drawing.read(p) : await p.screenshot(); fs.writeFileSync(path.join(out, `${name}-${lang}${phone ? '-phone' : ''}.png`), b); return b.length; },
    /** Until there is sound, or none for half a second. */
    sound: (p, on = true, ms = 25000) => p.evaluate(async ([on, ms]) => { const t = performance.now(); let since = null; while (performance.now() - t < ms) { const l = loud(); if (on ? l > .003 : l < .0005) { since ??= performance.now(); if (on || performance.now() - since > 500) return Math.round(performance.now() - t); } else since = null; await new Promise(f => setTimeout(f, 10)); } return null; }, [on, ms]),
    packs: on => fetch(v.url + (on ? 'on' : 'off')), hold: what => fetch(v.url + 'hold?' + encodeURIComponent(what)), go: () => fetch(v.url + 'go'),
    serverAway() { server.kill(); }, serverBack() { server = serve(); return v.wait(400); },
    async close() { await close(); server.kill(); },
  };
  return v;
};
