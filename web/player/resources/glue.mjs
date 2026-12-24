// What the player's worker asks of the browser: messages, recordings, files. The rest of it is Kotlin, in src.

import './count.mjs';

let memory, onText, onArrived, onWait = () => {}, onReach = () => {}, onStale = () => {}, early = [];
export const start = (m, text, arrived, wait, reach, stale) => { memory = m; onText = text; onArrived = arrived; onWait = wait; onReach = reach; onStale = stale; const e = early; early = null; e.forEach(take); };
const RATE = 44100, line = () => ({ port: null, ring: null, on: false, sent: 0, played: 0, going: false, at: 0, flushes: 0, unheard: 0 }), lines = { music: line(), sample: line() };
const take = d => {
  if (typeof d === 'string') return onText(d);
  const l = lines[d.name]; if (!l) return;
  if (d.ring) return void Object.assign(l, line(), { state: new Int32Array(d.ring, 0, 8), gains: new Float32Array(d.ring, 0, 8), ring: new Int16Array(d.ring, 32) });
  Object.assign(l, line(), { port: d.port });
  // A count from before the last flush says nothing about what was sent since.
  d.port.onmessage = ({ data }) => { l.unheard = 0; if (data.flushes === l.flushes) { l.played = data.played; l.going = data.going; l.at = data.at; } };
};
self.onmessage = e => early ? early.push(e.data) : take(e.data);
export const tell = t => postMessage(t);

// ---- sound ----

// The places in a ring: see speaker.mjs. Without one the music is sent in blocks.
const WRITTEN = 0, PLAYED = 1, FROM = 2, FLUSHES = 3, ON = 4, WORDS = 5, GAIN = 6;
const SAFARI = /AppleWebKit/.test(navigator.userAgent) && !/Chrom|Android/.test(navigator.userAgent);
/** Seconds of music that the speaker should have at least. In Safari whatever is sent waits for the thread that draws the page, and now and then the worker does. */
export const least = () => !SAFARI ? .5 : lines.music.ring ? 1 : 1.5;

export const pcm = (name, at, frames) => {
  const l = lines[name], b = new Int16Array(memory.buffer, at, 2 * frames);
  if (l.ring) {
    const to = 2 * (l.sent & (l.ring.length / 2 - 1)), n = Math.min(b.length, l.ring.length - to);
    l.ring.set(b.subarray(0, n), to); l.ring.set(b.subarray(n)); l.sent += frames; Atomics.store(l.state, WRITTEN, l.sent);
  } else { const c = b.slice(); l.sent += frames; l.port?.postMessage(c, [c.buffer]); }
};
/**
 * What the speaker still has. Its last word about that may be old: none gets in here during a long step, and Firefox then hands them on one at a time. So
 * each says when it was spoken, and the time since counts as played. A speaker that has been shut says nothing at all, however often we listen.
 */
let turn = false;
export const pending = name => {
  if (lines[name].ring) { const l = lines[name]; return Math.min(l.sent - l.from, (l.sent - Atomics.load(l.state, PLAYED)) | 0); }
  if (!turn) { turn = true; for (const n in lines) lines[n].unheard++; setTimeout(() => { turn = false; }); }
  const l = lines[name], now = Date.now();
  if (l.on && l.going && l.unheard < 10) l.played = Math.min(l.sent, l.played + Math.max(0, now - l.at) * RATE / 1000);
  l.at = now; return Math.round(l.sent - l.played);
};
/** on, gain, flush, and nothing else: see worklet.js. */
export const control = (name, what, x) => {
  const l = lines[name];
  if (l.ring) {
    if (what === 'flush') { l.from = l.sent; Atomics.store(l.state, FROM, l.sent); Atomics.add(l.state, FLUSHES, 1); }
    if (what === 'on') { Atomics.store(l.state, ON, x ? 1 : 0); Atomics.add(l.state, WORDS, 1); }
    if (what === 'gain') l.gains[GAIN] = x;
    return;
  }
  if (what === 'flush') { l.sent = l.played = 0; l.flushes++; l.at = Date.now(); } if (what === 'on') { l.on = l.going = x; l.at = Date.now(); }
  l.port?.postMessage({ [what]: x });
};

const bell = new MessageChannel(), waiting = [];
bell.port1.onmessage = () => waiting.shift()();
/** Lets messages in. A timer costs four milliseconds, a message to oneself nothing; but in Safari even that one waits for the thread that draws the page. */
export const breathe = SAFARI ? f => { setTimeout(f); } : f => { waiting.push(f); bell.port2.postMessage(0); };
/** Milliseconds of work between two breaths. */
export const stint = () => SAFARI ? 24 : 12;

// ---- recordings: in memory, else on this device, else from the server, in pieces ----

