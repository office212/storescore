// What does a person see in Safari? Pictures of the machine's screen, beside those that the driver takes, and what the drawing itself holds.
const { execFileSync } = require('child_process'), visit = require('../../web/test/visit.js'), out = process.argv[3];
const screen = name => { try { execFileSync('screencapture', ['-x', `${out}/${name}-screen.png`]); } catch (e) { console.log('no picture of the screen', e.message); } };
const COUNT = () => {
  const g = window.counted = { draw: 0, clear: 0, bad: [], errors: 0 }, P = WebGL2RenderingContext.prototype;
  for (const k of ['drawArrays', 'drawElements', 'drawArraysInstanced', 'drawElementsInstanced', 'drawRangeElements']) { const old = P[k]; P[k] = function (...a) { g.draw++; return old.apply(this, a); }; }
  const clear = P.clear; P.clear = function (...a) { g.clear++; return clear.apply(this, a); };
  const compile = P.compileShader; P.compileShader = function (s) { compile.call(this, s); if (!this.getShaderParameter(s, this.COMPILE_STATUS)) g.bad.push('shader: ' + this.getShaderInfoLog(s) + '\n' + this.getShaderSource(s).slice(0, 600)); };
  const link = P.linkProgram; P.linkProgram = function (s) { link.call(this, s); if (!this.getProgramParameter(s, this.LINK_STATUS)) g.bad.push('program: ' + this.getProgramInfoLog(s)); };
};
const KEEP = () => { const old = HTMLCanvasElement.prototype.getContext; HTMLCanvasElement.prototype.getContext = function (kind, a) { return old.call(this, kind, /webgl/.test(kind) ? { ...a, preserveDrawingBuffer: true } : a); }; };
const holds = p => p.evaluate(async () => {
  const c = document.getElementById('app').shadowRoot.querySelector('canvas'), r = c.getBoundingClientRect(), s = getComputedStyle(c), g = c.getContext('webgl2');
  const two = document.createElement('canvas'); two.width = 64; two.height = 40; const x = two.getContext('2d', { willReadFrequently: true });
  const read = () => { x.clearRect(0, 0, 64, 40); x.drawImage(c, 0, 0, 64, 40); const d = x.getImageData(0, 0, 64, 40).data, set = new Set(); let solid = 0; for (let i = 0; i < d.length; i += 4) { set.add(d[i] << 16 | d[i + 1] << 8 | d[i + 2]); if (d[i + 3]) solid++; } return `${set.size}/${solid}`; };
  const now = read(), before = { ...counted, bad: counted.bad.length }, frames = []; for (let i = 0; i < 6; i++) { dispatchEvent(new Event('resize')); await new Promise(f => requestAnimationFrame(f)); frames.push(read()); }
  return JSON.stringify({ size: [c.width, c.height], at: [r.x, r.y, r.width, r.height], css: [s.display, s.visibility, s.opacity, s.position, s.zIndex], lost: g.isContextLost(), error: g.getError(), how: g.getContextAttributes(), who: [g.getParameter(g.RENDERER), g.getParameter(g.VERSION)], colours: now, frames, before, after: { draw: counted.draw, clear: counted.clear }, bad: counted.bad.slice(0, 3), dpr: devicePixelRatio, children: [...document.body.children].map(e => `${e.localName}#${e.id} ${getComputedStyle(e).zIndex} ${getComputedStyle(e).backgroundColor}`) });
});
(async () => {
  for (const [name, scripts] of [['plain', [COUNT]], ['kept', [COUNT, KEEP]]]) {
    const v = await visit({ folder: process.argv[2], out, lang: 'en' });
    try {
      for (const s of scripts) await v.c.addInitScript(s);
      const p = await v.page(); console.log('==', name, 'ready', await v.open(p)); await v.wait(4000); screen(name + '-1'); await p.screenshot({ path: `${out}/${name}-1-driver.png` }); console.log(await holds(p));
      await v.press(p, 'Cafe'); await v.wait(4000); screen(name + '-2'); await p.screenshot({ path: `${out}/${name}-2-driver.png` }); console.log(await holds(p));
      // Three things that are easy to see: one drawn by the graphics chip, one by a plain canvas, one by the page itself.
      await p.evaluate(() => { const make = (left, kind) => { const c = document.createElement(kind ? 'canvas' : 'div'); c.style = `position:fixed;left:${left}px;top:20px;width:150px;height:100px;z-index:99`; document.body.append(c); return c; };
        const g = make(20, 1).getContext('webgl2'); g.clearColor(1, 0, 0, 1); g.clear(g.COLOR_BUFFER_BIT); const x = make(190, 1).getContext('2d'); x.fillStyle = 'lime'; x.fillRect(0, 0, 300, 150); make(360).style.background = 'blue'; });
      await v.wait(1500); screen(name + '-3'); await p.screenshot({ path: `${out}/${name}-3-driver.png` });
    } catch (e) { console.log(e.stack); } finally { await v.close(); }
  }
  process.exit(0);
})();
