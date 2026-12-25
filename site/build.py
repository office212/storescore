#!/usr/bin/env python3
"""Builds the landing page into build/site. The light, colours, fonts, instrument drawings and all counts are taken from the app itself, so the page
cannot promise anything else. Needs Pillow, fonttools and brotli. usage: site/build.py [OUT]"""
import json, re, shutil, sys, zipfile
from pathlib import Path
from fontTools import subset
from PIL import Image

HERE = Path(__file__).resolve().parent; ROOT = HERE.parent; APP = ROOT / 'app/src/main'; UI = APP / 'kotlin/com/storescore/app/ui'
OUT = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / 'build/site'
for d in ('audio', 'light', 'img', 'font'): (OUT / d).mkdir(parents=True, exist_ok=True)

# The light: Android's shading language and the browser's differ in the names of the types and in how a picture is read.
source = (UI / 'visual/LightProgram.kt').read_text()
head, body = (re.search(r'const val %s = """(.*?)"""' % n, source, re.S).group(1) for n in ('HEAD', 'BODY'))
glsl = (head + body).replace('float2', 'vec2').replace('float3', 'vec3').replace('float4', 'vec4').replace('uniform shader', 'uniform sampler2D')
glsl, n = re.subn(r'tn\.eval\((i\+f\+\.5)\)', r'texture(tn,(\1)/128.)', glsl); assert n == 1
glsl, n = re.subn(r'tg\.eval\((vec2\(.*?\*512\.\))\)', r'texture(tg,(\1)/vec2(448.,512.))', glsl); assert n == 1

worlds = {}
for name, kind, window, colours in re.findall(r'StyleCategory\.(\w+) -> world\((\d+), R\.drawable\.(\w+),([^)]*)\)', (UI / 'theme/LightWorlds.kt').read_text()):
    c = ['#' + x[4:] for x in re.findall(r'0xFF[0-9A-F]{6}', colours)]
    worlds[name] = {'kind': int(kind), 'window': window, 'shade': c[0], 'light': c[1], 'glow': c[2], 'bounce': c[3]}
assert len(worlds) == 16
for f in (APP / 'res/drawable-nodpi').glob('light_*.png'): Image.open(f).convert('RGB').save(OUT / 'light' / (f.stem + '.webp'), lossless=True)

rooms = re.findall(r'^    (\w+)\(L10n\("(.*?)", "(.*?)"\)\)', (ROOT / 'engine/src/main/kotlin/com/storescore/engine/model/Style.kt').read_text(), re.M)
for key, en, he in rooms:
    if key in worlds: worlds[key]['name'] = {'en': en, 'he': he}
assert all('name' in w for w in worlds.values())
sounds = (ROOT / 'docs/SOUNDS.md').read_text()
total, by_code = (int(re.search(p, sounds).group(1)) for p in (r'of (\d+) instruments', r'(\d+) are synthesised'))
# The app offers only styles that passed the proof, and so does the page.
styles = len(json.loads((ROOT / 'engine/src/main/resources/catalog_proof.json').read_text())['audioHashes'])

art, names = (APP / 'res/raw/instruments.txt').read_text().split('\n--\n')
art = dict(l.split('\t', 1) for l in art.splitlines()); names = dict(l.split(' ', 1) for l in names.splitlines() if l.strip())
def drawing(i):
    while i not in names: i = i.rsplit('_', 1)[0]
    return names[i]

tracks = []
for line in (HERE / 'tracks.txt').read_text().splitlines():
    if not line or line[0] == '#': continue
    kind, id, light, *_ = line.split(); t = json.loads((HERE / 'audio' / (id + '.json')).read_text())
    for i in t['band']: i['art'] = drawing(i['id'])
    tracks.append({'kind': kind, 'id': id, 'light': light, **t})
for f in (HERE / 'audio').glob('*.mp3'): shutil.copy(f, OUT / 'audio')

shelf = 'piano harp cello violin oud qanun darbuka ney accordion clarinet trumpet guitar bouzouki marimba koto drumkit'.replace('piano', 'grand').split()
used = {i['art'] for t in tracks for i in t['band']} | set(shelf)
data = {'worlds': worlds, 'tracks': tracks, 'shelf': shelf, 'art': {k: [[l[0], float(l[1:l.index(' ')]), l[l.index(' ') + 1:]] for l in art[k].split('\t')] for k in sorted(used)}}
(OUT / 'data.js').write_text('const GLSL=' + json.dumps(glsl) + ';const DATA=' + json.dumps(data, ensure_ascii=False, separators=(',', ':')) + ';\n')

for w in ('light', 'regular', 'medium', 'semibold'):
    o = subset.Options(); o.flavor = 'woff2'; o.layout_features = ['*']
    font = subset.load_font(str(APP / 'res/font' / f'plex_{w}.ttf'), o); s = subset.Subsetter(o)
    s.populate(unicodes=[*range(0x20, 0x7f), *range(0xa0, 0x100), *range(0x590, 0x600), *range(0x2010, 0x2040), 0x20aa, 0x2190, 0x2192, 0x2212]); s.subset(font)
    subset.save_font(font, str(OUT / 'font' / f'plex_{w}.woff2'), o)

for f in (HERE / 'img').iterdir(): shutil.copy(f, OUT / 'img')
for f in ('style.css', 'page.js'): shutil.copy(HERE / f, OUT)
shutil.copy(ROOT / 'web/player/resources/count.mjs', OUT)
page = (HERE / 'index.html').read_text()
# The newest release whose files can be downloaded. Change it only after they are published.
RELEASE = '1.2.0'
for k, v in {'RELEASE': RELEASE, 'STYLES': f'{styles:,}', 'SOUNDS': str(total), 'RECORDED': str(total - by_code), 'COMPUTED': str(by_code), 'PERCENT': str(round(100 * (total - by_code) / total))}.items(): page = page.replace('{{' + k + '}}', v)
assert '{{' not in page
(OUT / 'index.html').write_text(page)

# For AI assistants: the part of the README that is meant for them as plain text, the catalog, and the skill as one file that can be uploaded.
readme = (ROOT / 'README.md').read_text(); told = readme.split('<!-- ai:start -->')[1].split('<!-- ai:end -->')[0].strip()
told = re.sub(r'\]\(skills/storescore/catalog/(\w+)\.md\)', r'](https://office212.github.io/storescore/ai/\1.md)', told)
told = re.sub(r'\]\((?!http)([^)]+)\)', r'](https://github.com/office212/storescore/blob/main/\1)', told)
(OUT / 'llms.txt').write_text('# StoreScore\n\n> Free, open-source composer of background music for shops. It runs in the browser, on Windows, Mac, Linux and Android. Source: https://github.com/office212/storescore\n\n' + told + '\n')
(OUT / 'ai').mkdir(exist_ok=True); skill = ROOT / 'skills/storescore'
for f in (skill / 'catalog').glob('*.md'): shutil.copy(f, OUT / 'ai')
with zipfile.ZipFile(OUT / 'storescore-skill.zip', 'w', zipfile.ZIP_DEFLATED, compresslevel=9) as z:
    for f in sorted(skill.rglob('*')):
        if f.is_file() and f.name != 'build.sh': z.write(f, Path('storescore') / f.relative_to(skill))
    z.write(ROOT / 'LICENSE', 'storescore/LICENSE')
print(f'{OUT}: {styles} styles, {total} instruments ({by_code} computed), {len(tracks)} pieces, {sum(f.stat().st_size for f in OUT.rglob("*") if f.is_file()) / 1e6:.1f} MB')
