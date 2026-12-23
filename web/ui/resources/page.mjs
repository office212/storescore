// What the screens ask of the browser. The names are those of WebPage.kt.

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

export const language = () => navigator.language || 'en';
export const clock24 = () => { const h = new Intl.DateTimeFormat(undefined, { hour: 'numeric' }).resolvedOptions().hourCycle; return h !== 'h12' && h !== 'h11'; };
export const still = () => matchMedia('(prefers-reduced-motion: reduce)').matches;
const place = 'storescore.';
export const kept = name => { try { return localStorage.getItem(place + name); } catch (e) { return null; } };
export const keep = (name, text) => { try { localStorage.setItem(place + name, text); return true; } catch (e) { console.warn('not saved', e); return false; } };
export const leaving = f => { addEventListener('pagehide', f); document.addEventListener('visibilitychange', () => { if (document.hidden) f(); }); };
export const seen = f => document.addEventListener('visibilitychange', () => f(!document.hidden));

// ---- the speaker, and the worker that feeds it ----

let speaker, worker, onShut = () => { };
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
export const ask = text => worker ? worker.postMessage(text) : early.push(text);
let sizes = null;
const near = path => new URL(path, import.meta.url).href, packs = new URL('packs/', location.href).href;
const first = async (library, session, safe, play) => JSON.stringify({ type: 'start', library, session, packs, sizes: sizes ??= await (await fetch(packs + 'packs.json')).json(), safe, play });
let book = '{}';

export const music = async (library, session, safe, hear) => {
  book = library;
  speaker = context(); speaker.onstatechange = told; told();
  await speaker.audioWorklet.addModule(near('player/worklet.js'));
  const w = new Worker(near('player/worker.mjs'), { type: 'module' });
  w.onmessage = e => hear(e.data);
  w.onerror = e => console.error('player', e.message);
  for (const name of ['music', 'sample']) {
    const n = new AudioWorkletNode(speaker, 'storescore-line', { numberOfInputs: 0, outputChannelCount: [2] }), c = new MessageChannel();
    n.connect(speaker.destination); n.port.postMessage({ port: c.port1 }, [c.port1]); w.postMessage({ name, port: c.port2 }, [c.port2]);
  }
  w.postMessage(await first(library, session ?? null, safe, true));
  worker = w; for (const t of early.splice(0)) w.postMessage(t);
};

let helper = null;
export const help = (text, hear) => {
  if (!helper) { const w = helper = { w: new Worker(near('player/worker.mjs'), { type: 'module' }) }; w.w.onmessage = e => { if (helper === w) hear(e.data); }; w.w.onerror = e => console.error('helper', e.message); w.ready = first(kept('library') ?? '{}', null, false, false).then(t => w.w.postMessage(t)); }
  const h = helper; h.ready.then(() => h.w.postMessage(text));
};
export const helpAway = () => { helper?.w.terminate(); helper = null; };

// ---- the screen ----

let lock = null, wanted = 0;
const hold = async () => { try { if (wanted && !lock && !document.hidden) { lock = await navigator.wakeLock.request('screen'); lock.addEventListener('release', () => { lock = null; }); } } catch (e) { } };
export const screenOn = on => { wanted += on ? 1 : -1; if (wanted) hold(); else { lock?.release(); lock = null; } };
document.addEventListener('visibilitychange', hold);
export const whole = on => { try { if (on) document.documentElement.requestFullscreen?.()?.catch(() => { }); else if (document.fullscreenElement) document.exitFullscreen(); } catch (e) { } };
export const title = t => { document.title = t; };
export const setLanguage = (l, rtl) => { document.documentElement.lang = l; document.documentElement.dir = rtl ? 'rtl' : 'ltr'; };
/** Only keys that nothing on the page has used. */
export const keys = f => addEventListener('keydown', e => { if (!e.defaultPrevented && !e.repeat && !e.ctrlKey && !e.metaKey && !e.altKey && f(e.key)) e.preventDefault(); });
export const ready = () => requestAnimationFrame(() => requestAnimationFrame(() => document.getElementById('hello')?.remove()));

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
