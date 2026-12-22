#!/usr/bin/env python3
"""Voices out of VocalSet: twenty singers, each alone in a room, singing scales, arpeggios and long notes on plain vowels.

    python3 voices.py <VocalSet11.zip> <folder for the note list> <packs folder> [names]

A choir here is built: every note is a group of single singers, each with a tuning, an entry, a seat and a loop length of
their own, so that they never breathe or beat together. The app has to say so; the pack's "about" does."""
import collections, io, json, multiprocessing as mp, os, pickle, re, sys, zipfile
import numpy as np, soundfile as sf
import pack
SR = 44100; Z = None
VOCALSET = dict(title='VocalSet: A Singing Voice Dataset', author='Julia Wilkins, Prem Seetharaman, Alison Wahl, Bryan Pardo', url='https://zenodo.org/record/1442513', licence='CC BY 4.0',
                licenceUrl='https://creativecommons.org/licenses/by/4.0/', changes='sung notes cut out of scales and long tones, tuned, extended, singers put together, re-encoded')


def _start(z): global Z; Z = z
def track(y,lo=70,hi=1300):
    N = 4096; d=y[:len(y)//2*2].reshape(-1,2).mean(1); sr=SR/2; W=1536; h=220.5; n=int((len(d)-W)/h); 
    if n<20: return None
    ix=(np.arange(n)*h).astype(int)[:,None]+np.arange(W); fr=d[ix]; fr=fr-fr.mean(1,keepdims=True); en=(fr**2).mean(1); F=np.fft.rfft(fr*np.hanning(W),N,axis=1); r=np.fft.irfft(np.abs(F)**2,N,axis=1)[:,:W]; w=np.fft.irfft(np.abs(np.fft.rfft(np.hanning(W),N))**2,N)[:W]; r=r/(r[:,:1]+1e-12)/(w/w[0]+1e-3)
    a,b=int(sr/hi),int(sr/lo); s=r[:,a:b]; mx=s.max(1); k=np.zeros(n,int)
    pk=(s[:,1:-1]>s[:,:-2])&(s[:,1:-1]>=s[:,2:])&(s[:,1:-1]>.88*mx[:,None]); k=np.argmax(pk,1)+1; good=pk.any(1)&(mx>.6)
    i=np.arange(n); y0,y1,y2=s[i,k-1],s[i,k],s[i,np.minimum(k+1,s.shape[1]-1)]; de=np.where(abs(y0-2*y1+y2)>1e-9,.5*(y0-y2)/(y0-2*y1+y2),0); p=69+12*np.log2(sr/(a+k+de)/440); p[~good]=np.nan; return p,en
def one(n):
    z = zipfile.ZipFile(Z); x, sr=sf.read(io.BytesIO(z.read(n)),always_2d=True)
    if sr!=SR: return []
    y=x.mean(1); t=track(y)
    if t is None: return []
    p,en=t; lv=10*np.log10(en+1e-12); top=np.percentile(lv,95); out=[]; i=0; m=len(p)
    while i<m:
        if np.isnan(p[i]) or lv[i]<top-25: i+=1; continue
        j=i; c=p[i]; q=[p[i]]; bad=0
        while j+1<m and bad<6:
            j+=1
            c=np.median(q[-30:]); 
            if np.isnan(p[j]) or abs(p[j]-c)>1.1 or lv[j]<top-30: bad+=1
            else: q.append(p[j]); bad=0
        if (j-i)>60: out.append((n,i/100,j/100,float(np.median(q)),float(np.std(q)),float(np.median(lv[i:j])),float(np.percentile(lv,2)),x.shape[1]))
        i=j+1
    return out


def notes(z, cache):
    """(file, begin, end, key, spread of the pitch, level, floor, channels) of every steadily sung note."""
    f = os.path.join(cache, 'vocalset-notes.pkl')
    if os.path.exists(f): return pickle.load(open(f, 'rb'))     # own intermediate result only
    n = [x for x in zipfile.ZipFile(z).namelist() if x.lower().endswith('.wav') and not x.startswith('__') and re.search(r'long_tones/(straight|pp|forte|messa)|(scales|arpeggios)/(slow_piano|slow_forte|vibrato|straight)', x) and re.search(r'_[aou]\.wav$', x)]
    with mp.Pool(2, _start, (z,)) as p: r = [s for q in p.imap_unordered(one, n, 8) for s in q]
    r.sort(); pickle.dump(r, open(f, 'wb')); return r


class Room:
    def __init__(self, z, cache):
        self.z = zipfile.ZipFile(z); self.n = collections.defaultdict(list)
        for f, a, b, k, sd, lv, floor, ch in notes(z, cache):
            q = f.split('/'); self.n[(q[1], f[-5])].append(dict(f=f, a=a, b=b, key=k, sd=sd, loud='forte' in f, soft='piano' in f or '/pp' in f, long='long_tones' in f, straight='straight' in f))
        self.kept = {}

    def cut(self, t, before=0.0, after=0.0):
        if t['f'] not in self.kept:
            if len(self.kept) > 60: self.kept.clear()
            x, _ = sf.read(io.BytesIO(self.z.read(t['f'])), always_2d=True); self.kept[t['f']] = x.mean(1)
        x = self.kept[t['f']]; return x[max(0, int((t['a'] - before) * SR)):int((t['b'] + after) * SR)]

    def pick(self, singer, vowel, key, loud, reach, least, skip=0, steady=0.62, calm=1.0):
        c = [t for t in self.n[(singer, vowel)] if abs(t['key'] - key) <= reach and t['b'] - t['a'] >= least and t['sd'] < steady]
        c.sort(key=lambda t: abs(t['key'] - key) * 0.8 + (0 if t['loud'] == loud else 0.7) + (0.6 if t['soft'] == loud else 0) - min(t['b'] - t['a'], 2.2) * 0.5 + t['sd'] * calm)
        return c[skip % len(c)] if c else None


def resample(y, semis):
    r = 2 ** (semis / 12); n = int(len(y) / r); return np.interp(np.arange(n) * r, np.arange(len(y)), y) if abs(semis) < 1e-6 else _sinc(y, r, n)


def _sinc(y, r, n):
    t = np.arange(n) * r; i = np.floor(t).astype(int); f = t - i; o = np.zeros(n); c = min(1, 1 / r)
    for k in range(-15, 17): j = np.clip(i + k, 0, len(y) - 1); o += y[j] * np.sinc((f - k) * c) * c * (0.5 + 0.5 * np.cos(np.pi * np.clip((f - k) / 16.5, -1, 1)))
    return o


def endless(y, sec, rng, period):
    """The steady middle of a note, joined to itself where the waveforms fit, until it is [sec] long."""
    e = int(0.09 * SR); y = y[e:len(y) - e]; xf = int(min(0.16 * SR, len(y) * 0.22)); w = np.sin(np.linspace(0, np.pi / 2, xf)) ** 2; out = y.copy(); need = int(sec * SR); P = int(period * 1.1) + 1
    while len(out) < need:
        lo = int(len(y) * rng.uniform(0.0, 0.3)); tail = out[-xf:]; tail = tail - 0; best = None
        for s in range(lo, min(lo + P, len(y) - xf - 1), 2):
            c = float(np.dot(tail[::3], y[s:s + xf:1][::3]))
            if best is None or c > best[0]: best = (c, s)
        s = best[1]; out = np.concatenate([out[:-xf], tail * (1 - w) + y[s:s + xf] * w, y[s + xf:]])
    return out[:need]


def level(y): return np.sqrt(np.mean(y ** 2)) + 1e-9


def group(room, singers, vowel, key, loud, rr, sec=6.4, straightness=0.62):
    rng = np.random.default_rng([key, int(loud), rr, ord(vowel)]); n = int(sec * SR); out = np.zeros((2, n)); used = 0; order = list(singers); rng.shuffle(order)
    for s in order:
        t = None
        # Ten soloists with a soloist's vibrato are no choir: notes sung straight come first, even from a little further away.
        for reach, least, steady in ((2.1, 0.75, 0.24), (3.2, 0.7, 0.34), (4.2, 0.7, 0.5), (6.5, 0.7, straightness)):
            t = room.pick(s, vowel, key, loud, reach, least, rr, steady, 5.0)
            if t: break
        if t is None: continue
        y = resample(room.cut(t), key + rng.normal(0, 0.07) - t['key'])
        if len(y) < 0.5 * SR: continue
        y = endless(y / level(y), sec, rng, SR / pack.dsp.hz(key)); late = int(rng.uniform(0, 0.055) * SR); up = int(rng.uniform(0.05, 0.12) * SR)
        y = np.concatenate([np.zeros(late), y])[:n]; y[late:late + up] *= np.sin(np.linspace(0, np.pi / 2, up)) ** 2
        # A slow swell and sag of their own, as breath runs out and comes back.
        g = np.interp(np.arange(n), np.linspace(0, n, 9), 10 ** (rng.normal(0, 1.1, 9) / 20)) * 10 ** (rng.normal(0, 1.2) / 20); seat = rng.uniform(-0.75, 0.75); a = (seat + 1) * np.pi / 4
        away = int(abs(seat) * 0.0004 * SR); y = y * g
        out[0] += np.cos(a) * np.roll(y, away if seat > 0 else 0); out[1] += np.sin(a) * np.roll(y, away if seat < 0 else 0); used += 1
    if used < 4: return None
    f = int(0.45 * SR); out[:, -f:] *= np.cos(np.linspace(0, np.pi / 2, f)) ** 2; return out / used ** 0.5 * 0.1


WOMEN = ['female%d' % i for i in range(1, 10)]; MEN = ['male%d' % i for i in (1, 2, 3, 4, 5, 6, 7, 8, 10, 11)]
BUILT = dict(en='Built from single recorded singers, not a recording of a choir.', he='נבנה מזמרים יחידים שהוקלטו, לא הקלטה של מקהלה.')


def choir(name, vowel, low, high, seats):
    def build(room, out):
        s = []
        for k in range(low, high + 1, 2):
            for loud in (False, True):
                for rr in range(2):
                    x = group(room, seats(k), vowel, k, loud, rr)
                    if x is not None: s.append(dict(name='%s %d %d %d' % (name, k, loud, rr), x=x, key=k, art='sustain', vel=int(loud), rr=rr))
        finish(name, s, out, dict(releaseMs=320, glideMs=0, attackMs=0, legatoMs=90), True, dict(loop=(2.2, 4.0), xf=0.35, settle=0.6, maxLoopEnd=5.6, down=26, hp=70), BUILT)
    return build


def solo(name, singer, vowel, low, high, semis=2):
    def build(room, out):
        s = []; about = dict(en='One recorded singer on a plain vowel.', he='זמר יחיד מוקלט על תנועה פשוטה.')
        # A soloist's long note without vibrato is the exception, and it cannot be put back in later.
        room.n[(singer, vowel)] = [t for t in room.n[(singer, vowel)] if t['sd'] > 0.28 and not t['straight']]
        have = sorted({round(t['key']) for t in room.n[(singer, vowel)] if t['b'] - t['a'] > 0.9 and t['sd'] < 0.75}); last = -99
        for k in have:
            if not low <= k <= high or k - last < semis: continue
            last = k
            for loud in (False, True):
                for rr in range(2):
                    t = room.pick(singer, vowel, k, loud, 1.2, 0.9, rr, 0.75, 0.0)
                    if not t: continue
                    # Singers slide into a note; what counts as its pitch is the part that will be held.
                    q = track(room.cut(t, -0.3, -0.05)); key = float(np.nanmean(q[0])) if q and np.isfinite(q[0]).sum() > 20 else t['key']
                    s.append(dict(name=os.path.basename(t['f']) + ' %d' % k, x=room.cut(t, 0.06, 0.5)[None], key=key, art='vibrato', vel=int(loud), rr=rr, trust=True))
        finish(name, s, out, dict(releaseMs=200, glideMs=85, legatoMs=60), False, dict(loop=(0.3, 2.4), xf=0.14, settle=0.18, maxLoopEnd=4.5, down=18, fadeIn=0.03, hp=90, denoise=8), about)
    return build


GRID = np.geomspace(150, 14000, 60)


def shape(x):
    """Level around every point of GRID in dB, smeared over two thirds of an octave: the vowel, without the single partials."""
    y = x[:, int(0.15 * SR):]; w = np.hanning(8192); q = np.zeros(4097); n = 0
    for i in range(0, max(1, y.shape[1] - 8192), 4096): b = y[:, i:i + 8192]; q += (np.abs(np.fft.rfft(b * w[:b.shape[1]], 8192)) ** 2).sum(0); n += 1
    f = np.arange(4097) * SR / 8192
    return np.array([10 * np.log10((q * np.exp(-0.5 * (np.log2(np.maximum(f, 1) / g) / 0.33) ** 2)).sum() / n + 1e-9) for g in GRID])


def even(s, reach=5.0, most=11.0, across=0.25):
    """One voice across all notes. Takes differ in vowel and distance, and a tune that jumps between them sounds like a machine;
    so every note gets the colour that its neighbours have on average."""
    a = np.array([shape(q['x']) for q in s]); a -= a.max(1, keepdims=True); k = np.array([q['key'] for q in s]); v = np.array([q['vel'] for q in s])
    for q, own, key, vel in zip(s, a, k, v):
        w = np.exp(-0.5 * ((k - key) / reach) ** 2) * np.where(v == vel, 1, across); g = np.clip((w[:, None] * a).sum(0) / w.sum() - own, -most, most)
        x = q['x']; n = x.shape[1]; m = 2 ** int(np.ceil(np.log2(n + 4096))); f = np.fft.rfftfreq(m, 1 / SR)
        q['x'] = np.fft.irfft(np.fft.rfft(x, m) * 10 ** (np.interp(np.log(np.maximum(f, 1)), np.log(GRID), g) / 20), m)[:, :n]


def finish(name, s, out, player, stereo, opt, about):
    even(s, across=0.7 if stereo else 0.25)       # a group that changes its vowel with every accent is heard as another group
    pack.build(name, s, [VOCALSET], out, player, stereo=stereo, opt=opt)
    f = os.path.join(out, name + '.json'); d = json.load(open(f)); d['about'] = about
    with open(f, 'w') as o: json.dump(d, o, indent=1, ensure_ascii=False); o.write('\n')


# Men below, women above, both where their ranges meet.
def mixed(k): return MEN if k < 57 else WOMEN if k > 66 else MEN[:6] + WOMEN[:6]


ALL = {
    'choir_ah': choir('choir_ah', 'a', 43, 85, mixed), 'choir_oo': choir('choir_oo', 'u', 43, 85, mixed), 'choir_men_oh': choir('choir_men_oh', 'o', 38, 68, lambda k: MEN),
    'choir_men_ah': choir('choir_men_ah', 'a', 38, 68, lambda k: MEN), 'choir_women_ah': choir('choir_women_ah', 'a', 55, 85, lambda k: WOMEN),
    'voice_woman': solo('voice_woman', 'female8', 'o', 55, 82), 'voice_man': solo('voice_man', 'male3', 'o', 45, 76),
}

if __name__ == '__main__':
    z, cache, out = sys.argv[1:4]; room = Room(z, cache)
    for n in sys.argv[4:] or list(ALL): ALL[n](room, out)
