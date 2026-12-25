"""Значки приложения для ПК из тех же векторов, что у Android: один рисунок на все системы.

python3 tools/icons/desktop_icons.py   (нужны rsvg-convert и Pillow)
"""
import base64, io, os, re, struct, subprocess
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
RES = f'{ROOT}/app/src/main/res'
OUT = f'{ROOT}/desktop/src/main/resources'
INK, PAPER = '#141413', '#F0EEE6'
# файл на ПК: вектор Android, фон (цвет или картинка)
ICONS = {'w': ('sketch', None), 'mark': ('w', INK), 'leaf': ('leaf', PAPER), 'bars': ('bars', INK), 'rings': ('rings', INK), 'leafline': ('leaf_line', INK)}


def paths(name):
    xml = open(f'{RES}/drawable/ic_icon_{name}_fg.xml').read()
    out = ''
    for body in re.findall(r'<path(.*?)/>', xml, re.S):
        a = dict(re.findall(r'android:(\w+)="([^"]*)"', body))
        out += f'<path d="{a["pathData"]}" fill="{a.get("fillColor", "none")}" fill-opacity="{a.get("fillAlpha", 1)}"'
        if 'strokeColor' in a:
            out += f' stroke="{a["strokeColor"]}" stroke-width="{a["strokeWidth"]}" stroke-opacity="{a.get("strokeAlpha", 1)}" stroke-linecap="round" stroke-linejoin="round"'
        out += '/>'
    return out


def svg(key, inset):
    """Видимая часть адаптивного значка это 72 из 108; inset это поле вокруг плитки в долях."""
    name, bg = ICONS[key]
    if bg:
        back = f'<rect x="18" y="18" width="72" height="72" fill="{bg}"/>'
    else:
        data = base64.b64encode(open(f'{RES}/drawable-xxxhdpi/ic_icon_sketch_bg.png', 'rb').read()).decode()
        back = f'<image href="data:image/png;base64,{data}" x="0" y="0" width="108" height="108"/>'
    pad = 72 * inset / (1 - 2 * inset)
    side = 72 + 2 * pad
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{18 - pad} {18 - pad} {side} {side}">'
            f'<clipPath id="c"><rect x="18" y="18" width="72" height="72" rx="16.4"/></clipPath><g clip-path="url(#c)">{back}{paths(name)}</g></svg>')


def png(key, px, inset=0.03):
    data = subprocess.run(['rsvg-convert', '-w', str(px), '-h', str(px)], input=svg(key, inset).encode(), capture_output=True, check=True).stdout
    return Image.open(io.BytesIO(data)).convert('RGBA')


for key in ICONS:
    png(key, 512).save(f'{OUT}/appicons/{key}.png', optimize=True)
png('w', 512).save(f'{OUT}/icon.png', optimize=True)
for n in (48, 96, 192, 384):
    png('w', n).save(f'{OUT}/icons/w0y-{n}.png', optimize=True)
sizes = [16, 20, 24, 32, 40, 48, 64, 128, 256]
frames = [png('w', n, 0.0) for n in sizes]
frames[-1].save(f'{OUT}/icon.ico', sizes=[(n, n) for n in sizes], append_images=frames[:-1])
# macOS: плитка занимает 824 из 1024, поле под тень оставляет система
chunks = b''
for tag, n in (('icp4', 16), ('icp5', 32), ('ic07', 128), ('ic08', 256), ('ic09', 512), ('ic10', 1024), ('ic11', 32), ('ic12', 64), ('ic13', 256), ('ic14', 512)):
    buf = io.BytesIO()
    png('w', n, 100 / 1024).save(buf, 'PNG')
    chunks += tag.encode() + struct.pack('>I', len(buf.getvalue()) + 8) + buf.getvalue()
open(f'{OUT}/icon.icns', 'wb').write(b'icns' + struct.pack('>I', len(chunks) + 8) + chunks)
