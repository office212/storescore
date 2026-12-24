{
const root = document.documentElement, $ = id => document.getElementById(id), still = matchMedia('(prefers-reduced-motion: reduce)');
const lang = () => root.lang, rtl = () => root.dir == 'rtl', by = id => DATA.tracks.find(t => t.id == id);
const el = (tag, cls, text) => { const e = document.createElement(tag); if (cls) e.className = cls; if (text != null) e.textContent = text; return e; };
const both = (t, tag = 'span') => ['en', 'he'].map(l => { const e = el(tag, '', t[l]); e.lang = l; return e; });
const rgb = h => [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16) / 255);
const picture = src => new Promise((ok, no) => { const i = new Image(); i.onload = () => ok(i); i.onerror = no; i.src = src; });

// ---- The light: the app's own graphics program.
const VERT = '#version 300 es\nin vec2 a;void main(){gl_Position=vec4(a,0.,1.);}';
class Wall {
  constructor(canvas) {
    this.canvas = canvas; this.programs = {}; this.textures = {};
    const gl = this.gl = canvas.getContext('webgl2', { alpha: false, antialias: false, preserveDrawingBuffer: true });
    if (!gl) return;
    gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer()); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW);
    gl.enableVertexAttribArray(0); gl.vertexAttribPointer(0, 2, gl.FLOAT, false, 0, 0);
  }
  program(kind) {
    const gl = this.gl;
    return this.programs[kind] ??= (() => {
      const p = gl.createProgram(), add = (type, text) => { const s = gl.createShader(type); gl.shaderSource(s, text); gl.compileShader(s); gl.attachShader(p, s); return s; };
      add(gl.VERTEX_SHADER, VERT);
      const f = add(gl.FRAGMENT_SHADER, `#version 300 es\nprecision highp float;precision highp int;precision highp sampler2D;const int K=${kind};${GLSL}out vec4 o;void main(){o=light(vec2(gl_FragCoord.x,R.y-gl_FragCoord.y));}`);
      gl.bindAttribLocation(p, 0, 'a'); gl.linkProgram(p);
      if (!gl.getProgramParameter(p, gl.LINK_STATUS)) throw new Error(gl.getShaderInfoLog(f) || gl.getProgramInfoLog(p));
      const at = {}; return { p, at: n => at[n] ??= gl.getUniformLocation(p, n) };
    })();
  }
  async texture(name, repeat) {
    const gl = this.gl;
    return this.textures[name] ??= picture(`light/${name}.webp`).then(i => {
      const t = gl.createTexture(); gl.bindTexture(gl.TEXTURE_2D, t); gl.pixelStorei(gl.UNPACK_COLORSPACE_CONVERSION_WEBGL, gl.NONE);
      gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGB, gl.RGB, gl.UNSIGNED_BYTE, i);
      for (const [k, v] of [[gl.TEXTURE_MIN_FILTER, gl.LINEAR], [gl.TEXTURE_MAG_FILTER, gl.LINEAR], [gl.TEXTURE_WRAP_S, repeat ? gl.REPEAT : gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, repeat ? gl.REPEAT : gl.CLAMP_TO_EDGE]]) gl.texParameteri(gl.TEXTURE_2D, k, v);
      return t;
    });
  }
  async enter(key) {
    const w = DATA.worlds[key]; if (!this.gl) return false;
    const [noise, window] = await Promise.all([this.texture('light_noise', true), this.texture(key == 'RETAIL' && lang() == 'he' ? 'light_retail_he' : w.window)]);
    this.world = w; this.noise = noise; this.window = window; return true;
  }
  draw(air, view) {
    const gl = this.gl, w = this.world; if (!gl || !w) return;
    const W = this.canvas.width, H = this.canvas.height, { p, at } = this.program(w.kind), f = (n, ...v) => gl[`uniform${v.length}f`](at(n), ...v);
    gl.viewport(0, 0, W, H); gl.useProgram(p);
    gl.activeTexture(gl.TEXTURE0); gl.bindTexture(gl.TEXTURE_2D, this.noise); gl.uniform1i(at('tn'), 0);
    gl.activeTexture(gl.TEXTURE1); gl.bindTexture(gl.TEXTURE_2D, this.window); gl.uniform1i(at('tg'), 1);
    f('R', W, H); f('U', Math.min(W, H * .95)); f('T', air.time); f('F', air.flow); f('Bass', air.level[0] * .6 + air.level[1] * .4); f('Mid', (air.level[2] + air.level[3]) / 2); f('High', (air.level[4] + air.level[5]) / 2);
    f('S', view.seed); f('Day', 0); f('Dust', view.dust); f('Zoom', view.zoom); f('Flip', view.flip ? 1 : 0); f('Cy', view.centre); f('Tilt', view.tilt); f('Spread', view.spread); f('Across', view.across); f('Calm', -.4, view.calm);
    f('cS', ...rgb(w.shade)); f('cL', ...rgb(w.light)); f('cG', ...rgb(w.glow)); f('cW', ...rgb(w.bounce));
    gl.drawArrays(gl.TRIANGLES, 0, 3);
  }
}
/** Rise takes over a second and release several, so no single beat can be seen. The same numbers as in the app. */
const air = { time: 41, flow: 41, level: new Float32Array(6).fill(.45), step(dt, input) {
  const l = this.level; for (let i = 0; i < 6; i++) l[i] += (input[i] - l[i]) * (1 - Math.exp(-dt / (input[i] > l[i] ? 1.6 : 4.5)));
  const body = (l[2] + l[3]) / 2, top = (l[4] + l[5]) / 2; this.time += dt * (.75 + .75 * body); this.flow += dt * (.5 + 1.6 * body + 1.2 * top); } };

