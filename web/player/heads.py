"""Writes heads.bin and packs.json: the directories of all sound packs in one file, and how large each pack is. Usage: heads.py <packs> <out>"""
import json, pathlib, struct, sys
packs, out = map(pathlib.Path, sys.argv[1:])
heads, sizes = [], {}
for f in sorted(packs.glob('*.ssp')):
    b = f.read_bytes(); heads.append((f.stem, b[:struct.unpack_from('<I', b, 4)[0]])); sizes[f.stem] = len(b)
out.mkdir(parents=True, exist_ok=True)
names = json.dumps([[n, len(h)] for n, h in heads], separators=(',', ':')).encode()
(out / 'heads.bin').write_bytes(struct.pack('<I', len(names)) + names + b''.join(h for _, h in heads))
(out / 'packs.json').write_text(json.dumps(sizes, separators=(',', ':')))
