// What does Skia draw in Safari 27.2? The virtual Macs of the tests show nothing of WebGL on their screen, so the picture is read out of the drawing itself.
const visit = require('../../web/test/visit.js'), fs = require('fs'), [, , folder, out, lang = 'en', sync = 'sync'] = process.argv;
const READ = `(() => { const SYNC = ${sync === 'sync'}, P = WebGL2RenderingContext.prototype; let drew = false; window.calls = 0; window.lostAt = [];
  for (const k of ['drawArrays', 'drawElements', 'drawArraysInstanced', 'drawElementsInstanced', 'drawRangeElements', 'clear', 'blitFramebuffer']) { const old = P[k]; P[k] = function (...a) { const r = old.apply(this, a); drew = true; calls++; if (SYNC) { this.finish(); this.readPixels(0, 0, 1, 1, this.RGBA, this.UNSIGNED_BYTE, new Uint8Array(4)); } return r; }; }
  const get = HTMLCanvasElement.prototype.getContext; HTMLCanvasElement.prototype.getContext = function (kind, a) { const g = get.call(this, kind, a); if (/webgl/.test(kind) && !this.known) { this.known = 1; for (const e of ['webglcontextlost', 'webglcontextrestored']) this.addEventListener(e, () => lostAt.push(e + ' ' + Math.round(performance.now()) + ' after ' + calls)); } return g; };
  // The picture as it lies in the drawing, read out right after it was made.
  const take = c => { const g = c.getContext('webgl2'), old = g.getParameter(g.READ_FRAMEBUFFER_BINDING); g.bindFramebuffer(g.READ_FRAMEBUFFER, null); const w = g.drawingBufferWidth, h = g.drawingBufferHeight, b = new Uint8Array(4 * w * h); g.readPixels(0, 0, w, h, g.RGBA, g.UNSIGNED_BYTE, b); const e = g.getError(); g.bindFramebuffer(g.READ_FRAMEBUFFER, old);
    let s = ''; for (let i = 0; i < b.length; i += 32768) s += String.fromCharCode(...b.subarray(i, i + 32768)); return { w, h, e, lost: g.isContextLost(), data: btoa(s) }; };
  const next = window.requestAnimationFrame; window.requestAnimationFrame = f => next.call(window, t => { drew = false; f(t); if (window.want && drew) { const c = document.getElementById('app')?.shadowRoot?.querySelector('canvas'); if (c) { window.snap = take(c); window.want = false; } } });
})()`;
const zlib = require('zlib'), png = (w, h, rows) => { const part = (kind, d) => { const b = Buffer.concat([Buffer.from(kind), d]), n = Buffer.alloc(4), c = Buffer.alloc(4); n.writeUInt32BE(d.length); c.writeUInt32BE(zlib.crc32(b)); return Buffer.concat([n, b, c]); }, head = Buffer.alloc(13); head.writeUInt32BE(w, 0); head.writeUInt32BE(h, 4); head[8] = 8; head[9] = 2;
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), part('IHDR', head), part('IDAT', zlib.deflateSync(rows)), part('IEND', Buffer.alloc(0))]); };
const he = lang === 'he', W = he ? { cafe: 'בית קפה', close: 'סגירת הנגן', tabs: ['סגנונות', 'יצירה', 'היום', 'שלי'] } : { cafe: 'Cafe', close: 'Close the player', tabs: ['Styles', 'Create', 'Day', 'Mine'] };
(async () => {
  const v = await visit({ folder, out, lang }); let bad = 0;
  const shot = async (p, name) => {
    const url = await p.evaluate(async () => { window.snap = null; window.want = true; for (let i = 0; i < 60 && !window.snap; i++) { if (i % 10 === 0) dispatchEvent(new Event('resize')); await new Promise(f => setTimeout(f, 100)); } return window.snap; }).catch(e => { console.log(name, e.message); return null; });
    if (!url) { bad++; console.log('no picture', name, await p.evaluate(() => JSON.stringify([lostAt, calls]))); return; } const { w, h, e, lost } = url, b = Buffer.from(url.data, 'base64'), kinds = new Set(); let light = 0;
    for (let i = 0; i < b.length; i += 4) { light += b[i] + b[i + 1] + b[i + 2]; if (i % 404 === 0) kinds.add(b.readUInt32LE(i)); }
    const rows = Buffer.alloc((3 * w + 1) * h); for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) for (let k = 0; k < 3; k++) rows[y * (3 * w + 1) + 1 + 3 * x + k] = b[4 * ((h - 1 - y) * w + x) + k];
    fs.writeFileSync(`${out}/read-${name}-${lang}.png`, png(w, h, rows)); console.log('picture', name, w, h, 'error', e, 'lost', lost, 'light', (light / (3 * w * h)).toFixed(1), 'colours', kinds.size, await p.evaluate(() => JSON.stringify([lostAt, calls])));
  };
  try {
    await v.c.addInitScript(READ); const p = await v.page(); console.log('ready', await v.open(p, v.url + '?lang=' + lang)); await v.wait(2500); await shot(p, '1-first');
    await v.press(p, W.cafe); console.log('first sound', await v.sound(p)); await v.wait(4000); await shot(p, '2-playing'); await v.press(p, W.close); await v.wait(2000); await shot(p, '3-home');
    for (const [i, t] of W.tabs.entries()) { await v.press(p, t); await v.wait(2500); await shot(p, 4 + i + '-tab'); }
  } catch (e) { bad++; console.log(e.stack); } finally { await v.close(); process.exit(bad ? 1 : 0); }
})();
