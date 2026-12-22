"""Measuring and cleaning recordings: onset, pitch, loudness, noise, loops, endings. Everything works on (channels, frames) float arrays."""
import math
import numpy as np
import scipy.signal as ss
import soundfile as sf

SR = 44100
NOTE = {'C': 0, 'D': 2, 'E': 4, 'F': 5, 'G': 7, 'A': 9, 'B': 11}


def hz(key): return 440.0 * 2 ** ((key - 69) / 12)
def key_of(f): return 69 + 12 * math.log2(f / 440.0)
def db(x): return 20 * np.log10(np.maximum(x, 1e-9))


def load(path, mono=False, start=0.0, seconds=None):
    info = sf.info(path)
    a = int(start * info.samplerate); n = -1 if seconds is None else int(seconds * info.samplerate)
    x, sr = sf.read(path, always_2d=True, start=a, frames=n)
    x = x.T
    if sr != SR:
        g = math.gcd(sr, SR); x = ss.resample_poly(x, SR // g, sr // g, axis=1, window=('kaiser', 10.0))
    x = x - np.median(x[:, :max(1, x.shape[1])], axis=1, keepdims=True) * 0
    return fold(x) if mono else x


def fold(x):
    """Stereo to mono without losing what two spaced microphones hear in opposite phase: the louder side leads when a plain sum would cancel."""
    if x.shape[0] == 1: return x
    m = x.mean(0); e = np.sqrt((x ** 2).mean(1)); em = np.sqrt((m ** 2).mean())
    # Uncorrelated channels keep about 0.71 of their level in a sum; much less means cancellation.
    if em < 0.6 * np.sqrt((e ** 2).mean()):
        m = x[int(np.argmax(e))]
    return m[None]


_HP = ss.butter(2, 38 / (SR / 2), 'high', output='sos')
def _shelf():
    A = 10 ** (4 / 40); w = 2 * np.pi * 1500 / SR; c, s = np.cos(w), np.sin(w); al = s / 2 * np.sqrt(2); r = 2 * np.sqrt(A) * al
    b = [A * ((A + 1) + (A - 1) * c + r), -2 * A * ((A - 1) + (A + 1) * c), A * ((A + 1) + (A - 1) * c - r)]
    a = [(A + 1) - (A - 1) * c + r, 2 * ((A - 1) - (A + 1) * c), (A + 1) - (A - 1) * c - r]
    return np.array(b) / a[0], np.array(a) / a[0]
_SB, _SA = _shelf()


def kweight(x): return ss.lfilter(_SB, _SA, ss.sosfilt(_HP, x, axis=-1), axis=-1)


def env(x, ms=5.0, hop=64):
    """RMS envelope of all channels, one value per hop."""
    e = (x ** 2).mean(0); w = max(1, int(ms * SR / 1000)); c = np.concatenate([[0], np.cumsum(e)])
    i = np.arange(0, len(e), hop); a = np.maximum(0, i - w // 2); b = np.minimum(len(e), i + w // 2 + 1)
    return np.sqrt((c[b] - c[a]) / (b - a))


def highpass(x, f, order=2): return ss.sosfiltfilt(ss.butter(order, f / (SR / 2), 'high', output='sos'), x, axis=-1, padlen=min(3000, x.shape[1] - 1))


def onset(x, down=28.0, look=None):
    """First frame of the sound: where the envelope comes within [down] dB of its early peak and stays connected to it."""
    e = env(x, 3.0, 32); n = len(e) if look is None else min(len(e), int(look * SR / 32))
    pk = np.argmax(e[:n]); th = e[pk] * 10 ** (-down / 20); floor = np.percentile(e, 5)
    # A file that holds nothing but the tone has no floor to find; without the limit the tone itself would count as noise.
    th = max(th, min(floor * 2.5, e[pk] * 0.1))
    i = pk
    gap = 0
    j = pk
    while j > 0:
        j -= 1
        if e[j] >= th: i = j; gap = 0
        else:
            gap += 1
            if gap > int(0.03 * SR / 32): break
    return i * 32


def f0(x, lo, hi, at=None, dur=0.5):
    """Fundamental by normalised autocorrelation around [at] seconds; returns Hz or None."""
    m = x.mean(0) if x.shape[0] > 1 else x[0]
    n = int(dur * SR); s = int((at if at is not None else 0.2) * SR); s = max(0, min(s, len(m) - n)); y = m[s:s + n]
    if len(y) < n // 2: return None
    y = y - y.mean(); L = int(SR / lo) + 2; F = 2 ** int(np.ceil(np.log2(len(y) + L)))
    Y = np.fft.rfft(y, F); r = np.fft.irfft(np.abs(Y) ** 2, F)[:L]
    c = np.concatenate([[0], np.cumsum(y ** 2)]); T = np.arange(L); en = c[len(y) - T] - 0 + (c[-1] - c[T]); r = 2 * r / np.maximum(en, 1e-12)
    a = max(2, int(SR / hi)); seg = r[a:L - 1]
    if len(seg) < 3: return None
    mx = seg.max()
    for i in range(1, len(seg) - 1):
        if seg[i] >= seg[i - 1] and seg[i] >= seg[i + 1] and seg[i] > 0.92 * mx:
            t = i + a; d = r[t - 1] - 2 * r[t] + r[t + 1]; t = t + (0 if d == 0 else 0.5 * (r[t - 1] - r[t + 1]) / d)
            return SR / t
    return None


def pitch(x, near, t0=0.12, t1=2.2, harmonics=3):
    """True sounding pitch (fractional MIDI) near a known key, from the energy-weighted centres of the low partials.
    Vibrato averages out; beating strings give the pitch the ear settles on."""
    m = x.mean(0) if x.shape[0] > 1 else x[0]
    a = int(t0 * SR); b = min(len(m), int(t1 * SR))
    if b - a < SR // 8: a = max(0, b - SR // 8)
    y = m[a:b] * np.hanning(b - a); F = 2 ** 19; P = np.abs(np.fft.rfft(y, F)) ** 2; res = SR / F
    base = hz(near); got = []
    for h in range(1, harmonics + 1):
        c = base * h
        if c > 9000: break
        for w in (70, 40, 25):       # narrow in on the peak
            i0, i1 = int(c * 2 ** (-w / 1200) / res), int(c * 2 ** (w / 1200) / res) + 2
            seg = P[i0:i1]; k = np.arange(i0, i1)
            if w == 70: c = (np.argmax(ss.convolve(seg, np.ones(5), 'same')) + i0) * res
            else: c = (seg * k).sum() / max(seg.sum(), 1e-30) * res
        got.append((c / h, seg.sum()))
    top = max(e for _, e in got)
    # The fundamental decides when it is present, as it does for the ear and for the engine's own tuning test.
    use = [(f, e) for f, e in got[:1] if e > 0.03 * top] or [(f, e) for f, e in got if e > 0.05 * top]
    f = sum(f * e for f, e in use) / sum(e for _, e in use)
    return key_of(f)


def loudness(x, a, b):
    """K-weighted level (linear RMS) of frames a..b."""
    y = kweight(x[:, max(0, a - 2000):b])[:, min(a, 2000):]; return math.sqrt(max((y ** 2).mean(), 1e-16))


def struck_level(x):
    """Loudness of a sound that dies away: half its loudest 50 ms, half its first 300 ms (as LazySample.level in the engine)."""
    y = kweight(x[:, :13312]); e = (y ** 2).mean(0); w = 2205; m = [e[i:i + w].sum() / w for i in range(0, len(e), w)]
    best = max(max(m), 1e-14); return math.sqrt(math.sqrt(best) * math.sqrt(max(e.sum() / 13312, best * 0.02)))


def denoise(x, noise, amount=10.0, over=1.6):
    """Turns down what is not above the steady room noise, by at most [amount] dB, smoothly in time and frequency."""
    W, H = 2048, 512; out = []
    for c in range(x.shape[0]):
        _, _, Z = ss.stft(x[c], SR, nperseg=W, noverlap=W - H, boundary='even'); _, _, Q = ss.stft(noise[c], SR, nperseg=W, noverlap=W - H, boundary=None)
        nz = np.mean(np.abs(Q) ** 2, 1, keepdims=True); nz = ss.convolve(np.pad(nz, ((4, 4), (0, 0)), 'edge'), np.ones((9, 1)) / 9, 'valid')
        P = np.abs(Z) ** 2; P = ss.convolve(np.pad(P, ((1, 1), (2, 2)), 'edge'), np.ones((3, 5)) / 15, 'valid')
        g = np.maximum(1 - over * nz / np.maximum(P, 1e-20), 0) ** 0.5; g = np.maximum(g, 10 ** (-amount / 20))
        _, y = ss.istft(Z * g, SR, nperseg=W, noverlap=W - H, boundary=True); out.append(y[:x.shape[1]])
    n = min(len(y) for y in out); return np.stack([y[:n] for y in out])


def plateau(x, fine=0.05):
    """Where a held note is steady: (first frame at full level, last frame before the player lets go, level). None when there is no such stretch."""
    e = env(x, 40.0, 441); d = db(e); top = np.percentile(d, 85)
    on = np.where(d > top - 9)[0]
    if len(on) < 30: return None
    a = on[0]
    while a < len(d) - 1 and d[a] < top - 4.5: a += 1
    b = on[-1]
    while b > a and d[b] < top - 7: b -= 1
    return a * 441, b * 441, 10 ** (np.median(d[a:b + 1]) / 20)


def find_loop(x, a, b, want=(2.0, 5.0), xf=0.25):
    """Best place to jump back inside a..b: long, and alike on both sides, so the join is not heard."""
    m = x.mean(0) if x.shape[0] > 1 else x[0]; q = 4
    y = ss.decimate(m[a:b], q, ftype='fir'); r = SR / q; X = int(xf * r)
    lo, hi = int(want[0] * r), int(want[1] * r); n = len(y)
    if n < lo + 2 * X: lo = max(int(0.35 * r), n - 2 * X - int(0.2 * r)); 
    if n < lo + X + 10 or lo < int(0.3 * r): return None
    best = None; c = np.concatenate([[0], np.cumsum(y ** 2)])
    for e in np.linspace(lo + X, n - 1, 14).astype(int):
        ref = y[e - X:e]; er = (ref ** 2).sum()
        s0, s1 = max(0, e - hi - X), e - lo - X
        if s1 <= s0: continue
        seg = y[s0:s1 + X]; cc = ss.fftconvolve(seg, ref[::-1], 'valid'); k = np.arange(len(cc)); en = c[s0 + k + X] - c[s0 + k]
        nc = cc / np.sqrt(np.maximum(en * er, 1e-20)); ratio = np.abs(10 * np.log10(np.maximum(en, 1e-20) / max(er, 1e-20)))
        score = nc - 0.02 * ratio + 0.03 * ((e - (s0 + k + X)) / r) / want[1]
        i = int(np.argmax(score))
        if best is None or score[i] > best[0]: best = (score[i], s0 + i + X, e, nc[i])
    if best is None: return None
    _, s, e, _ = best; s = a + s * q; e = a + e * q; X = int(xf * SR)
    # Refine to the sample.
    ref = m[e - X:e]; pick = (-2, 0)
    for d in range(-2 * q, 2 * q + 1):
        z = m[s + d - X:s + d]
        if len(z) == X:
            v = float((z * ref).sum() / math.sqrt((z ** 2).sum() * (ref ** 2).sum() + 1e-20)); pick = max(pick, (v, d))
    return s + pick[1], e, pick[0]


def bake_loop(x, s, e, xf=0.25):
    """Levels the loop and cross-fades its end into what precedes its start; the result jumps from e to s without a seam."""
    X = min(int(xf * SR), s, (e - s) // 2); x = x[:, :e].copy()
    w = int(0.4 * SR); w = min(w, (e - s) // 2)
    la = np.sqrt((x[:, max(0, s - w // 2):s + w // 2] ** 2).mean()); lb = np.sqrt((x[:, e - w:e] ** 2).mean())
    slope = np.clip(la / lb, 0.35, 2.8); t = np.linspace(0, 1, e - s); x[:, s:e] *= slope ** t
    pre = x[:, s - X:s]; end = x[:, e - X:e]; r = float((pre * end).sum() / math.sqrt((pre ** 2).sum() * (end ** 2).sum() + 1e-20))
    u = (np.arange(X) + 0.5) / X; a, b = np.cos(u * np.pi / 2), np.sin(u * np.pi / 2); g = 1 / np.sqrt(np.maximum(1 + 2 * a * b * max(r, -0.5), 0.2))
    x[:, e - X:e] = (end * a + pre * b) * g
    return x, r


def fade(x, a=0, b=0):
    if a: x[:, :a] *= 0.5 - 0.5 * np.cos(np.pi * (np.arange(a) + 0.5) / a)
    if b: x[:, -b:] *= 0.5 + 0.5 * np.cos(np.pi * (np.arange(b) + 0.5) / b)
    return x
