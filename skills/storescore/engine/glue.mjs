// What the engine asks of its surroundings, for Node: the same names as web/player/resources/glue.mjs has for a browser.
import { execFile, execFileSync } from 'node:child_process';
import { closeSync, existsSync, mkdirSync, openSync, readFileSync, readSync, renameSync, rmSync, statSync, writeFileSync, writeSync } from 'node:fs';
import { homedir, tmpdir } from 'node:os';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const HERE = dirname(fileURLToPath(import.meta.url)), PAGE = 'https://office212.github.io/storescore/app/packs/', CODE = 'https://github.com/office212/storescore';
const PIECE = 65536;
let memory, onText, onArrived;
export const listen = { told: () => { } };
export const say = o => onText(JSON.stringify(o));
export const start = (m, text, arrived) => { memory = m; onText = text; onArrived = arrived; };
export const tell = t => listen.told(JSON.parse(t));

// ---- nobody listens here ----

export const pcm = () => { }, pending = () => 0, least = () => 1, control = () => { }, hasDisk = () => false, packs = () => { }, sooner = () => { };
export const breathe = f => { setImmediate(f); }, stint = () => 50;

// ---- recordings: from a copy of the repository, from what was fetched before, from the page, or out of git ----

const heads = new Map(), sizes = {};
export const loadHeads = (writes, done) => {
  const all = readFileSync(join(HERE, 'heads.bin')); let at = 4 + all.readUInt32LE(0);
  for (const [name, n, size] of JSON.parse(all.toString('utf8', 4, at))) { heads.set(name, all.subarray(at, at + n)); sizes[name] = size; at += n; }
  setImmediate(done);
};
export const size = name => sizes[name] ?? -1;
export const headSize = name => heads.get(name)?.length ?? 0;

const place = p => { try { mkdirSync(p, { recursive: true }); return p; } catch (e) { return null; } };
const CACHE = place(process.env.STORESCORE_CACHE || join(homedir(), '.cache', 'storescore')) ?? place(join(tmpdir(), 'storescore'));
const open = new Map();
/** The whole pack as a file, if there is one of the right size: other recordings than those the engine knows would be noise. */
const local = name => {
  if (open.has(name)) return open.get(name);
  for (const f of [process.env.STORESCORE_PACKS, resolve(HERE, '../../../sounds/packs'), CACHE]) {
    const p = f && join(f, name + '.ssp');
    try { if (p && statSync(p).size === sizes[name]) { const d = openSync(p, 'r'); open.set(name, d); return d; } } catch (e) { }
  }
};
const kept = new Map(), at = (name, i) => join(CACHE, `${name}-${sizes[name]}`, String(i));
const here = (name, i) => {
  const k = name + '/' + i; let b = kept.get(k); if (b) return b;
  const long = Math.min(PIECE, sizes[name] - i * PIECE), d = local(name);
  if (d !== undefined) { b = Buffer.alloc(long); if (readSync(d, b, 0, long, i * PIECE) !== long) return null; } else try { b = readFileSync(at(name, i)); if (b.length !== long) return null; } catch (e) { return null; }
  kept.set(k, b); return b;
};

const run = (program, args, encoding = 'buffer') => new Promise((ok, no) => execFile(program, args, { encoding, maxBuffer: 1 << 28 }, (e, out) => e ? no(e) : ok(out)));
let fetched = 0; export const loaded = () => fetched;
/** curl knows the proxies of the places in which assistants work; the fetch of Node often does not. */
const get = async (url, from, to) => {
  const b = await run('curl', ['-sSfL', '--retry', '2', '--max-time', '120', '-r', `${from}-${to}`, url]).catch(async e => {
    if (e.code !== 'ENOENT') throw e;
    const r = await fetch(url, { headers: { Range: `bytes=${from}-${to}` } }); if (r.status !== 206) throw new Error(url + ' ' + r.status); return Buffer.from(await r.arrayBuffer());
  });
  if (b.length !== to - from + 1) throw new Error('short ' + url); fetched += b.length; return b;
};
/** Asked once for each pack: the last bytes are there, and none after them. */
const right = new Map(), sound = name => { if (!right.has(name)) right.set(name, get(PAGE + name + '.ssp', sizes[name] - 16, sizes[name] - 1).then(() => true, () => false)); return right.get(name); };