const PIECE = 65536, MOST = 96 << 20, RUN = 8, LINES = 8;
let base = '', sizes = {}, made = 2166136261, heads = new Map(), held = 0, disk = null;
const kept = new Map(), flying = new Map();

export const packs = url => { base = url; };
export const size = name => sizes[name] ?? -1;
/** The directory of a pack, which is always here. */
export const headSize = name => heads.get(name)?.length ?? 0;

// ---- the way to the server ----

let failing = 0, told = true;
const wait = ms => new Promise(f => { const end = () => { clearTimeout(t); removeEventListener('online', end); f(); }, t = setTimeout(end, ms); addEventListener('online', end); });
/** Asks until there is an answer: music that lacks an instrument is worse than music that waits. [rest] is told when it waits between two tries, and when that is over. */
const insist = async (ask, rest = () => { }) => {
  for (let go = 0; ; go++) try {
    const r = await ask(); failing = 0; if (!told) { told = true; onReach(true); } return r;
  } catch (e) {
    if (e === GONE) { onStale(); return null; }
    // One slow answer is not worth a word; a line that has been dead for some seconds is.
    failing ||= Date.now() - (e.quiet ?? 0); if (told && Date.now() - failing > 4000) { told = false; onReach(false); }
    rest(true); await wait(Math.min(5000, 300 * 3 ** go)); rest(false);
  }
};
/** Bytes that the line brings in a millisecond while something is under way, as far as that matters for [fits]. Not known in the beginning. */
let rate = 0, came = 0, since = 0;
const arrived = n => {
  const now = performance.now(), ms = now - since; came += n; if (ms < 200) return;
  const at = Math.min(came / ms, 3000); rate = rate ? rate + (at - rate) * (1 - Math.exp(-ms / 2000)) : at; came = 0; since = now;
};
/**
 * Some lines swallow everything and never say that they failed. After ten seconds without a single byte an answer counts as one that will not come, or after
 * thirty if others do bring some, because on a slow line they come one after the other. Only seconds count in which this worker had time to read what came.
 */
const QUIET = 10, flights = new Set(); let second = 0, heard = 0, beat = 0;
const look = () => { second++; for (const f of flights) { const all = second - Math.max(f.heard, heard); if (all >= QUIET || second - f.heard >= 3 * QUIET) { f.quiet = 1000 * all + 1; f.stop.abort(); } } };
/** An answer and all of its bytes, if it is the one that was hoped for. On a slow line it may take its time. */
const load = async (url, headers) => {
  const f = { heard: second, quiet: 0, stop: new AbortController() };
  if (!flights.size) { came = 0; since = performance.now(); beat = setInterval(look, 1000); }
  flights.add(f);
  try {
    const r = await fetch(url, { headers, signal: f.stop.signal }), parts = []; let n = 0;
    if (r.status === (headers ? 206 : 200)) for (const from = r.body.getReader(); ;) { const { done, value } = await from.read(); if (done) break; f.heard = heard = second; parts.push(value); n += value.length; arrived(value.length); }
    const all = new Uint8Array(n); n = 0; for (const x of parts) { all.set(x, n); n += x.length; }
    return [r, all];
  } catch (e) { throw f.quiet ? Object.assign(new Error('quiet ' + url), { quiet: f.quiet }) : e; } finally { flights.delete(f); if (!flights.size) clearInterval(beat); }
};
/** What the server has now is not what this page was made with. Its bytes would be noise. */
const GONE = new Error('other recordings');
const whole = (name, range) => { if (+range?.split('/')[1] !== sizes[name]) throw GONE; };

/** All directories of all packs in one file, so that no instrument has to be asked for on its own: name, length of the directory, length of the pack. */
export const loadHeads = async (writes, done) => {
  const all = await insist(async () => { const [r, b] = await load(new URL('heads.bin', import.meta.url)); if (r.status === 404) throw GONE; if (r.status !== 200) throw new Error(r.status); return b; });
  if (!all) return;
  let at = 4 + new DataView(all.buffer).getUint32(0, true);
  for (const [name, n, size] of JSON.parse(new TextDecoder().decode(all.subarray(4, at)))) { heads.set(name, all.subarray(at, at + n)); sizes[name] = size; at += n; }
  for (const b of all) made = Math.imul(made ^ b, 16777619);
  disk = await openDisk(writes); done();
};

const key = (name, i) => name + '/' + i;
const keep = (name, i, bytes) => {
  const k = key(name, i); if (kept.has(k)) return;
  kept.set(k, bytes); held += bytes.length;
  for (const [old, b] of kept) { if (held <= MOST) break; kept.delete(old); held -= b.length; }
};
const here = (name, i) => {
  const k = key(name, i); let b = kept.get(k);
  if (b) { kept.delete(k); kept.set(k, b); return b; }
  b = disk?.get(name, i); if (b) keep(name, i, b);
  return b;
};

