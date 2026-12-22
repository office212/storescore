"""Prints what a pack holds, per articulation: takes, note range, widest gap between notes, dynamics and takes per note, longest and shortest take.  audit.py <packs folder> [names]"""
import glob, os, struct, sys, collections
def read(path):
    b = open(path, 'rb').read(65536 * 8); magic, base, count, arts, params, names, idx, env = struct.unpack_from('<IIHBBIII', b, 0); p = 24 + 4 * params; out = []
    q = p; an = []
    for _ in range(arts): n = b[q]; an.append(b[q + 1:q + 1 + n].decode()); q += 1 + n
    p += names
    for i in range(count):
        art, vel, turn, ch, key, gain, pan, *rest = struct.unpack_from('<BBBBfff8i', b, p + i * 48); out.append((an[art], vel, turn, ch, key, gain, pan, rest))
    return out
def main(a):
    for f in sorted(glob.glob(a[0] + '/*.ssp')):
        n = os.path.basename(f)[:-4]
        if a[1:] and n not in a[1:]: continue
        d = collections.defaultdict(list)
        for t in read(f): d[t[0]].append(t)
        print('%s %.1f MB' % (n, os.path.getsize(f) / 1e6))
        for art, l in d.items():
            k = sorted({round(t[4]) for t in l}); gap = max([y - x for x, y in zip(k, k[1:])] or [0]); c = collections.Counter((round(t[4]), t[1]) for t in l)
            print('   %-15s %3d takes  %3d..%3d gap %2d  dynamics %d takes %d-%d  gain %+.0f..%+.0f dB' % (art, len(l), k[0], k[-1], gap, len({t[1] for t in l}), min(c.values()), max(c.values()), *(20 * __import__('math').log10(max(1e-6, g(t[5] for t in l))) for g in (min, max))))
if __name__ == '__main__': main(sys.argv[1:])
