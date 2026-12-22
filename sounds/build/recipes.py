#!/usr/bin/env python3
"""How each pack is put together from the public libraries.

    python3 recipes.py <packs folder> [pack ...]      (no names: everything; -j N at the front: parallel)

Libraries are looked for in $SOUND_SOURCES (default /home/user) under owner/repository, and downloads in $SOUND_DOWNLOADS."""
import glob, os, re, sys
import numpy as np
import dsp, pack
from dsp import NOTE

ROOT = os.environ.get('SOUND_SOURCES', '/home/user')
DL = os.environ.get('SOUND_DOWNLOADS', '/tmp/claude-0/s/892982780187/scratchpad/sampler/dl')
VCSL, VSCO = ROOT + '/sgossner/vcsl/', ROOT + '/sgossner/vsco-2-ce/'
CC0, BY3, BY4 = 'https://creativecommons.org/publicdomain/zero/1.0/', 'https://creativecommons.org/licenses/by/3.0/', 'https://creativecommons.org/licenses/by/4.0/'
def src(title, author, url, licence='CC0 1.0', licenceUrl=CC0, changes='selected, trimmed, tuned by measurement, levelled, looped where held, re-encoded'):
    return dict(title=title, author=author, url=url, licence=licence, licenceUrl=licenceUrl, changes=changes)
S_VCSL = src('Versilian Community Sample Library', 'Versilian Studios (Sam Gossner) and contributors', 'https://github.com/sgossner/VCSL')
S_VSCO = src('VSCO 2: Community Edition', 'Versilian Studios (Sam Gossner); upright piano: Ivy Audio (Simon Dalzell)', 'https://github.com/sgossner/VSCO-2-CE')
def karo(title, repo): return src(title, 'Karoryfer Samples', 'https://github.com/sfzinstruments/' + repo)

RECIPES = {}
def recipe(f): RECIPES[f.__name__] = f; return f


def files(pattern, rx, base=''):
    """Yields (path, match) for the files whose name fits; a pattern that finds nothing is an error, not a silent gap."""
    n = 0
    for f in sorted(glob.glob(base + pattern)):
        m = re.search(rx, os.path.basename(f))
        if m: n += 1; yield f, m
    if not n: raise SystemExit('nothing matches ' + base + pattern + ' ' + rx)


def pc(name): return NOTE[name[0].upper()] + name.count('#') - name[1:].count('b')
def midi(name, octave, c4=4): return pc(name) + 12 * (int(octave) + 5 - c4)


def take(f, key, art, vel=0, rr=0, **kw): return dict(name='/'.join(f.split('/')[-2:]), load=lambda: dsp.load(f), key=key, art=art, vel=vel, rr=rr, **kw)


ORDER = ['ppp', 'pp', 'soft', 'quiet', 'p', 'mp', 'medium', 'med', 'mf', 'f', 'loud', 'ff', 'fff']


def grab(d, pattern, rx, art, opt=None, **kw):
    """Takes from a folder whose file names carry (?P<k>) the note, (?P<o>) its octave, and perhaps (?P<v>) the dynamic and (?P<r>) the take."""
    out = []
    for f, m in files(pattern, rx, d):
        g = m.groupdict(); v = g.get('v')
        out.append(take(f, midi(g['k'], g['o']) if g.get('k') else kw.get('key'), art, 0 if v is None else ORDER.index(v) if v in ORDER else int(v), int(g.get('r') or 0),
                        opt=dict(opt or {}), **{k: x for k, x in kw.items() if k != 'key'}))
    ranks = {v: i for i, v in enumerate(sorted({s['vel'] for s in out}))}
    for s in out: s['vel'] = ranks[s['vel']]
    return out