const walls = [...document.querySelectorAll('.room canvas')].map(c => new Wall(c)); let front = 0, room = '', asked = 0;
const view = () => {
  const wide = innerWidth > innerHeight * .95, u = Math.min(innerWidth, innerHeight * .95), h = innerHeight / u, w = innerWidth / u;
  return wide ? { seed: 11, dust: 1, zoom: 1.16, flip: rtl(), centre: h * .44, tilt: .36, spread: 1.25, across: Math.min(.62, w * .33), calm: 9 }
              : { seed: 11, dust: 1, zoom: .98, flip: rtl(), centre: .50, tilt: .40, spread: 1, across: .5, calm: h * .56 };
};
async function light(key, force) {
  if (key == room && !force) return; room = key; const mine = ++asked, w = DATA.worlds[key], back = 1 - front;
  for (const c of ['shade', 'light', 'glow', 'bounce']) root.style.setProperty('--' + c, w[c]);
  try { if (!await walls[back].enter(key) || mine != asked) return; size(); walls[back].draw(air, view()); } catch (e) { console.error(e); return; }
  walls[back].canvas.className = 'on'; walls[front].canvas.className = ''; front = back; fading = performance.now() + 1900;
}
let fading = 0;
function size() { const k = Math.min(devicePixelRatio, 1.5) * (innerWidth > 900 ? .62 : .8); for (const w of walls) { const W = Math.round(innerWidth * k), H = Math.round(innerHeight * k); if (w.canvas.width != W || w.canvas.height != H) { w.canvas.width = W; w.canvas.height = H; } } }

