// What the screens ask of the browser. The names are those of WebPage.kt.

import { lay } from './player/speaker.mjs';
import './player/count.mjs';
export { reader, readerSoon } from './reader.mjs';
let memory;
export const start = m => { memory = m; };
const bytes = (at, n) => new Uint8Array(memory.buffer, at, n);

// ---- app.bin: fonts, light, drawings and words ----

const files = new Map();
export const load = async url => {
  const r = await fetch(url); if (!r.ok) throw new Error('app.bin ' + r.status);
  const all = new Uint8Array(await r.arrayBuffer()), n = new DataView(all.buffer).getUint32(0, true); let at = 4 + n;
  for (const l of new TextDecoder().decode(all.subarray(4, at)).split('\n')) { const [name, size] = l.split('\t'); files.set(name, all.subarray(at, at + +size)); at += +size; }
};
export const size = name => files.get(name)?.length ?? -1;
export const read = (name, into) => { const f = files.get(name); bytes(into, f.length).set(f); };

// ---- the person and the device ----

/** On a Linux that was given no language, some browsers say "C", which dates and numbers cannot live with. */
export const language = () => { try { return new Intl.Locale(navigator.language).toString(); } catch (e) { return 'en'; } };
/** A link to a certain piece keeps it, so that the page can be loaded again and passed on. */
export const wished = () => {
  const u = new URL(location.href), l = u.searchParams.get('lang');
  if (l) history.replaceState(null, '', location.pathname + '?'.concat(u.search.slice(1).split('&').filter(p => !p.startsWith('lang=')).join('&')).replace(/^\?$/, '') + location.hash);
  return l ?? '';
};
export const query = () => location.search.slice(1);
export const plain = () => { if (location.search) history.replaceState(null, '', location.pathname + location.hash); };
export const copy = text => { navigator.clipboard?.writeText(text).catch(e => console.warn('not copied', e)); };
export const android = () => /Android/.test(navigator.userAgent);
export const openApp = q => {
  const home = new URL('../#download', location.href).href;
  location.href = `intent://open?${q}#Intent;scheme=storescore;package=com.storescore.app;S.browser_fallback_url=${encodeURIComponent(home)};end`;
};
export const clock24 = () => { const h = new Intl.DateTimeFormat(undefined, { hour: 'numeric' }).resolvedOptions().hourCycle; return h !== 'h12' && h !== 'h11'; };
export const still = () => matchMedia('(prefers-reduced-motion: reduce)').matches;
const place = 'storescore.';
export const kept = name => { try { return localStorage.getItem(place + name); } catch (e) { return null; } };
export const keep = (name, text) => { try { localStorage.setItem(place + name, text); return true; } catch (e) { console.warn('not saved', e); return false; } };
export const leaving = f => { addEventListener('pagehide', f); document.addEventListener('visibilitychange', () => { if (document.hidden) f(); }); };
export const seen = f => document.addEventListener('visibilitychange', () => f(!document.hidden));

// ---- the speaker, and the worker that feeds it ----

let speaker, worker, line, onShut = () => { };
const context = () => {
  try { navigator.audioSession.type = 'playback'; } catch (e) { } // an iPhone set to silent still plays music
  return new AudioContext({ sampleRate: 44100, latencyHint: 'playback' });
};
const told = () => onShut(speaker.state !== 'running');
export const shut = f => { onShut = f; if (speaker) told(); };
// Any touch opens the speaker, also after the system has shut it: a phone call on a phone, another output on a computer.
const touch = () => { if (speaker && speaker.state !== 'running') speaker.resume().catch(() => { }); };
for (const e of ['pointerdown', 'pointerup', 'touchend', 'keydown', 'click']) addEventListener(e, touch, { capture: true, passive: true });

const early = [];
/** Pause is heard at once, whatever the worker is busy with. */
export const quiet = on => line?.port.postMessage({ hold: on });
export const ask = text => worker ? worker.postMessage(text) : early.push(text);
const near = path => new URL(path, import.meta.url).href, packs = new URL('packs/', location.href).href;
const first = (library, session, safe, play) => JSON.stringify({ type: 'start', library, session, packs, safe, play });

export const music = async (library, session, safe, hear) => {
  speaker = context(); speaker.onstatechange = told; told();
  const w = new Worker(near('player/worker.mjs'), { type: 'module' });
  w.onmessage = e => hear(e.data);
  w.onerror = e => console.error('player', e.message);
  line = (await lay(speaker, w)).music;
  w.postMessage(first(library, session ?? null, safe, true));
  worker = w; for (const t of early.splice(0)) w.postMessage(t);
  // Asks the browser not to throw the recordings away when space gets short. Firefox would put that question to the person, the others decide by themselves.
  if (!/firefox/i.test(navigator.userAgent)) navigator.storage?.persist?.().catch(() => { });
};

