#!/usr/bin/env python3
"""Turns recordings into a sound pack (.ssp).

    python3 pack.py raw <raw folder with manifest.json> <packs folder>

The recipes in recipes.py call build() directly. See docs/SOUNDS.md for the format and the sources."""
import hashlib, json, math, os, struct, sys
import numpy as np
import codec, dsp
from dsp import SR

HELD = ('sustain', 'vibrato', 'tremolo')
ARTS = ('sustain', 'vibrato', 'tremolo', 'pluck', 'staccato', 'mute', 'release')
REF = 0.1   # every sample is stored with the gain that brings it to this K-weighted level
PLAYER = dict(vibCents=0.0, vibHz=5.3, vibDelayMs=300.0, vibAmp=0.0, releaseMs=140.0, glideMs=70.0, tremoloHz=11.0, scoopCents=0.0,
              attackMs=0.0, legatoMs=45.0, swell=1.0, layers=0.0)


class Skip(Exception): pass


def held(s, x, opt):
    """A bowed or blown note: attack, a long loop out of the steady part, and the real ending as a release sample."""
    o = max(0, dsp.onset(x, opt.get('down', 20), 2.5, opt.get('gap', 0.03)) - int(0.002 * SR)); x = x[:, o:]
    p = dsp.plateau(x)
    if p is None: raise Skip('no steady part')
    on, off, level = p
    if opt.get('catch'):
        # A slow, soft beginning would drag behind the beat: start where the tone is [catch] dB below its full level.
        e = dsp.db(dsp.env(x, 12, 64)); c = int(np.argmax(e > 20 * math.log10(level) - opt['catch'])) * 64; c = max(0, c - int(opt.get('fadeIn', 0.004) * SR * 0.7))
        x = x[:, c:]; o += c; on = max(0, on - c); off -= c
    full = on + int(0.03 * SR)
    if s.get('attack'): full = max(0, int(s['attack']) - o)
    a = on + int(opt.get('settle', 0.35) * SR); b = min(off - int(0.05 * SR), on + int(opt.get('maxLoopEnd', 4.6) * SR))
    if s.get('loop'): ls, le = s['loop'][0] - o, s['loop'][1] - o; r = 1.0
    else:
        f = dsp.find_loop(x, a, b, opt.get('loop', (1.6, 3.4)), opt.get('xf', 0.25)) if b - a > 0.6 * SR else None
        if f is None: raise Skip('no loop in %.2f s' % ((b - a) / SR))
        ls, le, r = f
    y, r = dsp.bake_loop(x, ls, le, opt.get('xf', 0.25)); y = dsp.fade(y, int(opt.get('fadeIn', 0.004) * SR))
    out = [dict(s, x=y, loop=ls, attack=min(full, ls), win=(full, min(full + 2 * SR, le)), note='loop %.2f+%.2f s r %.2f' % (ls / SR, (le - ls) / SR, r))]
    # The ending, when the player really stops inside the recording.
    e = dsp.db(dsp.env(x[:, off:], 15, 441)); lv = 20 * math.log10(level)
    if opt.get('endings', True) and s['art'] != 'tremolo' and len(e) > 12:
        low = np.where(e < lv - 26)[0]
        if len(low) and low[0] < 90:
            t = x[:, max(0, off - int(0.02 * SR)):off + int(min(len(e) * 441, SR * opt.get('tail', 0.9)))].copy()
            q = dsp.db(dsp.env(t, 15, 441)); k = np.where(q > lv - 56)[0]; t = t[:, :min(t.shape[1], (k[-1] + 4) * 441)]
            # A knock or a word after the note is louder than the note's own ending.
            if t.shape[1] > 2000 and np.abs(t).max() < 1.2 * np.abs(y).max(): out.append(dict(s, x=dsp.fade(t, int(0.012 * SR), int(0.35 * t.shape[1])), art='release', loop=None, attack=0, tied=True, note='ending'))
    return out


def struck(s, x, opt):
    """Anything that starts and dies away by itself."""
    drum = s['art'] not in ARTS
    o = max(0, dsp.onset(x, opt.get('down', 34), 1.2) - int(0.0015 * SR)); x = x[:, o:]
    e = dsp.db(dsp.env(x, 25, 441)); pk = e[:max(4, int(1.0 * SR / 441))].max(); nf = np.percentile(e, 4) if len(e) > 60 else -120
    keep = np.where(e > max(pk - opt.get('depth', 62), nf + 2.5 if nf > -100 else -200))[0]
    # The last frame that is still connected to the note, not a noise later on.
    end = (keep[-1] + 1) * 441
    n = min(x.shape[1], end, int(opt.get('maxSec', 20) * SR))
    y = dsp.fade(x[:, :n].copy(), int(opt.get('fadeIn', 0.0006) * SR), int(min(n * 0.4, opt.get('fadeOut', 0.25) * SR if n >= end or True else 0)))
    w = (0, min(n, int((0.12 if drum else 0.5) * SR)))
    return [dict(s, x=y, loop=None, attack=min(int(0.02 * SR), n - 1), win=w, note='%.2f s' % (n / SR))]


