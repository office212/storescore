"""Python side of the pack codec: chooses how coarse each block may be, then calls codec.c."""
import ctypes, os, subprocess, tempfile, hashlib
import numpy as np

N, KEY = 256, 16
_here = os.path.dirname(os.path.abspath(__file__))


def _lib():
    src = os.path.join(_here, 'codec.c')
    so = os.path.join(tempfile.gettempdir(), 'ssp-codec-%s-%d.so' % (hashlib.sha1(open(src, 'rb').read()).hexdigest()[:12], os.getuid()))
    if not os.path.exists(so):
        tmp = so + '.%d' % os.getpid()
        subprocess.check_call(['cc', '-O2', '-ffp-contract=off', '-shared', '-fPIC', '-o', tmp, src, '-lm'])
        os.replace(tmp, so)
    lib = ctypes.CDLL(so)
    lib.encode.restype = ctypes.c_int64
    lib.encode.argtypes = [ctypes.c_void_p, ctypes.c_int64, ctypes.c_int, ctypes.c_void_p, ctypes.c_void_p, ctypes.c_void_p]
    lib.decode.restype = ctypes.c_int64
    lib.decode.argtypes = [ctypes.c_void_p, ctypes.c_int64, ctypes.c_int, ctypes.c_void_p]
    return lib


LIB = _lib()
FLOOR_DB = -86.0   # white noise no louder than this against full scale is never worth fewer
MIN_SNR = 40.0     # and noise always stays at least this far under the block itself


def steps(x, margin=2.0):
    """Step exponent per block: the added noise stays [margin] dB under the quietest part of the recording's own
    spectrum (100 Hz to 14 kHz), so it hides below noise that is already there. The idea is that of lossyWAV."""
    n = len(x); blocks = (n + N - 1) // N; W = 1024
    p = np.concatenate([np.zeros(W // 2), x, np.zeros(W)])
    win = np.hanning(W); norm = (win ** 2).sum()
    f = np.fft.rfftfreq(W, 1 / 44100)
    edges = np.geomspace(100, 14000, 22); idx = np.searchsorted(f, edges)
    out = np.zeros(blocks, np.uint8)
    for s in range(0, blocks, 2048):
        b = np.arange(s, min(s + 2048, blocks))
        # Three looks (before, on, after): an attack may not borrow hiding room from the next moment.
        lows = []; en = []
        for shift in (-256, 0, 256):
            at = np.clip(b * N + N // 2 + shift, 0, len(p) - W)
            fr = p[at[:, None] + np.arange(W)] * win
            P = np.abs(np.fft.rfft(fr, axis=1)) ** 2 / norm       # white noise of variance v reads v here
            c = np.concatenate([np.zeros((len(b), 1)), np.cumsum(P, 1)], 1)
            m = (c[:, idx[1:]] - c[:, idx[:-1]]) / np.maximum(idx[1:] - idx[:-1], 1)
            m = np.where(idx[1:] > idx[:-1], m, np.inf)
            lows.append(m.min(1)); en.append((fr ** 2).sum(1) / norm)
        v = np.minimum(np.min(lows, 0) * 10 ** (-margin / 10), en[1] * 10 ** (-MIN_SNR / 10))
        v = np.maximum(v, 32768.0 ** 2 * 10 ** (FLOOR_DB / 10))
        e = np.floor(4 * (np.log2(np.sqrt(12 * v)) + 6))
        out[b] = np.clip(e, 0, 90)
    return out


def encode(x, margin=2.0):
    """x: (channels, frames) in 16-bit units. Two channels are stored as middle and side. Returns bytes and key offsets."""
    x = np.atleast_2d(np.asarray(x, np.float64)); ch, n = x.shape
    if ch == 2:
        x = np.stack([(x[0] + x[1]) / 2, (x[0] - x[1]) / 2])
        # Both share the step of the quieter permission: noise in the side channel would be heard as width.
        a, b = steps(x[0], margin), steps(x[1], margin)
        st = np.stack([np.minimum(a, np.maximum(b, a - 12)), np.minimum(b, a)])
    else:
        st = steps(x[0], margin)[None]
    f = np.ascontiguousarray(x, np.float32); st = np.ascontiguousarray(st)
    blocks = st.shape[1]; out = np.zeros(blocks * ch * 600 + 64, np.uint8); ix = np.zeros((blocks + KEY - 1) // KEY, np.uint32)
    k = LIB.encode(f.ctypes.data, n, ch, st.ctypes.data, out.ctypes.data, ix.ctypes.data)
    if k < 0: raise ValueError('cannot encode')
    return out[:k].tobytes(), ix


def decode(data, n, ch):
    b = np.frombuffer(data + b'\0' * 8, np.uint8); x = np.zeros((ch, n), np.float32)
    LIB.decode(b.ctypes.data, n, ch, x.ctypes.data)
    return np.stack([x[0] + x[1], x[0] - x[1]]) if ch == 2 else x
