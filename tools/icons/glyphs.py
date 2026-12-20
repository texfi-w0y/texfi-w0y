from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.pens.boundsPen import BoundsPen
f=TTFont('/home/mista/Проекты/texfi-w0y/app/src/main/res/font/geologica.ttf')
print([a.axisTag for a in f['fvar'].axes])
axes={a.axisTag:a.defaultValue for a in f['fvar'].axes}; axes['wght']=800
f=instantiateVariableFont(f,axes)
gs=f.getGlyphSet(); cmap=f.getBestCmap()
names=[cmap[ord(c)] for c in 'w0y']
adv=[f['hmtx'][n][0] for n in names]
total=sum(adv)-60*2
upm=f['head'].unitsPerEm
target=56.0; k=target/total
x0=54-target/2
base=63.0  # baseline y in viewport
out=[]; x=x0
for n,a in zip(names,adv):
    pen=SVGPathPen(gs, ntos=lambda v: ('%.2f'%v).rstrip('0').rstrip('.'))
    tp=TransformPen(pen,(k,0,0,-k,x,base))
    gs[n].draw(tp)
    out.append(pen.getCommands()); x+=(a-60)*k
import json; json.dump(out,open('/home/mista/Проекты/texfi-w0y/tools/icons/wordmark.json','w')); print([len(o) for o in out])