// ---- Playing.
const audio = new Audio(); audio.preload = 'none'; let ears, bins, playing = null;   // playing: {id, old}
const SHAPES = { play: '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M7 4.2v15.6a.8.8 0 0 0 1.2.7l12.4-7.8a.8.8 0 0 0 0-1.4L8.2 3.5a.8.8 0 0 0-1.2.7z"/></svg>', pause: '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M6 4h4.2v16H6zM13.8 4H18v16h-4.2z"/></svg>' };
function listen() {
  if (ears) return ears.context.resume();
  try { const c = new (window.AudioContext || webkitAudioContext)(), a = c.createAnalyser(); a.fftSize = 2048; a.smoothingTimeConstant = .5; const s = c.createMediaElementSource(audio); s.connect(a); a.connect(c.destination); ears = a; bins = new Uint8Array(a.frequencyBinCount); c.resume(); } catch (e) { console.warn(e); }
}
const EDGES = [40, 120, 300, 800, 2200, 6000, 14000], quiet = new Float32Array(6), bands = new Float32Array(6);
function levels() {
  if (!ears || audio.paused) return quiet; ears.getByteFrequencyData(bins); const hz = ears.context.sampleRate / ears.fftSize;
  for (let b = 0; b < 6; b++) { let s = 0, n = 0; for (let i = Math.ceil(EDGES[b] / hz); i < EDGES[b + 1] / hz; i++) { s += bins[i]; n++; } bands[b] = Math.min(1, s / Math.max(1, n) / 255 * (1.15 + b * .16)); }
  return bands;
}
function start(id, old = false, from = 0) {
  listen(); const t = by(id), same = playing && playing.id == id && playing.old == old; light(t.light);
  if (!same) { playing = { id, old }; audio.src = `audio/${id}${old ? '.old' : ''}.mp3`; if (from) audio.addEventListener('loadedmetadata', () => { audio.currentTime = Math.min(from, audio.duration - 3); }, { once: true }); }
  audio.play().catch(e => { if (e.name != 'AbortError') console.warn(e); }); show();
}
const toggle = (id, old) => playing && playing.id == id && !audio.paused ? audio.pause() : start(id, old);
const clock = s => `${Math.floor(s / 60)}:${String(Math.floor(s % 60)).padStart(2, '0')}`;

/** The line is the tune: height is pitch, and where the leading voice rests the line runs on level. */
function tune(box, t) {
  const v = t.tune.slice(), known = v.filter(x => x); let last = known[0] || 60; for (let i = 0; i < v.length; i++) v[i] ? last = v[i] : v[i] = last;
  const s = v.map((_, i) => (v[Math.max(0, i - 1)] + 2 * v[i] + v[Math.min(v.length - 1, i + 1)]) / 4), lo = Math.min(...s), hi = Math.max(...s, lo + 7);
  const pts = s.map((y, i) => [i / (s.length - 1) * 1000, 92 - (y - lo) / (hi - lo) * 84]);
  const d = pts.map(([x, y], i) => i ? `Q${pts[i - 1][0].toFixed(1)} ${pts[i - 1][1].toFixed(1)} ${((x + pts[i - 1][0]) / 2).toFixed(1)} ${((y + pts[i - 1][1]) / 2).toFixed(1)}` : `M${x} ${y.toFixed(1)}`).join('');
  box.innerHTML = `<svg viewBox="0 0 1000 100" preserveAspectRatio="none"><path d="${d}"/><path class="done" d="${d}"/></svg><i></i>`; box.pts = pts; at(box, 0);
}
function at(box, q) {
  const i = Math.min(box.pts.length - 1, Math.round(q * (box.pts.length - 1))); box.querySelector('.done').style.clipPath = `inset(-20px ${100 - q * 100}% -20px 0)`;
  const dot = box.querySelector('i'); dot.style.left = q * 100 + '%'; dot.style.top = box.pts[i][1] + '%'; dot.style.display = q > 0 ? '' : 'none';
}
function seekable(box, id) {
  const to = q => { q = Math.max(0, Math.min(.98, q)); if (!playing || playing.id != id()) { start(id()); audio.addEventListener('loadedmetadata', () => audio.currentTime = q * audio.duration, { once: true }); } else if (audio.duration) audio.currentTime = q * audio.duration; };
  box.addEventListener('click', e => { const r = box.getBoundingClientRect(); to((e.clientX - r.left) / r.width); });
  box.addEventListener('keydown', e => { const k = { ArrowRight: 5, ArrowLeft: -5 }[e.key]; if (k && audio.duration) { to((audio.currentTime + k) / audio.duration); e.preventDefault(); } });
}

