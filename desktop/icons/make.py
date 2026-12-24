"""Makes the icons of the desktop program and of the web page from the launcher icon of the Android app. Needs pillow and resvg_py. Run: python desktop/icons/make.py"""
import io, xml.etree.ElementTree as X
from pathlib import Path
import resvg_py
from PIL import Image

HERE = Path(__file__).resolve().parent; RES = HERE.parent.parent / 'app/src/main/res/drawable'
A = '{http://schemas.android.com/apk/res/android}'

def svg(name, tag):
    """The paths of an Android drawing, and the gradients they are filled with."""
    defs, paths = '', ''
    for i, p in enumerate(X.parse(RES / name).getroot().iter('path')):
        g = next(p.iter('gradient'), None); fill = p.get(A + 'fillColor')
        if g is not None:
            v = lambda k: g.get(A + k)
            stops = ''.join('<stop offset="%s" stop-color="#%s" stop-opacity="%.3f"/>' % (s.get(A + 'offset'), s.get(A + 'color')[3:], int(s.get(A + 'color')[1:3], 16) / 255) for s in g)
            fill = 'url(#%s%d)' % (tag, i)
            if v('type') == 'radial': defs += '<radialGradient id="%s%d" gradientUnits="userSpaceOnUse" cx="%s" cy="%s" r="%s">%s</radialGradient>' % (tag, i, v('centerX'), v('centerY'), v('gradientRadius'), stops)
            else: defs += '<linearGradient id="%s%d" gradientUnits="userSpaceOnUse" x1="%s" y1="%s" x2="%s" y2="%s">%s</linearGradient>' % (tag, i, v('startX'), v('startY'), v('endX'), v('endY'), stops)
        paths += '<path d="%s" fill="%s"%s/>' % (p.get(A + 'pathData'), fill, ' fill-rule="evenodd"' if p.get(A + 'fillType') == 'evenOdd' else '')
    return defs, paths

def tile(margin, corner):
    """Phones cut the icon out of a larger picture and show its middle 72 of 108; a computer shows what it is given, so the tile is cut here."""
    (d1, p1), (d2, p2) = svg('ic_launcher_background.xml', 'b'), svg('ic_launcher_foreground.xml', 'f')
    s = 72 / (1 - 2 * margin); o = 18 - s * margin
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{o} {o} {s} {s}"><defs>{d1}{d2}<clipPath id="c"><rect x="18" y="18" width="72" height="72" rx="{72 * corner}"/></clipPath></defs><g clip-path="url(#c)">{p1}{p2}</g></svg>'

def draw(text, size): return Image.open(io.BytesIO(bytes(resvg_py.svg_to_bytes(svg_string=text, width=size, height=size)))).convert('RGBA')

full, mac = tile(0.02, 0.2), tile(0.1, 0.225)
draw(full, 512).save(HERE / 'icon.png', optimize=True)
# Every size is drawn anew: small ones made from a large one are blurred.
sizes = [16, 20, 24, 32, 40, 48, 64, 128, 256]
pictures = [draw(full, s) for s in sizes]
pictures[-1].save(HERE / 'icon.ico', sizes=[(s, s) for s in sizes], append_images=pictures[:-1])
# A page on a phone's home screen: the system cuts its own shape out of the whole picture.
WEB = HERE.parent.parent / 'web/ui/resources'
def bare(o): (d1, p1), (d2, p2) = svg('ic_launcher_background.xml', 'b'), svg('ic_launcher_foreground.xml', 'f'); return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{o} {o} {108 - 2 * o} {108 - 2 * o}"><defs>{d1}{d2}</defs>{p1}{p2}</svg>'
draw(bare(9), 512).convert('RGB').save(WEB / 'icon-any-shape.png', optimize=True)
draw(bare(18), 180).convert('RGB').save(WEB / 'icon-apple.png', optimize=True)
draw(full, 192).save(WEB / 'icon-192.png', optimize=True)
draw(mac, 1024).save(HERE / 'icon.icns', append_images=[draw(mac, s) for s in (16, 32, 64, 128, 256, 512)])