let helper = null;
export const help = (text, hear) => {
  if (!helper) {
    const w = helper = new Worker(near('player/worker.mjs'), { type: 'module' });
    w.onmessage = e => { if (helper === w) hear(e.data); }; w.onerror = e => console.error('helper', e.message);
    w.postMessage(first(kept('library') ?? '{}', null, false, false));
  }
  helper.postMessage(text);
};
export const helpAway = () => { helper?.terminate(); helper = null; };

// ---- keys of the keyboard, of headphones and of the lock screen ----

let hush = null, sounding = false, press = () => { };
/**
 * A page that computes its sound does not count as a player. A silent recording beside it does: the system then shows the piece, passes its keys on, and
 * lets a page in the background live.
 */
const silence = () => {
  const n = 80000, b = new Uint8Array(44 + n).fill(128), v = new DataView(b.buffer), put = (at, s) => { for (let i = 0; i < s.length; i++) b[at + i] = s.charCodeAt(i); };
  put(0, 'RIFF'); v.setUint32(4, 36 + n, true); put(8, 'WAVEfmt '); v.setUint32(16, 16, true); v.setUint16(20, 1, true); v.setUint16(22, 1, true); v.setUint32(24, 8000, true); v.setUint32(28, 8000, true); v.setUint16(32, 1, true); v.setUint16(34, 8, true); put(36, 'data'); v.setUint32(40, n, true);
  const a = new Audio(URL.createObjectURL(new Blob([b], { type: 'audio/wav' }))); a.loop = true;
  // The system stops it for a phone call, and lets it go on afterwards. The music does the same.
  // Both come a moment late. What has changed again meanwhile was our own doing, such as a start before the player has said its first word.
  a.onpause = () => { if (sounding && a.paused) press('pause'); }; a.onplay = () => { if (!sounding && !a.paused) press('play'); };
  return a;
};
export const media = (name, text, on) => {
  sounding = on;
  if (on) { hush ??= silence(); if (hush.paused) hush.play().catch(() => { }); } else if (hush && !hush.paused) hush.pause();
  const m = navigator.mediaSession; if (!m) return;
  m.metadata = name ? new MediaMetadata({ title: name, artist: text, album: 'StoreScore', artwork: [{ src: near('icon.png'), sizes: '512x512', type: 'image/png' }] }) : null;
  m.playbackState = !name ? 'none' : on ? 'playing' : 'paused';
};
let bar = null;
/** The system counts on by itself. It is told anew only where it would be wrong: after a jump, a pause, another piece. */
export const mediaPlace = (at, of, on) => {
  const now = performance.now() / 1000, guess = bar && bar.of === of && bar.on === on ? bar.at + (on ? now - bar.now : 0) : NaN;
  if (Math.abs(at - guess) < 1) return;
  bar = { at, of, on, now };
  try { navigator.mediaSession.setPositionState(of > 0 ? { duration: of, position: Math.min(Math.max(at, 0), of), playbackRate: 1 } : undefined); } catch (e) { }
};
/** Without the keys for ten seconds back and forward: an iPhone would show them where the key for the next piece is. */
export const mediaSeek = f => { try { navigator.mediaSession.setActionHandler('seekto', d => { if (!d.fastSeek && d.seekTime >= 0) f(d.seekTime); }); } catch (e) { } };
export const mediaKeys = f => { press = f; for (const k of ['play', 'pause', 'stop', 'nexttrack']) try { navigator.mediaSession.setActionHandler(k, () => f(k)); } catch (e) { } };

// ---- assistants ----

// Browsers with an AI assistant ask a page for its tools (WebMCP). The draft has changed its form twice, and each browser knows only one of them.
const answers = new Map(); let questions = 0;
export const assistants = (list, call) => {
  const ask = (name, input) => new Promise(yes => { const id = ++questions; answers.set(id, yes); call(id, name, JSON.stringify(input ?? {})); });
  const now = window.toolManager, before = document.modelContext ?? navigator.modelContext;
  if (!now?.registerTool && !before?.registerTool) return;
  for (const { name, title, description, inputSchema, reads } of JSON.parse(list)) try {
    const execute = input => ask(name, input);
    const said = now?.registerTool
      ? now.registerTool({ name, execute, naturalLanguageProperties: { title, description, inputSchema, outputSchema: { type: 'object' }, annotations: { effectHint: reads ? 'none' : 'modifies', outputTrustHint: 'trusted', audienceHint: 'user' } } })
      : before.registerTool({ name, title, description, inputSchema, annotations: { readOnlyHint: reads }, execute });
    said?.catch?.(e => console.warn('StoreScore: tool', name, String(e)));
  } catch (e) { console.warn('StoreScore: tool', name, String(e)); }
};
export const toolSaid = (id, text) => { answers.get(id)?.(JSON.parse(text)); answers.delete(id); };

// ---- new versions ----

const mine = new URL('.', import.meta.url).pathname.split('/').at(-2);
export const newer = f => {
  const look = async () => { try { const t = await (await fetch('./', { cache: 'no-store' })).text(); if (t.includes('open.mjs') && !t.includes(mine)) f(); } catch (e) { } };
  setInterval(look, 3 * 3600e3);
};
export const reload = () => location.reload();

