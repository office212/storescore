// The virtual Macs of the tests show nothing on their screen of what Safari draws with WebGL, not even a triangle. It has drawn all the same, and the picture can be read
// out of the drawing, right after it was made.
const zlib = require('zlib');

/** Runs in the page before anything of its own. */
exports.watch = () => {
  let drew = false, want = null; const P = WebGL2RenderingContext.prototype, next = window.requestAnimationFrame.bind(window);
  for (const k of ['clear', 'drawArrays', 'drawElements', 'drawArraysInstanced', 'drawElementsInstanced', 'drawRangeElements', 'blitFramebuffer']) { const old = P[k]; P[k] = function (...a) { drew = true; return old.apply(this, a); }; }
  window.requestAnimationFrame = f => next(t => {
    drew = false; f(t); const g = want && drew && document.getElementById('app')?.shadowRoot?.querySelector('canvas')?.getContext('webgl2'); if (!g) return;
    const w = g.drawingBufferWidth, h = g.drawingBufferHeight, all = new Uint8Array(4 * w * h), old = g.getParameter(g.READ_FRAMEBUFFER_BINDING); let s = '';
    g.bindFramebuffer(g.READ_FRAMEBUFFER, null); g.readPixels(0, 0, w, h, g.RGBA, g.UNSIGNED_BYTE, all); g.bindFramebuffer(g.READ_FRAMEBUFFER, old);
    for (let i = 0; i < all.length; i += 32768) s += String.fromCharCode(...all.subarray(i, i + 32768));
    want({ w, h, all: btoa(s) }); want = null;
  });
  /** A page that stands still draws again when it is told a size. */
  window.picture = async () => { const p = new Promise(ok => { want = ok; }), t = setInterval(() => dispatchEvent(new Event('resize')), 300); try { return await p; } finally { clearInterval(t); } };
};

/** The picture as a PNG. */
exports.read = async p => {
  const { w, h, all } = await p.evaluate(() => picture()), from = Buffer.from(all, 'base64'), line = 4 * w + 1, rows = Buffer.alloc(line * h);
  for (let i = 3; i < from.length; i += 4) from[i] = 255;
  for (let y = 0; y < h; y++) from.copy(rows, y * line + 1, (h - 1 - y) * 4 * w, (h - y) * 4 * w); // WebGL counts from below
  const number = n => { const b = Buffer.alloc(4); b.writeUInt32BE(n); return b; }, part = (kind, d) => { const b = Buffer.concat([Buffer.from(kind), d]); return Buffer.concat([number(d.length), b, number(zlib.crc32(b))]); };
  return Buffer.concat([Buffer.from('89504e470d0a1a0a', 'hex'), part('IHDR', Buffer.concat([number(w), number(h), Buffer.from([8, 6, 0, 0, 0])])), part('IDAT', zlib.deflateSync(rows)), part('IEND', Buffer.alloc(0))]);
};