def key_from_name(name_pc, x, lo=26, hi=109):
    o = dsp.onset(x, 24, 2); f = dsp.f0(x[:, o:], dsp.hz(lo - 1), dsp.hz(hi + 1), 0.25)
    k = dsp.key_of(f) if f else 60; return name_pc + 12 * round((k - name_pc) / 12)


# Instruments that carry the tune, or stand alone, are coded finer. The others sit inside a band; there the noise may be
# 3 dB nearer to the recording's own, still at least 40 dB below the sound of the moment, for a smaller app.
LEADS = {'grand_steinway', 'grand_yamaha', 'grand_soft', 'nylon_guitar', 'violin', 'eastern_violin', 'viola', 'cello', 'strings', 'clarinet', 'flute', 'oud_built', 'qanun', 'kit_darbuka', 'kit_brush', 'kit_jazz', 'upright_bass', 'vibraphone', 'tenor_sax', 'trumpet'}
def build(name, samples, sources, folder, player=None, stereo=False, opt=None, log=print):
    """samples: dicts with x or load() -> array, key, art, vel, rr and optionally loop, attack, gainDb, pan, opt."""
    margin = -2.0 if name in LEADS else -5.0; opt = opt or {}; done = []; problems = []
    for s in samples:
        o = dict(opt, **s.get('opt', {})); x = s['x'] if 'x' in s else s['load']()
        if x is None: problems.append(s['name'] + ': nothing recorded near enough'); continue
        x = np.array(x, np.float64)
        if not stereo and x.shape[0] > 1: x = x[o['chan']][None] if 'chan' in o else dsp.fold(x)
        if stereo and x.shape[0] == 1: x = np.repeat(x, 2, 0)
        if o.get('hp'): x = dsp.highpass(x, o['hp'])
        if o.get('denoise'):
            e = dsp.env(x, 30, 441); w = 14
            # Quietest 150 ms anywhere in the file that is not digital silence.
            c = np.convolve(e, np.ones(w) / w, 'valid'); c = np.where(c < 1e-6, 9, c); i = int(np.argmin(c)) * 441
            q = x[:, i:i + w * 441]
            if c.min() < 9 and q.shape[1] > 4096: x = dsp.denoise(x, q, o['denoise'])
        if o.get('filter'): x = o['filter'](x)
        try: parts = held(s, x, o) if s['art'] in HELD else struck(s, x, o)
        except Skip as why: problems.append('%s skipped: %s' % (s['name'], why)); continue
        k = s.get('key')
        if k is not None and s['art'] in ARTS and s['art'] != 'release' and not s.get('trust'):
            m = dsp.pitch(parts[0]['x'], k, *( (0.1, 2.2) if s['art'] != 'staccato' else (0.03, 0.6)))
            if abs(m - k) > 0.75: problems.append('%s: measured %.2f, expected %.2f' % (s['name'], m, k)); m = k
            for p in parts: p['name_key'] = k; p['key'] = m
        main = parts[0]; lv = dsp.loudness(main['x'], *main['win']) if main['art'] in HELD else dsp.struck_level(main['x'])
        for p in parts:
            p['gain'] = REF / lv * 10 ** (s.get('gainDb', 0) / 20); p.pop('load', None); done.append(p)
    if not done: raise SystemExit(name + ': nothing left')
    # A damped note is too short and noisy to measure: it is as sharp or flat as the open note of the same key.
    open_ = [d for d in done if d['art'] == 'pluck' and 'name_key' in d]
    for d in done:
        if d['art'] == 'mute' and 'name_key' in d and open_:
            near = min(open_, key=lambda m: (abs(m['name_key'] - d['name_key']), abs(m['vel'] - d['vel']))); d['key'] = d['name_key'] + near['key'] - near['name_key']
    # Own release recordings follow the note they belong to: same gain as the note of that key and layer.
    main = [d for d in done if d['art'] not in ('release',) and d['art'] in ARTS]
    for d in done:
        if d['art'] == 'release' and not d.get('tied'):
            near = min((m for m in main), key=lambda m: (abs(m['key'] - d['key']), abs(m['vel'] - d['vel'])))
            d['gain'] = near['gain'] * 10 ** (d.get('gainDb', 0) / 20)
    write(os.path.join(folder, name + '.ssp'), done, dict(PLAYER, **(player or {})), stereo, margin)
    with open(os.path.join(folder, name + '.json'), 'w') as f:
        json.dump(dict(id=name, sources=sources, samples=len(done)), f, indent=1, ensure_ascii=False); f.write('\n')
    size = os.path.getsize(os.path.join(folder, name + '.ssp'))
    sec = sum(d['x'].shape[1] for d in done) / SR
    log('%s: %d samples, %.0f s, %.1f MB' % (name, len(done), sec, size / 1e6))
    for p in problems: log('   ! ' + p)
    return done, problems