/** Now, whatever it takes. Only for what nobody foresaw: the speaker is given some seconds of music first, because everything stands still meanwhile. */
const fetchNow = (name, i) => {
  onWait();
  const from = i * PIECE, to = Math.min(sizes[name], from + PIECE) - 1; console.warn('late', name, i);
  for (let go = 0; go < 3; go++) try {
    const x = new XMLHttpRequest(); x.open('GET', base + name + '.ssp', false); x.setRequestHeader('Range', `bytes=${from}-${to}`); x.responseType = 'arraybuffer'; x.timeout = 5000; x.send();
    if (x.status !== 206) continue;
    whole(name, x.getResponseHeader('content-range')); const b = new Uint8Array(x.response); keep(name, i, b); disk?.put(name, i, b); return b;
  } catch (e) { }
  return null;
};

export const read = (name, at, into, n) => {
  const out = new Uint8Array(memory.buffer, into, n), head = heads.get(name);
  if (head && at + n <= head.length) { out.set(head.subarray(at, at + n)); return true; }
  let ok = true;
  for (let done = 0; done < n;) {
    const p = at + done, i = Math.floor(p / PIECE), o = p - i * PIECE, m = Math.min(n - done, PIECE - o), b = here(name, i) ?? fetchNow(name, i);
    if (b) out.set(b.subarray(o, o + m), done); else { out.fill(0, done, done + m); ok = false; }
    done += m;
  }
  return ok;
};

const queue = [], asked = new Map(); let busy = 0, under = 0;
/** What is under way shares the line with whatever is wanted at once, and cannot be overtaken. So on a slow line there is no more of it than comes in two seconds. */
const fits = job => busy < LINES && (busy < 2 || !rate || under + job.size <= rate * 2000);
const pull = () => { while (queue.length && fits(queue[0])) { const job = queue.shift(); busy++; under += job.size; job().finally(() => { busy--; under -= job.size; pull(); }); } };
/** Puts what these have asked for in front. What is under way stays under way. */
export const sooner = ids => { const first = new Set(ids.split('|').flatMap(id => asked.get(+id) ?? [])); queue.sort((a, b) => first.has(b) - first.has(a)); };
const fetchRun = (name, from, to) => { let job; const p = new Promise(ok => { // pieces from..to
  const a = from * PIECE, z = Math.min(sizes[name], (to + 1) * PIECE);
  queue.push(job = async () => {
    const all = await insist(async () => {
      const [r, b] = await load(base + name + '.ssp', { Range: `bytes=${a}-${z - 1}` });
      if (r.status === 404 || r.status === 416) throw GONE;
      if (r.status !== 206) throw new Error(name + ' ' + r.status);
      whole(name, r.headers.get('content-range'));
      if (b.length !== z - a) throw new Error('short ' + name); return b;
      // One recording that the server refuses again and again must not keep the others from coming.
    }, off => { busy += off ? -1 : 1; under += off ? -job.size : job.size; if (off) pull(); });
    if (!all) return ok(false);
    for (let i = from; i <= to; i++) { const b = all.slice((i - from) * PIECE, (i - from + 1) * PIECE); keep(name, i, b); disk?.put(name, i, b); }
    ok(true);
  });
  job.size = z - a;
}); p.job = job; pull(); return p; };

/** [list] is name, position, bytes, name, ... Answers with [id] once all of it is here. */
export const want = (id, list) => {
  const need = new Map(), parts = list.split('|'), jobs = [];
  for (let k = 0; k + 2 < parts.length; k += 3) {
    const name = parts[k], at = +parts[k + 1], end = Math.min(sizes[name], at + +parts[k + 2]);
    for (let i = Math.floor(at / PIECE); i * PIECE < end; i++) { if (!need.has(name)) need.set(name, new Set()); need.get(name).add(i); }
  }
  for (const [name, set] of need) {
    let run = [];
    const close = () => { if (!run.length) return; const p = fetchRun(name, run[0], run.at(-1)); for (const i of run) { flying.set(key(name, i), p); } const mine = run; p.then(() => { for (const i of mine) flying.delete(key(name, i)); }); jobs.push(p); run = []; };
    for (const i of [...set].sort((a, b) => a - b)) {
      if (here(name, i)) { close(); continue; }
      const f = flying.get(key(name, i)); if (f) { close(); jobs.push(f); continue; }
      if (run.length && (run.at(-1) !== i - 1 || run.length === RUN)) close();
      run.push(i);
    }
    close();
  }
  if (!jobs.length) return true;
  asked.set(id, jobs.map(p => p.job)); Promise.all(jobs).then(r => { asked.delete(id); onArrived(id, r.every(Boolean)); });
  return false;
};

// ---- this device ----