let copy;
/** Where the page cannot be reached, github.com often can. The pack then comes as a whole, out of this copy of the repository or a new one without files. */
const out = new Map(), whole = name => {
  if (!out.has(name)) out.set(name, (async () => {
    copy ??= (async () => {
      const mine = await run('git', ['-C', HERE, 'rev-parse', '--show-toplevel'], 'utf8').then(t => t.trim(), () => null);
      if (mine && await run('git', ['-C', mine, 'cat-file', '-t', 'HEAD:sounds/packs'], 'utf8').then(() => true, () => false)) return mine;
      const d = join(CACHE, 'repository'); if (!existsSync(join(d, '.git'))) await run('git', ['clone', '-q', '--depth', '1', '--filter=blob:none', '--no-checkout', CODE, d]); return d;
    })();
    const b = await run('git', ['-C', await copy, 'cat-file', 'blob', `HEAD:sounds/packs/${name}.ssp`]); if (b.length !== sizes[name]) throw new Error('other recordings: ' + name);
    fetched += b.length; const f = join(CACHE, name + '.ssp'); writeFileSync(f + '~', b); renameSync(f + '~', f);
  })());
  return out.get(name);
};
const flying = new Map();
const bring = (name, from, to) => {
  const job = (async () => {
    if (await sound(name)) try {
      const b = await get(PAGE + name + '.ssp', from * PIECE, Math.min(sizes[name], (to + 1) * PIECE) - 1); mkdirSync(join(CACHE, `${name}-${sizes[name]}`), { recursive: true });
      for (let i = from; i <= to; i++) { const p = b.subarray((i - from) * PIECE, (i - from + 1) * PIECE); kept.set(name + '/' + i, p); writeFileSync(at(name, i), p); }
      return true;
    } catch (e) { problem = e; }
    try { await whole(name); return true; } catch (e) { problem = e; return false; }
  })();
  for (let i = from; i <= to; i++) flying.set(name + '/' + i, job); return job;
};
export let problem = null;

let lines = 0; const queue = [], next = () => { while (lines < 8 && queue.length) { lines++; queue.shift()().finally(() => { lines--; next(); }); } };
/** [list] is name, position, bytes, name, ... Answers with [id] once all of it is here. */
export const want = (id, list) => {
  const need = new Map(), p = list.split('|'), jobs = new Set();
  for (let k = 0; k + 2 < p.length; k += 3) for (let i = Math.floor(p[k + 1] / PIECE), end = Math.min(sizes[p[k]], +p[k + 1] + +p[k + 2]); i * PIECE < end; i++) { if (!need.has(p[k])) need.set(p[k], new Set()); need.get(p[k]).add(i); }
  for (const [name, set] of need) {
    const all = [...set].sort((a, b) => a - b).filter(i => { if (here(name, i)) return false; const f = flying.get(name + '/' + i); if (f) jobs.add(f); return !f; });
    // One request for pieces that lie close together costs less than two.
    for (let a = 0, z; a < all.length; a = z + 1) { for (z = a; z + 1 < all.length && all[z + 1] - all[z] < 4 && all[z + 1] - all[a] < 32; z++); const [from, to] = [all[a], all[z]]; const job = new Promise(ok => queue.push(() => bring(name, from, to).then(ok))); for (let i = from; i <= to; i++) flying.set(name + '/' + i, job); jobs.add(job); }
  }
  next(); if (!jobs.size) return true;
  Promise.all(jobs).then(r => onArrived(id, r.every(Boolean))); return false;
};
/** Now, whatever it takes. Only for what nobody foresaw. */
const now = (name, i) => { try { return execFileSync('curl', ['-sSfL', '-r', `${i * PIECE}-${Math.min(sizes[name], (i + 1) * PIECE) - 1}`, PAGE + name + '.ssp']); } catch (e) { return null; } };
export const read = (name, from, into, n) => {
  const to = new Uint8Array(memory.buffer, into, n), head = heads.get(name);
  if (head && from + n <= head.length) { to.set(head.subarray(from, from + n)); return true; }
  for (let done = 0; done < n;) {
    const p = from + done, i = Math.floor(p / PIECE), o = p - i * PIECE, m = Math.min(n - done, PIECE - o), b = here(name, i) ?? now(name, i);
    if (!b) return false; to.set(b.subarray(o, o + m), done); done += m;
  }
  return true;
};

// ---- files that are being made ----

export const folder = { path: '.' };
const making = new Map();
export const fileOpen = (id, name) => { const path = resolve(folder.path, name); making.set(id, { path, file: openSync(path, 'w') }); };
export const fileWrite = (id, at, from, n) => { try { return writeSync(making.get(id).file, new Uint8Array(memory.buffer, from, n), 0, n, at) === n; } catch (e) { problem = e; return false; } };
export const fileClose = id => { const f = making.get(id); making.delete(id); closeSync(f.file); return f.path; };
export const forget = path => rmSync(path, { force: true });