// ---- Instruments, drawn as in the app.
let serial = 0;
function art(name) {
  const n = 'g' + serial++, paint = { b: `url(#${n}b)`, n: `url(#${n}n)`, k: 'var(--shade)', s: 'color-mix(in oklab,var(--light) 45%,#fff)' };
  const stop = (a, b) => `<stop stop-color="${a}"/><stop offset="1" stop-color="${b}"/>`, g = (k, a, b) => `<linearGradient id="${n}${k}" gradientUnits="userSpaceOnUse" x1="80" y1="0" x2="20" y2="120">${stop(a, b)}</linearGradient>`;
  return `<svg viewBox="0 0 100 116" aria-hidden="true"><defs>${g('b', 'color-mix(in oklab,var(--light) 72%,#fff)', 'var(--glow)')}${g('n', 'color-mix(in oklab,var(--glow) 70%,var(--shade))', 'color-mix(in oklab,var(--glow) 28%,var(--shade))')}</defs>${DATA.art[name].map(([k, w, d]) => w ? `<path d="${d}" fill="none" stroke="${paint[k]}" stroke-width="${w}" stroke-linecap="round" stroke-linejoin="round"/>` : `<path d="${d}" fill="${paint[k]}"/>`).join('')}</svg>`;
}

// ---- The page.
const feeds = ['east', 'cafe'].map(k => DATA.tracks.filter(t => t.kind == 'feed' && t.id.startsWith(k))), chosen = { feed: 0, index: [0, 0] };
const current = () => feeds[chosen.feed][chosen.index[chosen.feed]];
feeds.forEach((f, i) => {
  const b = el('button'); b.type = 'button'; const who = el('span', 'who'); who.innerHTML = f[0].band.slice(0, 3).map(x => art(x.art)).join('');
  const names = { en: '', he: '' }; for (const l of ['en', 'he']) names[l] = f[0].band.slice(0, 3).map(x => x.name[l]).join(', ');
  const text = el('span'); text.append(...both(names)); b.append(who, text);
  b.onclick = () => { chosen.feed = i; pick(); start(current().id); }; $('choices').append(b);
});
function pick() { tune($('tune'), current()); show(); }
$('play').onclick = () => toggle(current().id, false);
$('next').onclick = () => { const f = chosen.feed; chosen.index[f] = (chosen.index[f] + 1) % feeds[f].length; pick(); start(current().id); };
seekable($('tune'), () => current().id);

const rows = DATA.tracks.filter(t => t.kind == 'pair').map(t => {
  const li = el('li'), play = el('button', 'disc'), info = el('div'), h = el('h3'), p = el('p'), ab = el('div', 'ab'), line = el('div', 'tune'); play.type = 'button';
  h.append(...both(t.style)); for (const x of t.band) { const s = el('span'); s.append(el('i', x.sound), ...both(x.name)); p.append(s); }
  const [a, b] = [true, false].map(old => { const e = el('button'); e.type = 'button'; if (old) e.textContent = '0.9.0'; else e.append(...both({ en: 'New', he: 'חדשה' })); e.onclick = () => start(t.id, old, playing && playing.id == t.id ? audio.currentTime : 0); ab.append(e); return e; });
  info.append(h, p); li.append(play, info, ab, line); $('pairs').append(li); play.onclick = () => toggle(t.id, playing && playing.id == t.id ? playing.old : false); tune(line, t); seekable(line, () => t.id);
  return { t, li, play, a, b, line };
});