// ---- the screen ----

let lock = null, wanted = 0;
const hold = async () => { try { if (wanted && !lock && !document.hidden) { lock = await navigator.wakeLock.request('screen'); lock.addEventListener('release', () => { lock = null; }); } } catch (e) { } };
export const screenOn = on => { wanted += on ? 1 : -1; if (wanted) hold(); else { lock?.release(); lock = null; } };
document.addEventListener('visibilitychange', hold);
export const whole = on => { try { if (on) document.documentElement.requestFullscreen?.()?.catch(() => { }); else if (document.fullscreenElement) document.exitFullscreen(); } catch (e) { } };
export const title = t => { document.title = t; };
export const setLanguage = (l, rtl) => { document.documentElement.lang = l; document.documentElement.dir = rtl ? 'rtl' : 'ltr'; };
/** Only keys that nothing on the page has used. Whoever is writing needs the space bar, but can still leave with Escape. */
export const keys = f => addEventListener('keydown', e => {
  const at = e.composedPath()[0], writing = /^(INPUT|TEXTAREA)$/.test(at.tagName) && at.type !== 'range';
  if (!e.defaultPrevented && !e.repeat && !e.ctrlKey && !e.metaKey && !e.altKey && (!writing || e.key === 'Escape') && f(e.key)) e.preventDefault();
});
let taken = false;
addEventListener('touchcancel', () => { taken = true; setTimeout(() => { taken = false; }); }, { capture: true, passive: true });
export const touchTaken = () => taken;
/** Whoever drags with a mouse may let go of it anywhere. The drawing hears only what happens over it, and would go on dragging. */
const letGo = () => {
  const c = document.getElementById('app').shadowRoot.querySelector('canvas');
  addEventListener('mouseup', e => { if (!e.composedPath().includes(c)) c.dispatchEvent(new MouseEvent('mouseup', e)); }, { capture: true });
};
export const ready = () => { mend(); letGo(); requestAnimationFrame(() => requestAnimationFrame(() => document.getElementById('hello')?.remove())); };
/**
 * A phone takes the graphics memory away from pages in the background. The browser gives it back to those that ask, and the screens start anew on it when
 * they are told a size. In between no new size may reach them. If it does not come back, or goes again and again, nobody shall look at an empty page.
 */
const mend = () => {
  const c = document.getElementById('app').shadowRoot.querySelector('canvas'); let lost = false, gone = false, seconds = 0, times = [];
  const tell = back => { if (gone === !back) return; gone = !back; dispatchEvent(new CustomEvent('picture', { detail: back })); };
  c.addEventListener('webglcontextlost', e => {
    e.preventDefault(); lost = true; seconds = 0; if (!document.hidden) times = [...times.filter(t => performance.now() - t < 30000), performance.now()]; if (times.length > 2) tell(false);
    const t = setInterval(() => { if (!lost) return clearInterval(t); if (!document.hidden && ++seconds > 4) tell(false); }, 1000);
  });
  c.addEventListener('webglcontextrestored', () => { lost = false; dispatchEvent(new Event('resize')); if (times.length < 3) tell(true); });
  addEventListener('resize', e => { if (lost) e.stopImmediatePropagation(); }, { capture: true });
};

// ---- files ----

export const room = f => (navigator.storage?.estimate?.() ?? Promise.resolve({})).then(e => f(e.quota ? e.quota - (e.usage ?? 0) : 2e9), () => f(2e9));
export const pdf = (name, at, n) => URL.createObjectURL(new Blob([bytes(at, n).slice()], { type: 'application/pdf' }));
const wait = ms => new Promise(f => setTimeout(f, ms));
const fetchFile = async (name, at, mime) => {
  if (!at.startsWith('exports/')) return new File([await (await fetch(at)).blob()], name, { type: mime });
  const d = await (await navigator.storage.getDirectory()).getDirectoryHandle('exports'); return new File([await (await d.getFileHandle(name)).getFile()], name, { type: mime });
};
export const give = async list => {
  const all = await Promise.all(list.split('\n').map(l => fetchFile(...l.split('\t'))));
  // A phone has a sheet for this; on a computer files belong in the folder for downloads.
  if (matchMedia('(pointer: coarse)').matches && navigator.canShare?.({ files: all })) try { return await navigator.share({ files: all }); } catch (e) { if (e.name === 'AbortError') return; }
  for (const f of all) { const a = document.createElement('a'); a.href = URL.createObjectURL(f); a.download = f.name; a.click(); setTimeout(() => URL.revokeObjectURL(a.href), 60000); await wait(400); }
};
export const forgetFiles = async () => { try { await (await navigator.storage.getDirectory()).removeEntry('exports', { recursive: true }); } catch (e) { } };
let packed;
export const deflate = async (at, n, then) => {
  packed = new Uint8Array(await new Response(new Blob([bytes(at, n).slice()]).stream().pipeThrough(new CompressionStream('deflate'))).arrayBuffer()); then(packed.length);
};
export const deflated = into => bytes(into, packed.length).set(packed);