def write(path, samples, player, stereo, margin):
    arts = sorted({s['art'] for s in samples}, key=lambda a: (ARTS + (a,)).index(a)); ch = 2 if stereo else 1
    samples.sort(key=lambda s: (arts.index(s['art']), s.get('key') or 0, s['vel'], s['rr']))
    rows, index, envs, data = [], [], b'', b''; chunks = []; at = 0
    for s in samples:
        x = s['x']; pk = np.abs(x).max(); scale = 30000 / pk; n = x.shape[1]; lp = s.get('loop')
        segs = [x] if lp is None else [x[:, :lp], x[:, lp:]]; off = []; ix = []
        for g in segs:
            d, i = codec.encode(g * scale, s.get('margin', margin)); off.append(at); ix.append(len(index)); index += [int(v) for v in i]; chunks.append(d); at += len(d)
        e = dsp.env(x, 93, 4096); q = np.clip(np.round(-2 * dsp.db(e / e.max())), 0, 255).astype(np.uint8)
        rows.append(struct.pack('<4B3f8I', arts.index(s['art']), s['vel'], s['rr'], ch, s.get('key') or 0.0, s['gain'] / scale, s.get('pan') or 0.0, n,
                                0xFFFFFFFF if lp is None else lp, max(0, s['attack']), off[0], off[1] if lp is not None else 0, ix[0], ix[1] if lp is not None else 0, len(envs)))
        envs += struct.pack('<H', len(q)) + q.tobytes()
    names = b''.join(bytes([len(a)]) + a.encode() for a in arts); names += b'\0' * (-len(names) % 4); envs += b'\0' * (-len(envs) % 4)
    pl = struct.pack('<%df' % len(PLAYER), *[player[k] for k in PLAYER])
    body = pl + names + b''.join(rows) + struct.pack('<%dI' % len(index), *index) + envs
    size = 24 + len(body); size += -size % 64
    head = struct.pack('<4sIHBBIII', b'SSP1', size, len(rows), len(arts), len(PLAYER), len(names), len(index), len(envs))
    with open(path + '.tmp', 'wb') as f:
        f.write((head + body).ljust(size, b'\0'))
        for c in chunks: f.write(c)
        f.write(b'\0' * 16)
    os.replace(path + '.tmp', path)


# Raw folders bring everything that was recorded or built; this much of it is enough once notes loop or have died away.
LONG = dict(maxLoopEnd=3.8, loop=(1.4, 2.6))
SHORTER = dict(santur=dict(maxSec=3.4, fadeOut=0.8), saz=dict(maxSec=2.2, fadeOut=0.6), buzuq=dict(maxSec=2.2, fadeOut=0.6), bouzouki=dict(maxSec=2.2, fadeOut=0.6), ney=LONG, kemenche=LONG, eastern_violin=LONG, eastern_strings=LONG)
def raw(folder, packs):
    mark = print_of(folder); m = json.load(open(os.path.join(folder, 'manifest.json'))); S = []
    for i, s in enumerate(m['samples']):
        f = os.path.join(folder, s['file'])
        d = dict(name=s['file'], key=s.get('key'), art=s['art'], vel=s.get('vel') or 0, rr=s.get('rr') or 0, loop=s.get('loop'), attack=s.get('attack'), gainDb=s.get('gainDb') or 0, pan=s.get('pan'), trust=True)
        d['load'] = lambda f=f: dsp.load(f); S.append(d)
    p = {k: float(v) for k, v in (m.get('player') or {}).items() if k in PLAYER}
    r = build(m['id'], S, m['sources'], packs, p, bool((m.get('player') or {}).get('stereo')), dict(SHORTER.get(m['id'], {}), **(m.get('opt') or {})))
    f = os.path.join(packs, m['id'] + '.json'); d = json.load(open(f)); d['raw'] = mark
    # What the listener should be told about an instrument that is not simply a recording of itself.
    if m.get('about'): d['about'] = m['about']
    with open(f, 'w') as o: json.dump(d, o, indent=1, ensure_ascii=False); o.write('\n')
    return r


def print_of(folder):
    """Fingerprint of a raw folder: changes with its manifest or any of its files."""
    h = hashlib.sha1()
    for f in ['manifest.json'] + sorted(s['file'] for s in json.load(open(os.path.join(folder, 'manifest.json')))['samples']):
        with open(os.path.join(folder, f), 'rb') as i: h.update(i.read())
    return h.hexdigest()


def check(root, packs):
    """Packs that were made from an older state of their raw folder."""
    old = []
    for i in sorted(os.listdir(root)):
        f = os.path.join(packs, i + '.json')
        if os.path.exists(f) and os.path.exists(os.path.join(root, i, 'READY')) and json.load(open(f)).get('raw') != print_of(os.path.join(root, i)): old.append(i)
    if old: sys.exit('outdated, pack again: ' + ' '.join(old))
    print('every pack matches its raw folder')


if __name__ == '__main__':
    if len(sys.argv) == 4 and sys.argv[1] == 'check': check(sys.argv[2], sys.argv[3]); sys.exit()
    if len(sys.argv) == 4 and sys.argv[1] == 'raw': raw(sys.argv[2], sys.argv[3])
    else: sys.exit(__doc__)