function show() {
  const t = current(), on = playing && !audio.paused, here = playing && playing.id == t.id, say = on => on ? { en: 'Pause', he: 'השהיה' }[lang()] : { en: 'Play', he: 'ניגון' }[lang()];
  $('title').textContent = t.title[lang()]; $('character').textContent = t.character[lang()]; $('end').textContent = clock(t.length);
  $('play').innerHTML = SHAPES[here && on ? 'pause' : 'play']; $('play').setAttribute('aria-label', say(here && on)); $('tune').setAttribute('aria-label', { en: 'Position', he: 'מיקום' }[lang()]);
  [...$('choices').children].forEach((b, i) => b.setAttribute('aria-pressed', i == chosen.feed));
  for (const r of rows) { const mine = playing && playing.id == r.t.id; r.li.className = mine ? 'on' : ''; r.play.innerHTML = SHAPES[mine && on ? 'pause' : 'play']; r.play.setAttribute('aria-label', `${say(mine && on)}: ${r.t.style[lang()]}`);
    r.a.setAttribute('aria-pressed', !!mine && playing.old); r.b.setAttribute('aria-pressed', !mine || !playing.old); r.line.style.visibility = mine && playing.old ? 'hidden' : ''; }
  for (const i of document.querySelectorAll('[data-shot]')) { const src = `img/${i.dataset.shot}-${lang()}.webp`; if (i.getAttribute('src') != src) i.src = src; }
  for (const a of document.querySelectorAll('[href^="app/"]')) a.setAttribute('href', 'app/?lang=' + lang());
}
function progress() {
  if (!playing) return; const q = audio.duration ? audio.currentTime / audio.duration : 0, t = current();
  if (playing.id == t.id) { at($('tune'), q); $('now').textContent = clock(audio.currentTime); $('tune').setAttribute('aria-valuemax', Math.round(t.length)); $('tune').setAttribute('aria-valuenow', Math.round(audio.currentTime)); } else { at($('tune'), 0); $('now').textContent = '0:00'; }
  for (const r of rows) at(r.line, playing.id == r.t.id && !playing.old ? q : 0);
}
for (const e of ['play', 'pause']) audio.addEventListener(e, show); audio.addEventListener('timeupdate', progress);
audio.addEventListener('ended', () => { if (playing && by(playing.id).kind == 'feed') $('next').click(); else show(); });

$('shelf').innerHTML = DATA.shelf.map(art).join('');
/** Sixteen still pictures, painted one after another by one hidden wall once the section comes near. */
const panes = Object.entries(DATA.worlds).map(([key, w]) => { const b = el('button'), c = el('canvas'), n = el('span', 'n'); c.width = 480; c.height = 320; b.type = 'button'; b.style.setProperty('--c', w.shade); n.append(...both(w.name)); b.append(c, n); b.onclick = () => light(key); $('windows').append(b); return { key, c }; });
async function paint() {
  const w = new Wall(el('canvas')); if (!w.gl) return; w.canvas.width = 480; w.canvas.height = 320; const calm = { time: 41, flow: 41, level: [.6, .6, .42, .42, .6, .6] };
  for (const { key, c } of panes) { if (!await w.enter(key)) return; w.draw(calm, { seed: 23, dust: .5, zoom: 1.12, flip: false, centre: .5, tilt: .34, spread: 1.25, across: .62, calm: 9 }); c.getContext('2d').drawImage(w.canvas, 0, 0); await new Promise(requestAnimationFrame); }
  w.gl.getExtension('WEBGL_lose_context')?.loseContext();
}
const near = new IntersectionObserver(e => { if (e.some(x => x.isIntersecting)) { near.disconnect(); paint(); } }, { rootMargin: '600px' }); near.observe($('windows'));

$('lang').onclick = () => { const he = lang() == 'en'; root.lang = he ? 'he' : 'en'; root.dir = he ? 'rtl' : 'ltr'; history.replaceState(null, '', '?lang=' + root.lang + location.hash); light(room, true); show(); };
const veil = () => root.style.setProperty('--veil', Math.min(.8, Math.max(0, scrollY / innerHeight * 1.15 - .1)).toFixed(3)); addEventListener('scroll', veil, { passive: true });
let before = 0, rest = 0;
function frame(now) {
  requestAnimationFrame(frame); if (document.hidden || now - before < 32) return; const dt = Math.min(.1, (now - before) / 1000); before = now;
  rest = audio.paused ? rest + dt : 0; if (still.matches || rest > 24) return;            // comes to rest a while after the music, as in the app
  air.step(dt * Math.min(1, (24 - rest) / 5), levels()); walls[front].draw(air, view()); if (now < fading) walls[1 - front].draw(air, view());
}
addEventListener('resize', () => { size(); walls[front].draw(air, view()); });
size(); pick(); veil(); light(current().light).then(() => requestAnimationFrame(frame));
}
