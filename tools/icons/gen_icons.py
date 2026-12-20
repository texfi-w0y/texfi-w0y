import json, math, os
R='/home/mista/Проекты/texfi-w0y/app/src/main/res'
PAPER='#F0EEE6'; INK='#141413'
W_PATH="M33.5 46 L45.3 68.3 L52.9 49 L59.9 62.4 L76.9 39.6"
CAT=["M38.6 46.2 L40.2 41.4 L42.4 44.6","M43.4 44.3 L45.4 44.3","M46.4 44.6 L48.4 41.4 L49.6 46.2","M41.8 47.2 V48.6","M46.6 47.2 V48.6","M44.2 49.6 V50.8","M43.2 51.2 H45.2"]
WORD=json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'wordmark.json')))
def stroke(d,c,w,alpha=None):
    a=f' android:strokeAlpha="{alpha}"' if alpha else ''
    return f'    <path android:pathData="{d}" android:strokeColor="{c}" android:strokeWidth="{w}" android:strokeLineCap="round" android:strokeLineJoin="round"{a} />\n'
def fill(d,c,alpha=None):
    a=f' android:fillAlpha="{alpha}"' if alpha else ''
    return f'    <path android:pathData="{d}" android:fillColor="{c}"{a} />\n'
def circle(cx,cy,r):
    return f"M{cx-r:.2f} {cy:.2f} a{r:.2f} {r:.2f} 0 1 0 {2*r:.2f} 0 a{r:.2f} {r:.2f} 0 1 0 {-2*r:.2f} 0 Z"
def rrect(x0,y0,x1,y1,r):
    return f"M{x0+r} {y0} H{x1-r} A{r} {r} 0 0 1 {x1} {y0+r} V{y1-r} A{r} {r} 0 0 1 {x1-r} {y1} H{x0+r} A{r} {r} 0 0 1 {x0} {y1-r} V{y0+r} A{r} {r} 0 0 1 {x0+r} {y0} Z"
def vec(body,comment):
    return f'<?xml version="1.0" encoding="utf-8"?>\n<!-- {comment} Собирается tools/icons/gen_icons.py. -->\n<vector xmlns:android="http://schemas.android.com/apk/res/android"\n    android:width="108dp" android:height="108dp"\n    android:viewportWidth="108" android:viewportHeight="108">\n{body}</vector>\n'
# точки W
def w_dots():
    pts=[(30,42),(42,70),(54,48),(66,70),(78,42)]
    segs=list(zip(pts,pts[1:])); L=[math.dist(a,b) for a,b in segs]; tot=sum(L); n=17
    out=[]
    for i in range(n):
        d=tot*i/(n-1); j=0
        while j<len(L)-1 and d>L[j]: d-=L[j]; j+=1
        (ax,ay),(bx,by)=segs[j]; t=min(1,d/L[j]); out.append((ax+(bx-ax)*t, ay+(by-ay)*t))
    return out
# Мини-плеер в безопасной зоне маски (радиус 33 от центра): 60 × 24.
ISL=dict(body=rrect(24,42,84,66,12),cover=rrect(28,46,44,62,4),title="M49 51 H66",artist="M49 57.5 H61",disc=(74,54,7),tri="M71.9 50.8 L77.6 54 L71.9 57.2 Z")
BR=dict(disc=(54,54,22),dots=[(45,55),(54,51.5),(63,55)],r=3.4)
icons={}
def paper(mono):
    c='#FFFFFF' if mono else INK
    return stroke(W_PATH,c,4.8)+''.join(stroke(p,c,1.15) for p in CAT)
def mark(mono):
    return fill(WORD[0],'#FFFFFF' if mono else PAPER)+fill(WORD[1],'#FFFFFF' if mono else PAPER)+fill(WORD[2],'#FFFFFF' if mono else PAPER,None if mono else '0.4')
def island(mono):
    c='#FFFFFF' if mono else PAPER
    s=fill(ISL['body'],c,'0.16' if not mono else '0.35')+fill(ISL['cover'],c,'0.6' if not mono else None)
    s+=stroke(ISL['title'],c,2.8)+stroke(ISL['artist'],c,2.4,'0.5')
    cx,cy,r=ISL['disc']; s+=fill(circle(cx,cy,r),c)
    if not mono: s+=fill(ISL['tri'],INK)
    return s
def breath(mono):
    cx,cy,r=BR['disc']
    if mono:
        return ''.join(fill(circle(x,y,BR['r']*1.3),'#FFFFFF') for x,y in BR['dots'])+stroke(circle(cx,cy,r),'#FFFFFF',2.4)
    return fill(circle(cx,cy,r),PAPER)+''.join(fill(circle(x,y,BR['r']),INK) for x,y in BR['dots'])
def dots(mono):
    c='#FFFFFF' if mono else PAPER
    return ''.join(fill(circle(x,y,2.7),c) for x,y in w_dots())
spec={'leaf':(paper,'«Бумага»: W с котиком чернилами на бумаге.'),
      'w':(mark,'«Знак»: w0y с бледной y, как знак almost.'),
      'bars':(island,'«Остров»: мини-плеер w0y — обложка, две строки, кнопка.'),
      'rings':(breath,'«Дыхание»: бумажный кружок с тремя точками, как отметка «играет».'),
      'leaf_line':(dots,'«Точки»: W, собранная из точек.')}
for k,(fn,cm) in spec.items():
    open(f'{R}/drawable/ic_icon_{k}_fg.xml','w').write(vec(fn(False),cm))
    open(f'{R}/drawable/ic_icon_{k}_mono.xml','w').write(vec(fn(True),cm+' Монохром.'))
    bg='@color/icon_paper' if k=='leaf' else '@color/icon_ink'
    open(f'{R}/mipmap-anydpi-v26/icon_{k}.xml','w').write(f'<?xml version="1.0" encoding="utf-8"?>\n<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n    <background android:drawable="{bg}" />\n    <foreground android:drawable="@drawable/ic_icon_{k}_fg" />\n    <monochrome android:drawable="@drawable/ic_icon_{k}_mono" />\n</adaptive-icon>\n')
# Kotlin geometry
kt=['package com.texfi.w0y.ui.icons','','/** Геометрия значков almost в поле 108×108, как у адаптивной иконки. Собирается tools/icons/gen_icons.py. */','internal object AlmostIconGeometry {']
kt.append(f'    const val W_PATH = "{W_PATH}"')
kt.append('    val CAT = listOf('+', '.join(f'"{p}"' for p in CAT)+')')
kt.append('    val WORD = listOf('+', '.join(f'"{p}"' for p in WORD)+')')
kt.append('    val W_DOTS = listOf('+', '.join(f'{x:.2f}f to {y:.2f}f' for x,y in w_dots())+')')
kt.append('}')
open('/home/mista/Проекты/texfi-w0y/app/src/main/java/com/texfi/w0y/ui/icons/AlmostIconGeometry.kt','w').write('\n'.join(kt)+'\n')
print('ok')