def octave(samples, log=print):
    """Libraries disagree about which octave is number 4. The recordings decide, for all of them together."""
    votes = []
    pitched = [s for s in samples if s['art'] in pack.ARTS and s['art'] != 'release']
    for s in pitched[::max(1, len(pitched) // 9)]:
        x = dsp.fold(s['load']()); o = dsp.onset(x, 20, 2.5); f = dsp.f0(x[:, o + 4000:], 27, 4400, 0.4)
        if f:
            d = dsp.key_of(f) - s['key']
            if abs(d - 12 * round(d / 12)) < 0.8: votes.append(12 * round(d / 12))
    best = max(set(votes), key=votes.count) if votes else 0
    if best or not votes: log('   octave %+d (%s)' % (best / 12, votes))
    for s in samples:
        if s['key'] is not None: s['key'] += best
    return samples


def thin(samples, keep):
    """Only the notes for which keep(key) holds."""
    return [s for s in samples if keep(s['key'])]


def spread(samples, step):
    """About one note in [step] semitones."""
    keys = sorted({s['key'] for s in samples}); use = []
    for k in keys:
        if not use or k - use[-1] >= step or k == keys[-1]: use.append(k)
    return [s for s in samples if s['key'] in use]


def chromatic(f, art, vel, rr=0, opt=None, log=print):
    """The recordings of the University of Iowa hold a chromatic run in one file: ...C4B4... Cuts it at the silences and names the notes."""
    m = re.search(r'\.([A-G]b?)(\d)(?:([A-G]b?)(\d))?\.', os.path.basename(f)); lo = midi(m[1], m[2]); hi = midi(m[3], m[4]) if m[3] else lo
    x = dsp.load(f)
    # Some of the viola files say 44.1 kHz in their header and hold 96 kHz: everything would sound 13.5 semitones low. The right rate gives the right notes.
    a = _cut(x, lo, hi)
    if len(a) < 0.7 * (hi - lo + 1):
        from scipy.signal import resample_poly
        y = resample_poly(x, 147, 320, axis=1); b = _cut(y, lo, hi)
        if len(b) > len(a): x, a = y, b
    if len(a) < hi - lo + 1: log('   %s: %d of %d notes' % (os.path.basename(f), len(a), hi - lo + 1))
    return [dict(name='%s#%d' % (os.path.basename(f), k), load=lambda y=y: y, key=k, art=art, vel=vel, rr=rr, opt=dict(opt or {})) for k, y in a]


def _cut(x, lo, hi):
    e = dsp.db(dsp.env(x, 40, 441)); n = len(e); floor = np.percentile(e, 5); top = np.percentile(e, 97); want = hi - lo + 1; best = None
    # The threshold that yields the expected number of notes.
    for th in np.linspace(max(floor + 6, top - 45), top - 12, 14):
        on = e > th; edges = np.flatnonzero(np.diff(np.r_[0, on.astype(int), 0])); joined = []
        for q in ((edges[i], edges[i + 1]) for i in range(0, len(edges), 2)):
            if joined and q[0] - joined[-1][1] < 12: joined[-1] = (joined[-1][0], q[1])
            else: joined.append(q)
        joined = [q for q in joined if q[1] - q[0] > 25]
        if best is None or abs(len(joined) - want) < abs(len(best) - want): best = joined
        if len(joined) == want: break
    got = []
    for i, (a, b) in enumerate(best):
        end = best[i + 1][0] if i + 1 < len(best) else n
        y = x[:, max(0, a - 12) * 441:min(end - 2, b + 150) * 441]; m = dsp.fold(y); o = dsp.onset(m, 20, 2.5)
        ps = [dsp.f0(m[:, o:], dsp.hz(lo - 2), dsp.hz(hi + 2), t, 0.25) for t in (0.15, 0.4, 0.8)]; ps = [dsp.key_of(p) for p in ps if p]
        if ps: got.append((np.median(ps), y))
    if not got: return []
    # How sharp or flat the player was as a whole; the notes are named by their pitch, not by their number.
    off = np.angle(np.mean([np.exp(2j * np.pi * p) for p, _ in got])) / (2 * np.pi); out = {}
    for p, y in got:
        k = int(round(p - off))
        if abs(p - off - k) < 0.3 and lo <= k <= hi and k not in out: out[k] = y
    return sorted(out.items())


def iowa(folder, pattern, art, dyn=('pp', 'mf', 'ff'), step=2, opt=None, lo=0, hi=127):
    """Notes about [step] semitones apart, each in every dynamic and on one string, so that neither the string nor the dynamic changes unasked."""
    have = {}
    for v, d in enumerate(dyn):
        for f, _ in files(pattern % d, r'', DL + '/iowa/' + folder + '/'):
            string = re.search(r'sul_?[A-G]', os.path.basename(f)); string = string[0] if string else ''
            for s in chromatic(f, art, v, opt=opt):
                if lo <= s['key'] <= hi: have.setdefault(s['key'], {}).setdefault(string, {}).setdefault(v, s)
    # For every note the string with the most dynamics; among equals the highest string that has it, so the hand stays in the low positions.
    nut = {}
    for k, h in have.items():
        for string in h: nut[string] = min(k, nut.get(string, k))
    best = {k: max(h.items(), key=lambda q: (len(q[1]), nut[q[0]]))[1] for k, h in have.items()}; full = max(len(h) for h in best.values())
    keys = sorted(best); use = []
    for k in keys:
        if len(best[k]) == full and (not use or k - use[-1] >= step): use.append(k)
    for k in keys:
        if all(abs(k - u) > 2 for u in use): use.append(k)
    return [s for k in sorted(use) for s in best[k].values()]


S_IOWA = src('Musical Instrument Samples', 'Lawrence Fritts, University of Iowa Electronic Music Studios', 'https://theremin.music.uiowa.edu/MIS.html',
             'Permission by the maker', 'https://theremin.music.uiowa.edu/MIS.html', 'chromatic runs cut into notes, tuned by measurement, levelled, looped where held, re-encoded')
S_TABLA = src('Tabla strokes dataset', 'Subodh Deolekar', 'https://zenodo.org/record/4327350', 'CC BY 4.0', 'https://creativecommons.org/licenses/by/4.0/', 'strokes selected, trimmed, levelled, faded at the end, re-encoded')
def freepats(title, author, url): return src(title, author, url)


# ---------------------------------------------------------------- keys

@recipe
def grand_steinway(out):
    d = VCSL + 'Chordophones/Zithers/Grand Piano, Steinway B/'
    s = grab(d, 'NoSus/*.wav', r'_(?P<k>[A-G]#?)(?P<o>\d)_vl(?P<v>\d)', 'pluck')
    for q in s: q['opt']['maxSec'] = np.interp(q['key'], [24, 60, 84, 104], [9, 6, 3.5, 1.8])
    s += grab(d, 'Rel/*.wav', r'_(?P<k>[A-G]#?)(?P<o>\d)_vl(?P<v>2)', 'release', dict(maxSec=0.7, down=30))
    pack.build('grand_steinway', s, [S_VCSL], out, dict(releaseMs=170), stereo=True, opt=dict(fadeOut=1.0))


@recipe
def grand_yamaha(out):
    # 16 dynamics were recorded. The quiet two thirds are what background music uses.
    d = ROOT + '/sfzinstruments/salamandergrandpiano/Samples/'; 
    s = [q for q in grab(d, '*.flac', r'^(?P<k>[A-G]#?)(?P<o>\d)v(?P<v>2|5|8|11|15)\.', 'pluck')]
    for q in s: q['opt']['maxSec'] = np.interp(q['key'], [21, 60, 84, 108], [6.5, 5, 2.8, 1.5])
    for f, m in files('rel*.flac', r'^rel(\d+)\.', d): s.append(take(f, 20 + int(m[1]), 'release', 0, opt=dict(maxSec=0.5, down=24), gainDb=-30))
    pack.build('grand_yamaha', s, [src('Salamander Grand Piano V3', 'Alexander Holm', 'https://github.com/sfzinstruments/SalamanderGrandPiano', 'CC BY 3.0', BY3)],
               out, dict(releaseMs=170), stereo=True, opt=dict(fadeOut=1.0))


@recipe
def grand_soft(out):
    # The two softest dynamics of a Kawai grand: the sound a felt strip is after, without the felt.
    d = VCSL + 'Chordophones/Zithers/Grand Piano, Kawai/'
    s = octave(grab(d, 'Sustains/*.wav', r'_(?P<k>[A-G]#?)(?P<o>-?\d)_v(?P<v>[123])_', 'pluck'))
    for q in s: q['opt']['maxSec'] = np.interp(q['key'], [21, 60, 84, 108], [7, 5, 2.8, 1.4])
    pack.build('grand_soft', thin(s, lambda k: 24 <= k <= 100), [S_VCSL], out, dict(releaseMs=220), stereo=True, opt=dict(fadeOut=1.0, denoise=8))


@recipe
def upright(out):
    d = VCSL + 'Chordophones/Zithers/Upright Piano, Yamaha/'
    s = octave(grab(d, 'Sustains/*.wav', r'_(?P<k>[A-G]#?)(?P<o>\d)_vl(?P<v>\d)_rr(?P<r>\d)', 'pluck') + grab(d, 'Releases/*.wav', r'_(?P<k>[A-G]#?)(?P<o>\d)_vl(?P<v>\d)_rr(?P<r>\d)', 'release', dict(maxSec=0.7, down=30)))
    for q in s:
        if q['art'] == 'pluck': q['opt']['maxSec'] = np.interp(q['key'], [24, 60, 84, 104], [7, 5.5, 3.2, 1.6])
    pack.build('upright', s, [S_VCSL], out, dict(releaseMs=160), opt=dict(fadeOut=0.8))


@recipe
def upright_old(out):
    d = VCSL + 'Chordophones/Zithers/Upright Piano, Knight/'
    s = octave(grab(d, 'Sustains/*.wav', r'_vl(?P<v>\d)_rr(?P<r>\d)_(?P<k>[A-G]#?)(?P<o>-?\d)', 'pluck'))
    for q in s: q['opt']['maxSec'] = np.interp(q['key'], [24, 60, 84, 104], [6.5, 4.5, 2.8, 1.4])
    pack.build('upright_old', thin(s, lambda k: 26 <= k <= 98), [S_VCSL], out, dict(releaseMs=160), opt=dict(fadeOut=0.8))


@recipe
def honky_tonk(out):
    s = octave(grab(ROOT + '/freepats/old-piano-fb/samples/', '*.flac', r'^(?P<k>[A-G]#?)(?P<o>\d)\.', 'pluck'))
    for q in s: q['opt']['maxSec'] = np.interp(q['key'], [24, 60, 84, 104], [6, 4.5, 3, 1.5])
    pack.build('honky_tonk', spread(thin(s, lambda k: 28 <= k <= 98), 2), [freepats('Old Piano FB', 'Piotr Barcz, FreePats project', 'https://github.com/freepats/old-piano-FB')], out, dict(releaseMs=140), opt=dict(fadeOut=0.8))


@recipe
def fm_piano(out):
    s = octave(grab(VCSL + 'Electrophones/TX81Z/FM Piano/', '*.wav', r'_(?P<k>[A-G]#?)(?P<o>\d)_vl(?P<v>\d)', 'pluck', dict(maxSec=7)))
    pack.build('fm_piano', thin(s, lambda k: 28 <= k <= 104), [S_VCSL], out, dict(releaseMs=160), opt=dict(fadeOut=1.0))


def harpsi(out, name, d, sus, rel, rx, step=1):
    s = grab(VCSL + 'Chordophones/Zithers/' + d, sus, rx, 'pluck', dict(maxSec=6)) + grab(VCSL + 'Chordophones/Zithers/' + d, rel, rx, 'release', dict(maxSec=0.45, down=30))
    pack.build(name, spread(thin(octave(s), lambda k: 26 <= k <= 92), step), [S_VCSL], out, dict(releaseMs=110), opt=dict(fadeOut=0.8, maxSec=4.5))
RX = r'_(?P<k>[A-G]#?)(?P<o>\d)_rr'
@recipe
def harpsichord(out): harpsi(out, 'harpsichord', 'Harpsichord, French/', 'Sustains/*.wav', 'Releases/*.wav', RX)
@recipe
def harpsichord_octave(out): harpsi(out, 'harpsichord_octave', 'Harpsichord, Flemish/', 'Sustains/High/*.wav', 'Releases/High/*.wav', RX)
@recipe
def harpsichord_lute(out): harpsi(out, 'harpsichord_lute', 'Harpsichord, English/', 'Sustains/Lute/*.wav', 'Releases/Lute/*.wav', RX)


ORGAN = dict(maxLoopEnd=4.4, loop=(1.8, 3.2), tail=2.0)
@recipe
def organ_church(out):
    d = VCSL + 'Aerophones/Edge-blown Aerophones/Pipe Organ/'
    s = octave(grab(d, 'Loud/*.wav', r'_(?P<k>[A-G]#?)(?P<o>\d)\.', 'sustain')); p = octave(grab(d, 'Loud Pedal/*.wav', r'_(?P<k>[A-G]#?)(?P<o>\d)\.', 'sustain'))
    low = min(q['key'] for q in s)
    pack.build('organ_church', s + thin(p, lambda k: k < low - 1), [S_VCSL], out, dict(releaseMs=260, swell=0.2, legatoMs=30), stereo=True, opt=ORGAN)
@recipe
def organ_flute(out):
    d = VCSL + 'Aerophones/Edge-blown Aerophones/Pipe Organ/'
    s = octave(grab(d, 'Quiet/*.wav', r'_(?P<k>[A-G]#?)(?P<o>\d)_', 'sustain')); p = octave(grab(d, 'Quiet Pedal/*.wav', r'_(?P<k>[A-G]#?)(?P<o>\d)_', 'sustain'))
    low = min(q['key'] for q in s)
    pack.build('organ_flute', s + thin(p, lambda k: k < low - 1), [S_VCSL], out, dict(releaseMs=260, swell=0.2, legatoMs=30), opt=dict(ORGAN, denoise=8))
@recipe
def organ_renaissance(out):
    s = octave(grab(VCSL + 'Aerophones/Edge-blown Aerophones/Renaissance Organ/Full/', '*.wav', RX, 'sustain'))
    pack.build('organ_renaissance', spread(s, 2), [S_VCSL], out, dict(releaseMs=240, swell=0.2, legatoMs=30), opt=ORGAN)


@recipe
def accordion(out):
    # The authors marked a loop in every recording; the notes are too short to look for a longer one.
    d = ROOT + '/freepats/button-accordion-hn/'; text = open(sorted(glob.glob(d + '*.sfz'))[0]).read(); s = []
    for m in re.finditer(r'sample=(Button Accordion HN ([A-G]#?)(\d)\.flac)[^<]*?loop_start=(\d+) loop_end=(\d+)', text): s.append(take(d + m[1], midi(m[2], m[3]), 'sustain', loop=tuple(int(int(v) * 44100 / dsp.sf.info(d + m[1]).samplerate) for v in (m[4], m[5]))))
    s = octave(s + grab(d, 'rel/*.flac', r'HN (?P<k>[A-G]#?)(?P<o>\d)_rel', 'release', dict(maxSec=0.5)))
    pack.build('accordion', s, [freepats('Button Accordion HN', 'Jeff Stauffer, Piotr Barcz, michael02022, FreePats project', 'https://github.com/freepats/button-accordion-HN')], out,
               dict(releaseMs=110, swell=1.4, attackMs=12, legatoMs=30, vibCents=0), stereo=True, opt=dict(endings=False, xf=0.08, down=42))


# ---------------------------------------------------------------- bowed strings

BOW = dict(chan=0, denoise=8, catch=11, fadeIn=0.012, maxLoopEnd=5.0)
STAC = r'_(?P<k>[A-G]#?)(?P<o>\d)_v(?P<v>\d)_rr(?P<r>\d)'
SUS = r'(?:_|^)(?P<k>[A-G]#?)(?P<o>\d)_v(?P<v>\d)'

@recipe
def violin(out):
    d = VSCO + 'Strings/Solo Violin/'
    s = octave(grab(d, 'Arco Vib/*.wav', r'_(?P<k>[A-G]#?)(?P<o>\d)_(?P<v>[pf])', 'vibrato')) + octave(grab(d, 'spic/*.wav', STAC, 'staccato', dict(maxSec=0.9, catch=None)))
    s += octave(grab(d, 'Trem/*.wav', STAC, 'tremolo', dict(maxLoopEnd=5.0))) + octave(grab(d, 'Pizz/*.wav', r'_(?P<k>[A-G]#?)(?P<o>\d)_(?P<v>[pf])(?:_RR(?P<r>\d))?', 'pluck'))
    pack.build('violin', s, [S_VSCO], out, dict(releaseMs=170, glideMs=80, attackMs=6), opt=dict(BOW, hp=150))


@recipe
def viola(out):
    s = iowa('viola2012', 'Viola.arco.*.%s.*.stereo.aif', 'sustain', opt=dict(catch=11))
    pack.build('viola', s, [S_IOWA], out, dict(releaseMs=180, glideMs=80, attackMs=8, vibCents=17, vibHz=5.4, vibDelayMs=260, vibAmp=0.10), opt=dict(BOW, hp=100))


@recipe
def cello(out):
    s = iowa('cello2012', 'Cello.arco.%s.*.stereo.aif', 'sustain', opt=dict(catch=11))
    pack.build('cello', s, [S_IOWA], out, dict(releaseMs=200, glideMs=90, attackMs=8, vibCents=15, vibHz=5.1, vibDelayMs=280, vibAmp=0.10), opt=dict(BOW, hp=50))


@recipe
def contrabass(out):
    d = VSCO + 'Strings/Solo Contrabass/'
    s = octave(grab(d, 'SusVib/*.wav', SUS, 'vibrato')) + octave(grab(d, 'Spic/*.wav', STAC, 'staccato', dict(maxSec=1.0, catch=None))) + octave(grab(d, 'Trem/*.wav', SUS, 'tremolo', dict(maxLoopEnd=5)))
    s += octave(grab(d, 'Pizz/*.wav', STAC, 'pluck', dict(maxSec=5)))
    pack.build('contrabass', s, [S_VSCO], out, dict(releaseMs=220, glideMs=90, attackMs=10), opt=dict(BOW, hp=28))


@recipe
def strings(out):
    """An orchestra's string body: each note is played by the section that would have it."""
    v, a, c = (VSCO + 'Strings/%s Section/' % n for n in ('Violin', 'Viola', 'Cello')); s = []
    for art, fv, fa, fc, o in (('vibrato', 'susVib', 'susvib', 'susvib', {}), ('tremolo', 'Trem', 'trem', 'trem', dict(maxLoopEnd=4.5)),
                               ('staccato', 'Spic', 'spic', 'spic', dict(maxSec=0.9, catch=None)), ('pluck', 'Pizz', 'pizz', 'pizzT', dict(maxSec=2.5, catch=None))):
        rx = r'(?:_|^)(?P<k>[A-G]#?)(?P<o>\d)_v(?P<v>\d)(?:_(?:rr|RR)(?P<r>\d))?'
        s += thin(octave(grab(c, fc + '/*.wav', rx, art, o)), lambda k: k < 55) + thin(octave(grab(a, fa + '/*.wav', rx, art, o)), lambda k: 55 <= k < 66) + thin(octave(grab(v, fv + '/*.wav', rx, art, o)), lambda k: k >= 66)
    d = VSCO + 'Strings/Solo Contrabass/'
    low = min(q['key'] for q in s if q['art'] == 'vibrato')
    s += thin(octave(grab(d, 'SusVib/*.wav', SUS, 'vibrato', dict(chan=0))), lambda k: k < low - 1)
    pack.build('strings', s, [S_VSCO], out, dict(releaseMs=320, glideMs=70, attackMs=25, legatoMs=90), stereo=True, opt=dict(BOW, fadeIn=0.03, hp=30))


@recipe
def harp(out):
    s = octave(grab(VCSL + 'Chordophones/Composite Chordophones/Concert Harp/', '*.wav', r'_(?P<k>[A-G]#?)(?P<o>\d)_(?P<v>p|mp|mf|f)(?P<r>\d)', 'pluck', dict(maxSec=5.5)))
    # Every key has two of the four written dynamics; the louder one of them is the upper layer.
    for k in {q['key'] for q in s}:
        own = [q for q in s if q['key'] == k]; top = max(q['vel'] for q in own)
        for q in own: q['up'] = q['vel'] == top and any(o['vel'] < top for o in own)
    for q in s: q['vel'] = int(q.pop('up'))
    pack.build('harp', s, [S_VCSL], out, dict(releaseMs=900, tremoloHz=11), stereo=True, opt=dict(fadeOut=1.2))
@recipe
def folk_harp(out):
    s = octave(grab(VCSL + 'Chordophones/Composite Chordophones/Folk Harp/', '*.wav', r'_(?P<k>[A-G]#?)(?P<o>\d)_v(?P<v>\d)_RR(?P<r>\d)', 'pluck', dict(maxSec=4.5)))
    pack.build('folk_harp', s, [S_VCSL], out, dict(releaseMs=800, tremoloHz=11), opt=dict(fadeOut=1.0))


# ---------------------------------------------------------------- woodwinds

AIR = dict(chan=0, denoise=8, catch=12, fadeIn=0.010, maxLoopEnd=4.8)
SHORT = dict(maxSec=0.8, catch=None)

@recipe
def flute(out):
    d = VSCO + 'Woodwinds/Flute/'; rx = r'_(?P<k>[A-G]#?)(?P<o>\d)_v(?P<v>\d)_(?P<r>\d)'
    s = octave(grab(d, 'susvib/*.wav', rx, 'vibrato')) + octave(grab(d, 'susNV/*.wav', rx, 'sustain')) + octave(grab(d, 'stac/*.wav', STAC, 'staccato', SHORT))
    pack.build('flute', s, [S_VSCO], out, dict(releaseMs=130, glideMs=55, vibCents=9, vibHz=5.2, vibAmp=0.12), opt=dict(AIR, hp=180))
@recipe
def alto_flute(out):
    pack.build('alto_flute', iowa('altoflute', 'AltoFlute.%s.*', 'sustain'), [S_IOWA], out, dict(releaseMs=150, glideMs=60, vibCents=8, vibHz=5.0, vibAmp=0.10), opt=dict(AIR, hp=130))
@recipe
def bass_flute(out):
    pack.build('bass_flute', iowa('bassflute', 'BassFlute.%s.*', 'sustain'), [S_IOWA], out, dict(releaseMs=170, glideMs=60, vibCents=7, vibHz=4.8, vibAmp=0.10), opt=dict(AIR, hp=100, gap=0.15))
@recipe
def piccolo(out):
    d = VSCO + 'Woodwinds/Piccolo/'
    s = octave(grab(d, 'Sus/*.wav', r'_(?P<k>[A-G]#?)(?P<o>\d)_', 'sustain')) + octave(grab(d, 'Stac/*.wav', r'_(?P<k>[A-G]#?)(?P<o>\d)_', 'staccato', SHORT))
    pack.build('piccolo', s, [S_VSCO], out, dict(releaseMs=110, glideMs=40, vibCents=6, vibHz=5.6, vibAmp=0.05), opt=dict(AIR, hp=350))
@recipe
def clarinet(out):
    d = VSCO + 'Woodwinds/Clarinet/'
    s = octave(grab(d, 'susLong/*.wav', STAC, 'sustain')) + octave(grab(d, 'stac/*.wav', STAC, 'staccato', SHORT))
    pack.build('clarinet', s, [S_VSCO], out, dict(releaseMs=110, glideMs=60, vibCents=5, vibHz=5.0), opt=dict(AIR, hp=110))
@recipe
def bass_clarinet(out):
    pack.build('bass_clarinet', iowa('bassclarinet', 'BassClarinet.%s.*', 'sustain'), [S_IOWA], out, dict(releaseMs=130, glideMs=60, vibCents=3), opt=dict(AIR, hp=45))
@recipe
def oboe(out):
    d = VSCO + 'Woodwinds/Oboe/'
    s = octave(grab(d, 'Vib/*.wav', SUS, 'vibrato')) + octave(grab(d, 'Sus/*.wav', SUS, 'sustain')) + octave(grab(d, 'Stacc/*.wav', STAC, 'staccato', SHORT))
    pack.build('oboe', s, [S_VSCO], out, dict(releaseMs=110, glideMs=50, vibCents=9, vibHz=5.5, vibAmp=0.08), opt=dict(AIR, hp=170))
@recipe
def bassoon(out):
    d = VSCO + 'Woodwinds/Bassoon/'
    s = octave(grab(d, 'vib/*.wav', SUS, 'vibrato')) + octave(grab(d, 'sus/*.wav', SUS, 'sustain')) + octave(grab(d, 'stac/*.wav', STAC, 'staccato', SHORT))
    pack.build('bassoon', s, [S_VSCO], out, dict(releaseMs=120, glideMs=60, vibCents=9, vibHz=5.2, vibAmp=0.08), opt=dict(AIR, hp=45))
@recipe
def recorder(out):
    d = VCSL + 'Aerophones/Edge-blown Aerophones/Baroque '; rx = r'_(?P<k>[A-G]#?)(?P<o>\d)_rr(?P<r>\d)'; s = []
    parts = [('Tenor Recorder', 0, 66), ('Alto Recorder', 66, 74), ('Soprano Recorder', 74, 127)]
    for n, lo, hi in parts:
        s += thin(octave(grab(d + n + '/', 'Sustain/*.wav', rx, 'sustain')), lambda k: lo <= k < hi) + thin(octave(grab(d + n + '/', 'Staccato/*.wav', rx, 'staccato', SHORT)), lambda k: lo <= k < hi)
    pack.build('recorder', s, [S_VCSL], out, dict(releaseMs=90, glideMs=35, vibCents=5, vibHz=5.0, vibAmp=0.07), opt=dict(AIR, hp=200))
@recipe
def bass_recorder(out):
    d = VCSL + 'Aerophones/Edge-blown Aerophones/Baroque Bass Recorder/'
    s = octave(grab(d, 'SusVib/*.wav', RX, 'vibrato')) + octave(grab(d, 'Sustain/*.wav', RX, 'sustain')) + octave(grab(d, 'Staccato/*.wav', RX, 'staccato', SHORT))
    pack.build('bass_recorder', s, [S_VCSL], out, dict(releaseMs=110, glideMs=40, vibCents=5, vibHz=5.0, vibAmp=0.07), opt=dict(AIR, hp=120))
@recipe
def ocarina(out):
    d = VCSL + 'Aerophones/Edge-blown Aerophones/Ocarina, '; rx = r'_(?P<k>[A-G]#?)(?P<o>\d)'
    s = octave(grab(d, 'Typical/Sustains/SusVib/*.wav', r'SusVib_(?P<k>[A-G]#?)(?P<o>\d)', 'vibrato') + grab(d, 'Typical/Sustains/Sus/*.wav', r'Sus_(?P<k>[A-G]#?)(?P<o>\d)', 'sustain'))
    top = max(q['key'] for q in s); s += thin(octave(grab(d, 'Small/Sustain/*.wav', rx, 'sustain')), lambda k: k > top) + octave(grab(d, 'Small/Staccato/*.wav', rx, 'staccato', SHORT))
    pack.build('ocarina', s, [S_VCSL], out, dict(releaseMs=100, glideMs=45, vibCents=9, vibHz=5.0, vibAmp=0.10), opt=dict(AIR, hp=250))


SAX = dict(releaseMs=120, glideMs=75, scoopCents=0, legatoMs=40)
@recipe
def tenor_sax(out):
    d = VCSL + 'Aerophones/Reed Aerophones/Tenor Saxophone/'
    s = octave(grab(d, 'Vibrato/*.wav', r'_(?P<k>[A-G]#?)(?P<o>\d)_var', 'vibrato')) + octave(grab(d, 'Non-Vibrato/*.wav', r'_(?P<k>[A-G]#?)(?P<o>\d)_vl(?P<v>\d)', 'sustain'))
    s += octave(grab(d, 'Staccato/*.wav', r'_(?P<k>[A-G]#?)(?P<o>\d)_vl(?P<v>\d)_rr(?P<r>\d)', 'staccato', SHORT))
    pack.build('tenor_sax', s, [S_VCSL], out, dict(SAX, vibCents=12, vibHz=5.0, vibAmp=0.06), opt=dict(AIR, hp=80))
@recipe
def saxello(out):
    d = VCSL + 'Aerophones/Reed Aerophones/Saxello/'; rx = r'_(?P<k>[A-G]#?)(?P<o>\d)_vl(?P<v>\d)_rr(?P<r>\d)'
    s = octave(grab(d, 'Vibrato/*.wav', rx, 'vibrato')) + octave(grab(d, 'Non-Vibrato/*.wav', rx, 'sustain')) + octave(grab(d, 'Staccato/*.wav', rx, 'staccato', SHORT))
    pack.build('saxello', s, [S_VCSL], out, dict(SAX, vibCents=12, vibHz=5.2, vibAmp=0.06), opt=dict(AIR, hp=150))
@recipe
def alto_sax(out):
    s = iowa('altosaxophone', 'AltoSax.Vib.%s.*', 'vibrato') + iowa('altosaxophone', 'AltoSax.NoVib.%s.*', 'sustain')
    pack.build('alto_sax', s, [S_IOWA], out, dict(SAX, vibCents=12, vibHz=5.1, vibAmp=0.06), opt=dict(AIR, hp=120))
@recipe
def baritone_sax(out):
    d = ROOT + '/sfzinstruments/karoryfer.bear-sax/Samples/'
    s = octave(grab(d, '*.wav', r'^(?P<k>[a-g]b?)(?P<o>\d)_looped_(?P<v>[pf])', 'sustain') + grab(d, '*.wav', r'^(?P<k>[a-g]b?)(?P<o>\d)_vl(?P<v>[1-4])_rr(?P<r>[123])', 'staccato', SHORT))
    pack.build('baritone_sax', spread(s, 2), [karo('Bear Sax', 'karoryfer.bear-sax')], out, dict(SAX, vibCents=9, vibHz=4.8, vibAmp=0.06), opt=dict(AIR, hp=45))
@recipe
def harmonica(out):
    s = []
    for n in ('C', 'F'):
        d = VCSL + 'Aerophones/Free Aerophones/Harmonica-Hohner-Special20-%s/Sustains/' % n; rx = r'_(?P<k>[A-G]#?)(?P<o>\d)(?:_rr(?P<r>\d))?\.'
        s += octave(grab(d, 'Vib/*.wav', rx, 'vibrato')) + octave(grab(d, 'Normal/*.wav', rx, 'sustain'))
        if n == 'F': s += octave(grab(d, 'Stac/*.wav', rx, 'staccato', SHORT))
    pack.build('harmonica', s, [S_VCSL], out, dict(releaseMs=90, glideMs=70, vibCents=10, vibHz=5.4, vibAmp=0.15), opt=dict(AIR, hp=180))
@recipe
def chromatic_harmonica(out):
    d = VCSL + 'Aerophones/Free Aerophones/Harmonica-Hohner-Super64/Sustains/'; rx = r'_(?P<k>[A-G]#?)(?P<o>\d)\.'
    s = octave(grab(d, 'Vib/*.wav', rx, 'vibrato')) + octave(grab(d, 'Normal/*.wav', rx, 'sustain'))
    pack.build('chromatic_harmonica', s, [S_VCSL], out, dict(releaseMs=90, glideMs=60, vibCents=10, vibHz=5.2, vibAmp=0.15), opt=dict(AIR, hp=110))


# ---------------------------------------------------------------- brass

LIP = dict(chan=0, denoise=8, catch=11, fadeIn=0.008, maxLoopEnd=4.8)
@recipe
def trumpet(out):
    d = VSCO + 'Brass/Trumpet/'
    s = octave(grab(d, 'susvib/*.wav', STAC, 'vibrato') + grab(d, 'sus/*.wav', STAC, 'sustain') + grab(d, 'stac/*.wav', STAC, 'staccato', SHORT))
    pack.build('trumpet', s, [S_VSCO], out, dict(releaseMs=110, glideMs=50, vibCents=8, vibHz=5.3, vibAmp=0.05), opt=dict(LIP, hp=140))
@recipe
def trumpet_harmon(out):
    pack.build('trumpet_harmon', octave(grab(VSCO + 'Brass/Trumpet/', 'harmonM-sus/*.wav', STAC, 'sustain')), [S_VSCO], out, dict(releaseMs=110, glideMs=60, vibCents=11, vibHz=5.2, vibDelayMs=350, vibAmp=0.05), opt=dict(LIP, hp=180))
@recipe
def trumpet_straight(out):
    pack.build('trumpet_straight', octave(grab(VSCO + 'Brass/Trumpet/', 'straightM-sus/*.wav', STAC, 'sustain')), [S_VSCO], out, dict(releaseMs=110, glideMs=50, vibCents=9, vibHz=5.3, vibDelayMs=350, vibAmp=0.05), opt=dict(LIP, hp=160))
@recipe
def horn(out):
    d = VSCO + 'Brass/F Horn/'
    s = octave(grab(d, 'sus/*.wav', SUS, 'sustain')) + octave(grab(d, 'stac/*.wav', STAC, 'staccato', SHORT))
    pack.build('horn', s, [S_VSCO], out, dict(releaseMs=170, glideMs=60, vibCents=3, attackMs=12), opt=dict(LIP, hp=60))
@recipe
def horn_stopped(out):
    pack.build('horn_stopped', octave(grab(VSCO + 'Brass/F Horn/', 'mute/*.wav', SUS, 'sustain')), [S_VSCO], out, dict(releaseMs=130, glideMs=50, vibCents=3), opt=dict(LIP, hp=80))
@recipe
def trombone(out):
    d = VSCO + 'Brass/Tenor Trombone/'
    s = octave(grab(d, 'vib/*.wav', SUS, 'vibrato')) + octave(grab(d, 'sus/*.wav', SUS, 'sustain')) + octave(grab(d, 'stac/*.wav', STAC, 'staccato', SHORT))
    pack.build('trombone', s, [S_VSCO], out, dict(releaseMs=130, glideMs=95, vibCents=8, vibHz=5.0), opt=dict(LIP, hp=50))
@recipe
def tuba(out):
    d = VSCO + 'Brass/Tuba/'
    s = octave(grab(d, 'sus/*.wav', SUS, 'sustain')) + octave(grab(d, 'stac/*.wav', STAC, 'staccato', SHORT))
    pack.build('tuba', s, [S_VSCO], out, dict(releaseMs=140, glideMs=60, vibCents=3), opt=dict(LIP, hp=28))


# ---------------------------------------------------------------- plucked strings and basses

@recipe
def nylon_guitar(out):
    s = iowa('guitar', 'Guitar.%s.*.stereo.aif', 'pluck', step=2, lo=39, hi=86, opt=dict(maxSec=5))
    pack.build('nylon_guitar', s, [S_IOWA], out, dict(releaseMs=120, glideMs=60, tremoloHz=12, vibCents=3), opt=dict(chan=0, hp=60, fadeOut=0.8, denoise=8))


def karo_guitar(out, name, mic, n):
    d = ROOT + '/sfzinstruments/karoryfer.shinyguitar/Samples/%s/' % mic; k = r'^(?P<k>[a-g]b?)(?P<o>\d)_'
    s = octave(grab(d, '*.wav', k + r'vl(?P<v>\d)_rr(?P<r>[12])', 'pluck', dict(maxSec=3.8)) + grab(d, '*release*.wav', k + r'release_rr(?P<r>[12])', 'release', dict(maxSec=0.35), gainDb=-14))
    pack.build(name, s, [karo('Shinyguitar', 'karoryfer.shinyguitar')], out, dict(releaseMs=110, glideMs=60, tremoloHz=12, vibCents=3), opt=dict(chan=0, hp=60, fadeOut=0.8))
@recipe
def archtop_acoustic(out): karo_guitar(out, 'archtop_acoustic', 'acoustic', 1)


def fsbs(out, name, repo):
    s = []
    for f, m in files('*.flac', r'^([A-G]#?)(\d)_s\d_(soft_)?0(\d)\.', ROOT + '/freepats/%s/samples/bridge/' % repo):
        if int(m[4]) <= 2: s.append(take(f, midi(m[1], m[2]), 'pluck', 0 if m[3] else 1, int(m[4]) - 1, opt=dict(maxSec=3.8)))
    pack.build(name, octave(s), [freepats(repo.replace('-', ' ').title(), 'FreePats project', 'https://github.com/freepats/' + repo)], out, dict(releaseMs=100, glideMs=60, tremoloHz=12, vibCents=3), opt=dict(chan=0, hp=60, fadeOut=0.8))
@recipe
def electric_clean(out): fsbs(out, 'electric_clean', 'electric-guitar-fsbs-clean')
@recipe
def electric_jazz(out): fsbs(out, 'electric_jazz', 'electric-guitar-fsbs-jazz')


@recipe
def ukulele(out):
    pack.build('ukulele', octave(grab(ROOT + '/freepats/ukulele1/samples/', '*.flac', r'^(?P<k>[A-G]#?)(?P<o>\d)\.', 'pluck')), [freepats('Ukulele', 'Mateusz Dabrowski, FreePats project', 'https://github.com/freepats/ukulele1')],
               out, dict(releaseMs=90, glideMs=50, tremoloHz=12, vibCents=3), opt=dict(chan=0, hp=120, fadeOut=0.5))
@recipe
def banjo(out):
    s = []
    for f, m in files('*.wav', r'- ([A-G]#?)(\d)(?:_(\d+))?\.', ROOT + '/sfzinstruments/ganjo/Common/'):
        if int(m[3] or 1) <= 4: s.append(take(f, midi(m[1], m[2]), 'pluck', 0, int(m[3] or 1) - 1))
    pack.build('banjo', octave(s), [src('ganjo', 'itsclipping', 'https://github.com/sfzinstruments/ganjo')], out, dict(releaseMs=90, glideMs=50, tremoloHz=12, vibCents=2), opt=dict(chan=0, hp=100, fadeOut=0.4))
@recipe
def strumstick(out):
    s = octave(grab(VCSL + 'Chordophones/Composite Chordophones/Strumstick/Finger/', '*.wav', r'Main_(?P<k>[A-G]#?)(?P<o>\d)_vl(?P<v>\d)_rr(?P<r>\d)', 'pluck', dict(maxSec=5)))
    pack.build('strumstick', s, [S_VCSL], out, dict(releaseMs=100, glideMs=50, tremoloHz=12.5, vibCents=2), opt=dict(chan=0, hp=90, fadeOut=0.6))
@recipe
def dan_tranh(out):
    d = VCSL + 'Chordophones/Zithers/Dan Tranh/'
    s = octave(grab(d, 'Normal/*.wav', r'^(?P<k>[A-Gb]#?)(?P<o>\d)_(?P<v>mf|ff|f)_', 'pluck', dict(maxSec=6)))
    pack.build('dan_tranh', s, [S_VCSL], out, dict(releaseMs=350, glideMs=90, tremoloHz=12, vibCents=6, vibHz=5.0), opt=dict(chan=0, hp=90, fadeOut=0.8))
@recipe
def upright_bass(out):
    s = octave(grab(ROOT + '/sfzinstruments/karoryfer.meatbass/Samples/pizz/', '*.wav', r'^(?P<k>[a-g]b?)(?P<o>\d)_vl(?P<v>\d)_rr(?P<r>\d)', 'pluck', dict(maxSec=5)))
    pack.build('upright_bass', s, [karo('Meatbass', 'karoryfer.meatbass')], out, dict(releaseMs=150, glideMs=90), opt=dict(hp=28))
def bass(out, name, d, extra=None):
    d = ROOT + '/sfzinstruments/karoryfer.black-and-blue-basses/Samples/' + d
    s = grab(d, 'reg/*.wav', r'_(?P<k>[a-g]b?)(?P<o>\d)_(?P<v>p|mp|mf|f)_rr(?P<r>[12])', 'pluck', dict(maxSec=3.1))
    if extra: s += grab(d, 'stac/*.wav', r'_(?P<k>[a-g]b?)(?P<o>\d)_stac_rr(?P<r>[123])', 'mute', dict(maxSec=1.2))
    pack.build(name, spread(thin(octave(s), lambda k: 23 <= k <= 68), 2), [karo('Black And Blue Basses', 'karoryfer.black-and-blue-basses')], out, dict(releaseMs=100, glideMs=70, tremoloHz=9), opt=dict(chan=0, hp=26, fadeOut=0.6))
@recipe
def electric_bass(out): bass(out, 'electric_bass', 'darkblack/', True)
@recipe
def electric_bass_soft(out): bass(out, 'electric_bass_soft', 'babyblue/')


# ---------------------------------------------------------------- bells, mallets, small instruments

def mallet(out, name, d, rx, player=None, opt=None, art='pluck', stereo=False, sub=None):
    s = octave(grab(VCSL + 'Idiophones/' + d, '*.wav', rx, art))
    if sub: s = sub(s)
    pack.build(name, s, [S_VCSL], out, dict(releaseMs=900, tremoloHz=11, **(player or {})), stereo=stereo, opt=dict(dict(chan=0, fadeOut=1.0, maxSec=8), **(opt or {})))
@recipe
def vibraphone(out):
    d = VCSL + 'Idiophones/Struck Idiophones/Vibraphone/'; rx = r'_(?P<k>[A-G]#?)(?P<o>\d)_v(?P<v>\d)_rr(?P<r>\d)'
    s = octave(grab(d, 'Soft Mallets/*.wav', rx, 'pluck')); h = octave(grab(d, 'Hard Mallets/*.wav', rx, 'pluck'))
    for q in s: q['rr'] = 0
    for q in h: q['vel'] += 2; q['rr'] = 0
    pack.build('vibraphone', s + h, [S_VCSL], out, dict(releaseMs=700, tremoloHz=11), opt=dict(chan=0, maxSec=9, fadeOut=1.5))
@recipe
def vibraphone_bowed(out): mallet(out, 'vibraphone_bowed', 'Struck Idiophones/Vibraphone/Bowed/', RX, dict(attackMs=30), dict(endings=False, fadeIn=0.03, down=14), 'sustain')
@recipe
def marimba(out): mallet(out, 'marimba', 'Struck Idiophones/Marimba/', r'_(?P<k>[A-G]#?)(?P<o>\d)_(?P<v>soft|med|loud)_', opt=dict(maxSec=4))
@recipe
def balafon(out): mallet(out, 'balafon', 'Struck Idiophones/Balafon/Traditional Mallet/', r'_(?P<k>[A-G]#?)(?P<o>\d)_vl(?P<v>\d)_rr(?P<r>\d)', opt=dict(maxSec=3))
@recipe
def xylophone(out): mallet(out, 'xylophone', 'Struck Idiophones/Xylophone/Medium Mallets/', r'_(?P<k>[A-G]#?)(?P<o>\d)_(?P<v>pp|ff)_', opt=dict(maxSec=2.5))
@recipe
def glockenspiel(out): mallet(out, 'glockenspiel', 'Struck Idiophones/Glockenspiel/', r'_(?P<v>soft|medium|loud)_(?P<k>[A-G]#?)(?P<o>\d)_', opt=dict(maxSec=5))
@recipe
def tubular_bells(out): mallet(out, 'tubular_bells', 'Struck Idiophones/Tubular Bells 2/', r'_(?P<k>[A-G]#?)(?P<o>\d)_v(?P<v>\d)', dict(releaseMs=2500) and {}, dict(maxSec=10, fadeOut=3))
@recipe
def hand_chimes(out): mallet(out, 'hand_chimes', 'Struck Idiophones/Hand Chimes/', r'_(?P<k>[A-G]#?)(?P<o>\d)_', opt=dict(maxSec=8, fadeOut=2))
@recipe
def kalimba(out):
    d = VCSL + 'Idiophones/Plucked Idiophones/'
    s = octave(grab(d, 'Kalimba, Kenya/*.wav', r'_(?P<k>[A-G]#?)(?P<o>\d)_k', 'pluck'))
    count = {}
    for q in s: q['rr'] = count.get(q['key'], 0); count[q['key']] = q['rr'] + 1
    pack.build('kalimba', s, [S_VCSL], out, dict(releaseMs=700, tremoloHz=11), opt=dict(chan=0, maxSec=5, fadeOut=0.8))
@recipe
def mbira(out):
    s = octave(grab(VCSL + 'Idiophones/Plucked Idiophones/Mbira dzaVadzimu Nyamaropa, Zimbabwe, Low B/', '*.wav', r'_(?P<k>[A-G]#?)(?P<o>\d)_', 'pluck')); count = {}
    for q in s: q['rr'] = count.get(q['key'], 0); count[q['key']] = q['rr'] + 1
    pack.build('mbira', s, [S_VCSL], out, dict(releaseMs=700, tremoloHz=11), opt=dict(chan=0, maxSec=5, fadeOut=0.8))
@recipe
def handpan(out):
    s = octave(grab(ROOT + '/freepats/hang-d-minor/samples/', '*.flac', r'^(?P<k>[A-G]b?)(?P<o>\d)_0(?P<r>[1-5])', 'pluck'))
    pack.build('handpan', s, [freepats('Hang in D minor', 'Mar, Gonzalo and Roberto, FreePats project', 'https://github.com/freepats/hang-D-minor')], out, dict(releaseMs=900, tremoloHz=11), stereo=True, opt=dict(maxSec=5, fadeOut=1.0, denoise=8))
@recipe
def wine_glass(out):
    d = VCSL + 'Idiophones/Friction Idiophones/Wine Glasses/Sustains/'
    s = octave(grab(d, 'Slow/*.wav', r'_(?P<k>[A-G]#?)(?P<o>\d)_', 'sustain'))
    pack.build('wine_glass', s, [S_VCSL], out, dict(releaseMs=900, attackMs=60, swell=0.8), opt=dict(chan=0, endings=False, fadeIn=0.03, down=14))
@recipe
def bagpipe(out):
    s = octave(grab(ROOT + '/freepats/bagpipe/samples/', '*.flac', r'^(?P<k>[A-G]#?)(?P<o>\d)_3(?P<r>\d)', 'sustain'))
    for q in s: q['rr'] -= 1
    pack.build('bagpipe', s, [freepats('Bagpipe', 'Gilles Sadowski, FreePats project', 'https://github.com/freepats/bagpipe')], out, dict(releaseMs=70, swell=0.0, legatoMs=20), opt=dict(chan=0, endings=False, hp=150))
@recipe
def timpani(out):
    s = []
    for f, m in files('*.wav', r'Timpani(\d[A-D])_hit_v(\d)_rr(\d)', VCSL + 'Membranophones/Struck Membranophones/Timpani 2/Hit/'):
        s.append(take(f, None, 'pluck', {'2': 0, '3': 1, '5': 2}.get(m[2], 1), int(m[3]) - 1, id=m[1]))
    # A kettledrum's note is its strongest partial; the rest of the spectrum is not harmonic to it. The last four drums are effects, not notes.
    pitch = {}
    for i in ('1A', '1B', '1C', '1D', '2A', '2B', '3A', '3B', '3C', '4A'):
        x = dsp.fold(next(q for q in s if q['id'] == i and q['vel'] == 1)['load']()); o = dsp.onset(x); y = x[0, o + 6000:o + 6000 + 88200]; f = np.abs(np.fft.rfft(y * np.hanning(len(y)), 1 << 19)); hz = np.arange(len(f)) * 44100 / (1 << 19)
        f[(hz < 60) | (hz > 280)] = 0; pitch[i] = dsp.key_of(hz[f.argmax()])
    def own(q):
        # The skin was not tuned alike for every stroke: each keeps the pitch it has, as long as it is this drum's note.
        x = dsp.fold(q['load']()); o = dsp.onset(x); y = x[0, o + 6000:o + 6000 + 66150]; f = np.abs(np.fft.rfft(y * np.hanning(len(y)), 1 << 19)); hz = np.arange(len(f)) * 44100 / (1 << 19); c = dsp.hz(pitch[q['id']])
        f[(hz < c * 2 ** (-0.8 / 12)) | (hz > c * 2 ** (0.8 / 12))] = 0; return dsp.key_of(hz[f.argmax()])
    s = [dict(q, key=own(q), trust=True) for q in s if q['id'] in pitch]
    pack.build('timpani', s, [S_VCSL], out, dict(releaseMs=700, tremoloHz=13), opt=dict(chan=0, maxSec=4, fadeOut=1.0))


# ---------------------------------------------------------------- drums and percussion

def hits(sound, d, pattern, rx=r'', layers=0, opt=None, mics=None, gainDb=0, pan=None):
    """Hits of one drum sound. Without groups in the name the files are takes of one dynamic; layers cuts a long row of dynamics into that many."""
    s = []
    for f, m in files(pattern, rx, d):
        g = m.groupdict(); v = g.get('v'); v = 0 if v is None else ORDER.index(v) if v in ORDER else int(v)
        def load(f=f):
            x = dsp.load(f)
            for name, gain in (mics or {}).items():
                y = dsp.load(f.replace(*name)); n = min(x.shape[1], y.shape[1]); y = y if y.shape[0] == x.shape[0] else np.repeat(dsp.fold(y), x.shape[0], 0); x = x[:, :n] + gain * y[:, :n]
            return x
        s.append(dict(name=os.path.basename(f), load=load, key=None, art=sound, vel=v, rr=int(g.get('r') or 0), opt=dict(opt or {}), gainDb=gainDb, pan=pan))
    s.sort(key=lambda q: (q['vel'], q['rr'])); ranks = sorted({q['vel'] for q in s})
    for q in s: q['vel'] = ranks.index(q['vel'])
    if layers and len(ranks) > layers:
        for q in s: q['vel'] = q['vel'] * layers // len(ranks)
    seen = {}
    for q in s: q['rr'] = seen.get(q['vel'], 0); seen[q['vel']] = q['rr'] + 1
    return [q for q in s if q['rr'] < 6]


def kit(out, name, s, sources, player=None, opt=None): pack.build(name, s, sources, out, player, stereo=True, opt=dict(dict(fadeOut=0.15, depth=54), **(opt or {})))


@recipe
def kit_jazz(out):
    d = ROOT + '/sfzinstruments/virtuosity_drums/Samples/oh/'; mic = {('/oh/', '/mid/'): 0}; mic = None
    f = lambda snd, sub, art, layers=0, sec=2.5, **k: hits(snd, d, '%s/oh_%s_%s_vl*.flac' % (sub, sub, art), r'_vl(?P<v>\d+)(?:_rr(?P<r>\d))?\.', layers, dict(maxSec=sec, **k))
    s = f('KICK', 'kick', 'snon', sec=1.2) + f('KICK_SOFT', 'kick', 'snoff', sec=1.2) + f('SNARE', 'snare', 'center', 5, 1.2) + f('SNARE_GHOST', 'snare', 'offcenter', 6, 0.8) + f('RIM', 'snare', 'crossstick', 3, 0.6)
    s += f('HAT_CLOSED', 'hh', 'closed', sec=0.7) + f('HAT_OPEN', 'hh', 'half', sec=2.2) + f('HAT_PEDAL', 'hh', 'pedal', sec=0.5) + f('RIDE', 'ride', 'ride', sec=3.2) + f('RIDE_BELL', 'ride', 'bell', sec=2.8) + f('CRASH', 'crash', 'crash', sec=3.5)
    s += f('TOM_HIGH', 'htom', 'center', 4, 1.8) + f('TOM_LOW', 'ltom', 'center', 4, 2.0)
    # Ghost notes are the soft half of what was recorded.
    s = [q for q in s if q['art'] != 'SNARE_GHOST' or q['vel'] < 3]
    kit(out, 'kit_jazz', s, [src('Virtuosity Drums', 'Versilian Studios, Karoryfer Samples and others', 'https://github.com/sfzinstruments/virtuosity_drums')])


@recipe
def kit_brush(out):
    d = ROOT + '/sfzinstruments/karoryfer.swirly-drums/Samples/'; both = {('_top', '_btm'): 0.35}
    f = lambda snd, sub, pat='*', layers=4, sec=2.0, mics=None: hits(snd, d, sub + '/' + pat + '.wav', r'_vl(?P<v>\d+)_rr(?P<r>\d)', layers, dict(maxSec=sec), mics)
    s = f('SNARE', 'snare_main', '*_top', 4, 0.9, both) + f('SNARE_GHOST', 'snare_edge', '*_top', 3, 0.8, both) + f('BRUSH_TAP', 'snare_dig', '*_top', 3, 0.7, both)
    s += hits('BRUSH_SWEEP', d, 'snare_stir/stir_dl[12]_rr*.wav', r'_dl(?P<v>\d)_rr(?P<r>\d)', 0, dict(maxSec=0.9, fadeIn=0.03, fadeOut=0.4, down=12))
    s += f('KICK', 'marching_kick', '*_beater', 4, 1.0, {('_beater', '_reso'): 0.7}) + f('HAT_CLOSED', 'hat_closed', sec=0.6) + f('HAT_OPEN', 'hat_half', sec=1.8) + f('HAT_PEDAL', 'hat_foot', layers=3, sec=0.5) + f('RIDE', 'ride', sec=3.0) + f('CRASH', 'crash', layers=3, sec=3.4)
    s += f('TOM_LOW', 'tom_floor', layers=3, sec=1.5) + f('TOM_MID', 'tom_mlow', layers=3, sec=1.3) + f('TOM_HIGH', 'tom_mhi', layers=3, sec=1.2)
    kit(out, 'kit_brush', s, [karo('Swirly Drums', 'karoryfer.swirly-drums')])


@recipe
def percussion(out):
    d = ROOT + '/sfzinstruments/virtuosity_drums/Samples/perc/mid/'; v = VCSL + 'Idiophones/Struck Idiophones/'; m = VCSL + 'Membranophones/Struck Membranophones/'
    rx = r'_v(?P<v>\d)_rr(?P<r>\d)'; s = []
    s += hits('CONGA_LOW', d, 'tumba/*HitN*.wav', r'HitN_(?P<v>\d+)_\d+_rr(?P<r>\d)', 0, dict(maxSec=1.4)) + hits('CONGA_HIGH', d, 'conga/*HitN*.wav', r'HitN_(?P<v>\d+)_\d+_rr(?P<r>\d)', 0, dict(maxSec=1.2)) + hits('CONGA_SLAP', d, 'conga/*HitHM1*.wav', r'HitHM1_(?P<v>\d+)_\d+_rr(?P<r>\d)', 0, dict(maxSec=0.8))
    s += hits('BONGO_LOW', d, 'bongol/*.wav', rx, 0, dict(maxSec=0.8)) + hits('BONGO_HIGH', d, 'bongoh/*.wav', rx, 0, dict(maxSec=0.7)) + hits('CLAVE', d, 'claves/*.wav', rx, 0, dict(maxSec=0.5)) + hits('COWBELL', d, 'cowbell/*.wav', rx, 0, dict(maxSec=0.7))
    s += hits('TRIANGLE', d, 'triangle/*Hit_*.wav', rx, 0, dict(maxSec=3.0)) + hits('GUIRO', d, 'guiro/*Fast*.wav', r'rr(?P<r>\d)', 0, dict(maxSec=0.6, down=16)) + hits('SLEIGH_BELLS', d, 'sleighbells/*.wav', r'rr(?P<r>\d)', 0, dict(maxSec=0.9))
    s += hits('SHAKER', v, 'Shaker, Small/*HighFaster*.wav', r'', 0, dict(maxSec=0.35, down=18)) + hits('CABASA', d, 'cabasa/*_v1_*.wav', r'rr(?P<r>\d)', 0, dict(maxSec=0.4, down=18)) + hits('TAMBOURINE', d, 'tambourine/*.wav', r'rr(?P<r>\d+)', 0, dict(maxSec=0.6, down=22))
    s += hits('CLAP', v, 'Claps/Clap_*.wav', r'rr(?P<r>\d)', 0, dict(maxSec=0.7)) + hits('WOODBLOCK', v, 'Woodblock/wood_click_*.wav', r'click_(?P<v>pp|mp|ff|f)', 3, dict(maxSec=0.5))
    s += hits('CAJON_BASS', v, 'Cajon/Cajon_hit3*.wav', r'_(?P<v>p|mp|f)_rr(?P<r>\d)', 0, dict(maxSec=0.8)) + hits('CAJON_SLAP', v, 'Cajon/Cajon_hit1*.wav', r'_(?P<v>mp|fff|f)_rr(?P<r>\d)', 0, dict(maxSec=0.6)) + hits('CAJON_TIP', v, 'Cajon/Cajon_hit1_mp*.wav', r'_rr(?P<r>\d)', 0, dict(maxSec=0.4, hp=160))
    s += hits('LOG', v, 'Slit Drum/*.wav', r'', 0, dict(maxSec=1.0))
    kit(out, 'percussion', s, [src('Virtuosity Drums', 'Versilian Studios, Karoryfer Samples and others', 'https://github.com/sfzinstruments/virtuosity_drums'), S_VCSL])


@recipe
def goblet_drums(out):
    d = ROOT + '/sfzinstruments/karoryfer.swirly-drums/Samples/'
    # The djembe was recorded as one row of 12 strokes from finger to full hand; the loud ones carry the bass tone, the middle ones the open rim.
    rx = r'_vl(?P<v>\d+)_rr(?P<r>\d)'
    s = [q for q in hits('DJEMBE_BASS', d, 'djembe/*.wav', r'_vl(?P<v>6|8|11|12)_rr(?P<r>\d)', 0, dict(maxSec=1.1))] + hits('DJEMBE_TONE', d, 'djembe/*.wav', r'_vl(?P<v>3|4|5|7)_rr(?P<r>\d)', 0, dict(maxSec=0.7, hp=140)) + hits('DJEMBE_SLAP', d, 'djembe/*.wav', r'_vl(?P<v>9|10)_rr(?P<r>\d)', 0, dict(maxSec=0.7, hp=190))
    kit(out, 'goblet_drums', s, [karo('Swirly Drums', 'karoryfer.swirly-drums')])


@recipe
def wind_tubes(out): mallet(out, 'wind_tubes', 'Struck Idiophones/Tubular Glockenspiel/', r'^(?P<k>[A-G]#?)(?P<o>\d)_(?P<v>quiet|medium|loud)', opt=dict(maxSec=6, fadeOut=2))
@recipe
def gong(out):
    """One gong has no note of its own; the partial that stays (142 Hz) is called its pitch."""
    d = VCSL + 'Idiophones/Struck Idiophones/Gong 1/'
    s = [take(d + 'gong_%s.wav' % f, 49.5, 'pluck', v, r) for f, v, r in (('p', 0, 0), ('2_mp', 0, 1), ('mf', 1, 0), ('2_f', 1, 1), ('f', 2, 0))]
    pack.build('gong', s, [S_VCSL], out, dict(releaseMs=2500), stereo=True, opt=dict(maxSec=14, fadeOut=5))
@recipe
def cowbells(out):
    d = VCSL + 'Idiophones/Struck Idiophones/Cowbells/'
    s = [take(d + 'Cowbell%d_Normal_v%d_rr1_Mid.wav' % (n, v), k, 'pluck', v - 2, trust=True) for n, k in ((2, 69.71), (1, 76.85)) for v in (2, 3)]
    pack.build('cowbells', s, [S_VCSL], out, dict(releaseMs=500), opt=dict(chan=0, maxSec=2, fadeOut=0.4))


@recipe
def tabla(out):
    """Single strokes of professional players. The files end about half a second after the stroke, so the last tenth fades."""
    d = DL + '/tabla/wav/'; s = []; rx = r'_Test(?P<r>\d+)'
    # Which stroke is open, closed or on the rim was measured: length, pitch and treble of every group.
    for sound, names in (('DUM', ('Ge', 'Dh')), ('TEK', ('Na',)), ('KA', ('T',)), ('SAK', ('Ta',)), ('ROLL', ('Tr',)), ('OPEN', ('Di',)), ('TIN', ('Tin',)), ('TI', ('Ti',)), ('KE', ('Ka',)), ('RING', ('N',))):
        q = [x for n in names for x in hits(sound, d, n + '_*.wav', r'', 0, dict(maxSec=0.6, fadeOut=0.12))]
        for r, x in enumerate(q[:9]): x['rr'] = r; x['vel'] = 0; s.append(x)
    kit(out, 'kit_tabla', s, [S_TABLA])


@recipe
def orchestral_drums(out):
    m = VCSL + 'Membranophones/Struck Membranophones/'; v = VCSL + 'Idiophones/Struck Idiophones/'; rx = r'_v(?P<v>\d)_rr(?P<r>\d)'; s = []
    s += hits('KICK', m, 'Bass Drum 1/*.wav', rx, 0, dict(maxSec=2.5)) + hits('SNARE', m, 'Snare Drum, Modern 1/*HitSN*.wav', rx, 0, dict(maxSec=0.9)) + hits('SNARE_OFF', m, 'Snare Drum, Modern 1/*HitNS*.wav', rx, 0, dict(maxSec=0.8))
    s += hits('TOM_HIGH', m, 'Tom 1/Mallet/*HitM*.wav', rx, 0, dict(maxSec=1.6)) + hits('TOM_LOW', m, 'Tom 2/Mallet/*HitM*.wav', rx, 0, dict(maxSec=1.8)) + hits('CYMBAL', v, 'Suspended Cymbal 1/susCymb1_hit_*1.wav', r'hit_(?P<v>pp|mp|f|fff)1', 0, dict(maxSec=5)) + hits('CLASH', v, 'Clash Cymbals 1/*.wav', r'crash1_(?P<v>pp|mp|mf|ff)(?P<r>\d)', 3, dict(maxSec=5))
    s += hits('FIELD', m, 'Snare Drum, Rope Tension/Low/*_sn_*.wav', r'_vl(?P<v>\d)_rr(?P<r>\d)', 0, dict(maxSec=1.0)) + hits('FIELD_OFF', m, 'Snare Drum, Rope Tension/Low/*_ns_*.wav', r'_vl(?P<v>\d)_rr(?P<r>\d)', 0, dict(maxSec=1.0)) + hits('FIELD_HIGH', m, 'Snare Drum, Rope Tension/Hi/*.wav', r'_vl(?P<v>\d)_rr(?P<r>\d)', 0, dict(maxSec=0.9))
    kit(out, 'orchestral_drums', s, [S_VCSL])


# ---------------------------------------------------------------- sections put together from single players

def blend(keys, art, sources, opt=None):
    """Several recordings sounding as one: every source is retuned from its nearest note, lined up at the onset, placed and summed.
    A source is (takes, gain, place from -1 to 1, cents off, seconds late, how many neighbours away to look for another take)."""
    from fractions import Fraction
    from scipy.signal import resample_poly
    S = []; true = {}
    def tuned(q):
        """The recording from its onset, and the key it really has."""
        if q['name'] not in true:
            x = dsp.fold(q['load']()); o = dsp.onset(x, 20, 2.5); f = dsp.f0(x[:, o + 6000:], dsp.hz(q['key'] - 0.8), dsp.hz(q['key'] + 0.8), 0.6)
            true[q['name']] = dsp.key_of(f) if f else q['key']
            if true[q['name']] is None: true[q['name']] = q['key']
        x = dsp.fold(q['load']()); return x[:, max(0, dsp.onset(x, 20, 2.5) - 220):], true[q['name']]
    def load(k):
        parts = []
        for takes, gain, place, cents, late, away in sources:
            near = sorted({q['key'] for q in takes}, key=lambda t: (abs(t - k), t))
            if not near or abs(near[0] - k) > 6: continue
            pick = near[min(away, len(near) - 1)]
            if abs(pick - k) > 8: pick = near[0]
            own = sorted((q for q in takes if q['key'] == pick), key=lambda q: q['vel']); q = own[len(own) * 2 // 3]; x, real = tuned(q)
            r = Fraction(2 ** ((real - k - cents / 100) / 12)).limit_denominator(700); y = resample_poly(x[0], r.numerator, r.denominator)
            body = y[8000:60000] if len(y) > 20000 else y; y = y * (gain * 0.1 / (np.sqrt(np.mean(body ** 2)) + 1e-9)); parts.append((np.concatenate([np.zeros(int(late * 44100)), y]), place))
        if not parts: return None
        n = min(len(y) for y, _ in parts); out = np.zeros((2, n))
        for y, place in parts: out += np.stack([y[:n] * np.sqrt((1 - place) / 2), y[:n] * np.sqrt((1 + place) / 2)])
        return out
    for k in keys: S.append(dict(name='%s %d' % (art, k), load=lambda k=k: load(k), key=k, art=art, vel=0, rr=0, opt=dict(opt or {})))
    return S


def vsco(sub, rx, art='sustain', lo=0, hi=127):
    return thin(octave(grab(VSCO, sub, rx, art)), lambda k: lo <= k <= hi)


SECTION = dict(maxLoopEnd=5.5, loop=(1.8, 4.0), fadeIn=0.012)
@recipe
def horns(out):
    h = vsco('Brass/F Horn/sus/*.wav', SUS); st = vsco('Brass/F Horn/stac/*.wav', STAC)
    s = blend(range(41, 78, 3), 'sustain', [(h, 1, -0.5, -4, 0, 0), (h, 0.9, -0.1, 5, 0.012, 1), (h, 0.9, 0.35, 2, 0.02, 2)]) + blend(range(41, 78, 3), 'staccato', [(st, 1, -0.4, -4, 0, 0), (st, 0.9, 0.3, 4, 0.008, 1)], SHORT)
    pack.build('horns', s, [S_VSCO], out, dict(releaseMs=200, glideMs=60, vibCents=0, attackMs=15), stereo=True, opt=SECTION)
@recipe
def trombones(out):
    t = vsco('Brass/Tenor Trombone/sus/*.wav', SUS); u = vsco('Brass/Tuba/sus/*.wav', SUS); st = vsco('Brass/Tenor Trombone/stac/*.wav', STAC)
    s = blend(range(36, 73, 3), 'sustain', [(t, 1, -0.45, -4, 0, 0), (t, 0.9, 0, 4, 0.014, 1), (t, 0.9, 0.4, 1, 0.02, 2), (thin(u, lambda k: k < 48), 0.8, 0.1, 0, 0.01, 0)]) + blend(range(39, 73, 3), 'staccato', [(st, 1, -0.4, -4, 0, 0), (st, 0.9, 0.3, 4, 0.008, 1)], SHORT)
    pack.build('trombones', s, [S_VSCO], out, dict(releaseMs=180, glideMs=70, vibCents=0, attackMs=12), stereo=True, opt=SECTION)
@recipe
def brass(out):
    """Trumpets on top, trombones below, a horn in the middle."""
    t = vsco('Brass/Trumpet/sus/*.wav', STAC); b = vsco('Brass/Tenor Trombone/sus/*.wav', SUS); h = vsco('Brass/F Horn/sus/*.wav', SUS)
    ts = vsco('Brass/Trumpet/stac/*.wav', STAC); bs = vsco('Brass/Tenor Trombone/stac/*.wav', STAC); hs = vsco('Brass/F Horn/stac/*.wav', STAC)
    s = blend(range(43, 85, 3), 'sustain', [(t, 1, -0.45, -3, 0, 0), (t, 0.8, -0.2, 4, 0.010, 1), (b, 1, 0.45, 0, 0.006, 0), (h, 0.7, 0.15, 3, 0.012, 0)])
    s += blend(range(43, 85, 3), 'staccato', [(ts, 1, -0.45, -3, 0, 0), (bs, 1, 0.45, 2, 0.004, 0), (hs, 0.7, 0.1, 0, 0.006, 0)], SHORT)
    pack.build('brass', s, [S_VSCO], out, dict(releaseMs=130, glideMs=40, vibCents=0), stereo=True, opt=SECTION)
@recipe
def saxes(out):
    d = VCSL + 'Aerophones/Reed Aerophones/'; rx = r'_(?P<k>[A-G]#?)(?P<o>\d)_vl(?P<v>\d)'
    ten = octave(grab(d, 'Tenor Saxophone/Non-Vibrato/*.wav', rx, 'sustain')); sop = octave(grab(d, 'Saxello/Non-Vibrato/*.wav', rx, 'sustain')); alt = iowa('altosaxophone', 'AltoSax.NoVib.%s.*', 'sustain', dyn=('mf',))
    ts = octave(grab(d, 'Tenor Saxophone/Staccato/*.wav', rx, 'staccato')); ss = octave(grab(d, 'Saxello/Staccato/*.wav', rx, 'staccato'))
    bar = octave(grab(ROOT + '/sfzinstruments/karoryfer.bear-sax/Samples/', '*.wav', r'^(?P<k>[a-g]b?)(?P<o>\d)_looped_(?P<v>f)', 'sustain'))
    s = blend(range(44, 85, 3), 'sustain', [(alt, 1, -0.45, -3, 0, 0), (alt, 0.8, -0.15, 5, 0.012, 1), (ten, 1, 0.4, 2, 0.006, 0), (thin(bar, lambda k: k < 58), 0.8, 0.15, 0, 0.01, 0), (sop, 0.6, 0.1, -2, 0.01, 0)])
    s += blend(range(44, 85, 3), 'staccato', [(ts, 1, 0.4, 0, 0, 0), (ss, 0.8, -0.3, 3, 0.005, 0), (ts, 0.8, -0.1, -4, 0.006, 1)], SHORT)
    pack.build('saxes', s, [S_VCSL, S_IOWA, karo('Bear Sax', 'karoryfer.bear-sax')], out, dict(releaseMs=130, glideMs=60, vibCents=0), stereo=True, opt=SECTION)
@recipe
def woodwinds(out):
    fl = vsco('Woodwinds/Flute/susNV/*.wav', r'_(?P<k>[A-G]#?)(?P<o>\d)_v(?P<v>\d)_(?P<r>\d)'); ob = vsco('Woodwinds/Oboe/Sus/*.wav', SUS); cl = vsco('Woodwinds/Clarinet/susLong/*.wav', STAC); bn = vsco('Woodwinds/Bassoon/sus/*.wav', SUS)
    s = blend(range(48, 90, 3), 'sustain', [(fl, 1, -0.45, -3, 0, 0), (ob, 0.55, -0.1, 3, 0.012, 0), (cl, 1, 0.25, 0, 0.006, 0), (bn, 0.7, 0.45, 2, 0.01, 0)])
    pack.build('woodwinds', s, [S_VSCO], out, dict(releaseMs=170, glideMs=50, vibCents=0, attackMs=15), stereo=True, opt=SECTION)


@recipe
def didgeridoo(out):
    s = []
    for f, _ in list(files('*_Sus*.wav', r'', VCSL + 'Aerophones/Lip Aerophones/Didgeridoo/'))[:2]:      # the third is an overtone, not the drone
        x = dsp.fold(dsp.load(f)); p = dsp.f0(x[:, 44100:], 40, 160, 0.4)
        if p: s.append(take(f, int(round(dsp.key_of(p))), 'sustain', 0, len(s)))
    pack.build('didgeridoo', s, [S_VCSL], out, dict(releaseMs=160, attackMs=20), opt=dict(chan=0, hp=35, maxLoopEnd=7))


def main(a):
    jobs = 1
    if a and a[0] == '-j': jobs = int(a[1]); a = a[2:]
    if not a: sys.exit(__doc__)
    out, names = a[0], a[1:] or list(RECIPES); os.makedirs(out, exist_ok=True)
    if jobs == 1:
        for n in names: RECIPES[n](out)
    else:
        from multiprocessing import Pool
        with Pool(jobs, maxtasksperchild=1) as p: p.starmap(_one, [(n, out) for n in names], chunksize=1)
def _one(n, out):
    try: RECIPES[n](out)
    except (Exception, SystemExit) as e: print('%s FAILED: %r' % (n, e), flush=True)


if __name__ == '__main__': main(sys.argv[1:])
