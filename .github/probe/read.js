// What does Skia draw in Safari 27.2? The virtual Macs of the tests show nothing of WebGL on their screen, so the picture is read out of the drawing itself.
const visit = require('../../web/test/visit.js'), fs = require('fs'), [, , folder, out, lang = 'en', sync = 'sync'] = process.argv;
const READ = `(() => { const SYNC = ${sync === 'sync'}, P = WebGL2RenderingContext.prototype; let drew = false; window.calls = 0; window.lostAt = [];
  for (const k of ['drawArrays', 'drawElements', 'drawArraysInstanced', 'drawElementsInstanced', 'drawRangeElements', 'clear', 'blitFramebuffer']) { const old = P[k]; P[k] = function (...a) { const r = old.apply(this, a); drew = true; calls++; if (SYNC) { this.finish(); this.readPixels(0, 0, 1, 1, this.RGBA, this.UNSIGNED_BYTE, new Uint8Array(4)); } return r; }; }
  const get = HTMLCanvasElement.prototype.getContext; HTMLCanvasElement.prototype.getContext = function (kind, a) { const g = get.call(this, kind, a); if (/webgl/.test(kind) && !this.known) { this.known = 1; for (const e of ['webglcontextlost', 'webglcontextrestored']) this.addEventListener(e, () => lostAt.push(e + ' ' + Math.round(performance.now()) + ' after ' + calls)); } return g; };
  const next = window.requestAnimationFrame; window.requestAnimationFrame = f => next.call(window, t => { drew = false; f(t); if (window.want && drew) { const c = document.getElementById('app')?.shadowRoot?.querySelector('canvas'); if (c) { window.snap = c.toDataURL('image/png'); window.want = false; } } });
})()`;
const he = lang === 'he', W = he ? { cafe: 'בית קפה', close: 'סגירת הנגן', tabs: ['סגנונות', 'יצירה', 'היום', 'שלי'] } : { cafe: 'Cafe', close: 'Close the player', tabs: ['Styles', 'Create', 'Day', 'Mine'] };
(async () => {
  const v = await visit({ folder, out, lang }); let bad = 0;
  const shot = async (p, name) => {
    const url = await p.evaluate(async () => { window.snap = null; window.want = true; for (let i = 0; i < 60 && !window.snap; i++) { if (i % 10 === 0) dispatchEvent(new Event('resize')); await new Promise(f => setTimeout(f, 100)); } return window.snap; }).catch(e => { console.log(name, e.message); return null; });
    if (!url) { bad++; console.log('no picture', name, await p.evaluate(() => JSON.stringify([lostAt, calls]))); return; } const b = Buffer.from(url.split(',')[1], 'base64'); fs.writeFileSync(`${out}/read-${name}-${lang}.png`, b); console.log('picture', name, b.length, await p.evaluate(() => JSON.stringify([lostAt, calls])));
  };
  try {
    await v.c.addInitScript(READ); const p = await v.page(); console.log('ready', await v.open(p, v.url + '?lang=' + lang)); await v.wait(2500); await shot(p, '1-first');
    await v.press(p, W.cafe); console.log('first sound', await v.sound(p)); await v.wait(4000); await shot(p, '2-playing'); await v.press(p, W.close); await v.wait(2000); await shot(p, '3-home');
    for (const [i, t] of W.tabs.entries()) { await v.press(p, t); await v.wait(2500); await shot(p, 4 + i + '-tab'); }
  } catch (e) { bad++; console.log(e.stack); } finally { await v.close(); process.exit(bad ? 1 : 0); }
})();