/**
 * One file with all pieces in the order in which they came, and a map that says for each piece its place in that file, counted from 1, and its checksum.
 * Both are written at once, without waiting for the disk: what an empty battery leaves half written does not match its checksum and is fetched again.
 * Only the player [writes]. The worker that makes files reads along, in browsers that let two have a file open.
 */
const openDisk = async writes => {
  try {
    if (!navigator.storage?.getDirectory) return null;
    const root = await (await navigator.storage.getDirectory()).getDirectoryHandle('packs', { create: true });
    // A tab that has just handed over may still hold the files for a moment.
    const file = async name => { const f = await root.getFileHandle(name, { create: true }); for (let go = 0; ; go++) try { return await f.createSyncAccessHandle({ mode: 'readwrite-unsafe' }); } catch (e) { if (!writes || go === 5) throw e; await wait(200); } };
    const map = await file('map'), data = await file('pieces'), first = {};
    const total = Object.keys(sizes).sort().reduce((n, x) => { first[x] = n; return n + Math.ceil(sizes[x] / PIECE); }, 0), have = new Uint32Array(2 * total);
    // A new set of recordings makes the old ones worthless.
    const stamp = new Uint32Array([1, made, total, PIECE]), was = new Uint32Array(4); let used = 0, full = false;
    if (map.getSize() === 16 + 8 * total && map.read(was, { at: 0 }) === 16 && was.every((x, i) => x === stamp[i])) { map.read(have, { at: 16 }); for (let i = 0; i < have.length; i += 2) used = Math.max(used, have[i]); }
    else if (writes) { map.truncate(0); data.truncate(0); map.write(have, { at: 16 }); map.write(stamp, { at: 0 }); }
    else return null;
    if (SAFARI && writes) roomy(data);
    return {
      get(name, i) {
        const at = 2 * (first[name] + i); if (!have[at] && !writes) map.read(have.subarray(at, at + 2), { at: 16 + 4 * at });
        if (!have[at]) return null;
        const b = new Uint8Array(Math.min(PIECE, sizes[name] - i * PIECE));
        if (data.read(b, { at: (have[at] - 1) * PIECE }) === b.length && sum(b) === have[at + 1]) return b;
        have[at] = 0; return null;
      },
      put(name, i, b) {
        const at = 2 * (first[name] + i); if (!writes || full || have[at]) return;
        try {
          if (data.write(b, { at: used * PIECE }) !== b.length) throw new Error('short');
          have[at] = ++used; have[at + 1] = sum(b); map.write(have.subarray(at, at + 2), { at: 16 + 4 * at });
        } catch (e) { full = true; }
      },
    };
  } catch (e) { return null; }
};
/**
 * When a file outgrows the room that Safari has given it, the next write waits until the thread that draws the page has asked for more, and the music waits
 * with it. So the file gets much more than it needs before there is any music.
 */
const roomy = f => { const n = f.getSize(); for (const more of [256, 64, 16]) try { f.truncate(n + more * 2 ** 20); return f.truncate(n); } catch (e) { } };
const sum = b => { const w = new Uint32Array(b.buffer, b.byteOffset, b.length >> 2); let h = 2166136261; for (let i = 0; i < w.length; i++) h = Math.imul(h ^ w[i], 16777619); return h >>> 0; };
export const hasDisk = () => !!disk;

// ---- files that are being made ----

const making = new Map();
/** Goes to the browser's own disk. That takes a moment to open, and some browsers have none: until then, or for good, the file is kept in memory. */
export const fileOpen = (id, name) => {
  const f = { name, disk: null, parts: [], failed: null, done: false }; making.set(id, f);
  (async () => {
    const d = await (await navigator.storage.getDirectory()).getDirectoryHandle('exports', { create: true });
    const h = await (await d.getFileHandle(name, { create: true })).createSyncAccessHandle();
    if (f.done) return h.close();
    h.truncate(0);
    try { for (const [at, b] of f.parts) if (h.write(b, { at }) !== b.length) throw new Error('no space'); } catch (e) { f.failed = e; }
    f.parts = null; f.disk = h;
  })().catch(() => { });
};
export const fileWrite = (id, at, from, n) => {
  const f = making.get(id), b = new Uint8Array(memory.buffer, from, n);
  try {
    if (f.failed) return false;
    if (f.disk) return f.disk.write(b, { at }) === n;
    const old = f.parts.find(([o, p]) => at >= o && at + n <= o + p.length); if (old) old[1].set(b, at - old[0]); else f.parts.push([at, b.slice()]);
    return true;
  } catch (e) { return false; }
};
/** Where the page finds it: on the disk under exports/, or in memory. */
export const fileClose = (id, mime) => {
  const f = making.get(id); making.delete(id); f.done = true;
  if (f.disk) { f.disk.flush(); f.disk.close(); return 'exports/' + f.name; }
  return URL.createObjectURL(new Blob(f.parts.map(p => p[1]), { type: mime }));
};
