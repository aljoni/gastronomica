"""Render the 128-by-181 thermal records as three projected sheets.
Requires Pillow. Inputs are immutable histories including the initial 4 C plane.
"""
import csv
from functools import lru_cache
from pathlib import Path
import sys
from PIL import Image, ImageDraw, ImageFont

src,dst=map(Path,sys.argv[1:])
rows={h:[] for h in (11,110,1100)}
with src.open() as f:
    for subs in list(csv.reader(f))[1:]:
        h=int(subs[0])
        x=list(map(float,subs[1:]))
        if len(x)!=133 or x[0]!=(len(rows[h])+1)*5 or not all(4<=v<=10 for v in x[5:]):
            raise ValueError("expected 128 cells at 5-second sampling")
        rows[h].append(x)
if any(len(a)!=180 for a in rows.values()):raise ValueError("expected 15 minutes")
W,H,S=3840,2160,2
paper="#081723"
light="#fff4dd"
text="#b3cdd9"
ocean="#8be1d1"
amber="#ffc486"
hair="#385367"

@lru_cache(None)
def font(style,n):
    for face in [["Georgia.ttf","DejaVuSerif.ttf"],["Arial.ttf","DejaVuSans.ttf"],
                 ["Arial Bold.ttf","DejaVuSans-Bold.ttf"],["Courier New Bold.ttf","DejaVuSansMono.ttf"]][style]:
        try:return ImageFont.truetype(face,n*S)
        except OSError:pass
    raise RuntimeError("Install DejaVu fonts or Georgia, Arial and Courier New")

def put(x,y,s,n=42,style=1,color=light,anchor="lm"):
    f=font(style,n)
    l,t,r,b=d.textbbox((x*S,y*S),s,font=f,anchor=anchor)
    if l<0 or t<0 or r>=W*S or b>=H*S:
        raise ValueError((s,l,t,r,b))
    d.text((x*S,y*S),s,font=f,anchor=anchor,fill=color)

def line(coords,c=hair,w=1):
    d.line([(round(x*S),round(y*S)) for x,y in coords],fill=c,width=max(1,round(S*w)))

def color(temp):
    stops=[(56,73,139),(45,114,170),(38,152,178),(64,186,171),
           (142,212,151),(222,221,136),(255,189,109),(253,130,90),(247,82,74)]
    f=(temp-4)*(len(stops)-1)/6
    i=min(int(f),len(stops)-2)
    return tuple(round(a+(b-a)*(f-i)) for a,b in zip(stops[i],stops[i+1]))

def point(x,i,j,t):
    return (x+810*i/128+232*j/180,1600-j*558/180-(t-4)*97)

def surface(x,trial,labels):
    def p(i,j,t):
        return point(x,i,j,t)
    marks=([[4.]*128]+[row[:4:-1] for row in trial])
    if labels:
        for t in (4,6,8,10):
            line([p(0,180,t),p(128,180,t)])
            xx,yy=p(128,180,t)
            put(xx+20,yy-(27 if t==4 else 0),str(t)+"°",34,3,text)
        for j in range(0,181,60):
            line([p(128,j,4),p(128,j,10)],"#263d4d")
        line([p(0,0,4),p(0,180,4),p(128,180,4),p(128,0,4),p(0,0,4)])
        for j in (0,60,120,180):
            xx,yy=p(128,j,4)
            put(xx+24,yy+(23 if j==180 else 0),str(j//12),34,3,text)
    def knots(vals):
        return [vals[0]]+[(a+b)/2 for a,b in zip(vals,vals[1:])]+[vals[-1]]
    for j in range(180,0,-1):
        a,b=knots(marks[j]),knots(marks[j-1])
        for i in range(128):
            polygon=[p(i,j,a[i]),p(i+1,j,a[i+1]),p(i+1,j-1,b[i+1]),p(i,j-1,b[i])]
            tone=color((marks[j][i]+marks[j-1][i])/2)
            d.polygon([(round(u*S),round(v*S)) for u,v in polygon],fill=tone)
        if j%12==0 or j==180:
            line([p(i,j,a[i]) for i in range(129)],"#081723" if j!=180 else light,1.6 if j%60 else 3)
        for i in range(0,129,16):
            line([p(i,j,a[i]),p(i,j-1,b[i])],"#345165",.9)
    line([p(0,j,row[0]) for j,row in enumerate(marks)],amber,2.6)
    line([p(128,j,row[-1]) for j,row in enumerate(marks)],ocean,2.6)
    if labels:
        line([p(0,0,4),p(128,0,4)],light,2)
        put(x,1650,"Contact",35,1,amber)
        put(x+810,1650,"Insulated",35,1,ocean,"rm")
        put(x+405,1650,"10 mm",36,3,text,"mm")

def draw(labels):
    global d
    im=Image.new('RGB',(W*S,H*S),paper)
    d=ImageDraw.Draw(im)
    if labels:
        put(155,110,"G A S T R O N O M I C A     /     LIPIDS X      +      WHOLE BUTTER",36,2,ocean)
        put(145,245,"A cold beginning",136,0)
        put(155,375,"The same 20 g slab warms against a 10 °C plate. Only the assumed contact conductance changes.",51,1,text)
        for i in range(721):
            line([(2910+i,155),(2910+i,191)],color(4+6*i/720),1.1)
        put(2910,105,"CELL TEMPERATURE   /   °C",34,2,ocean)
        for i in range(7):put(2910+i*120,245,str(i+4),39,3,text,"mm")
    for k,(h,trial) in enumerate(rows.items()):
        x=155+1210*k
        surface(x,trial,labels)
        if labels:
            end=trial[-1]
            put(x,1782,f"{h:,} W/(m² K)",64,0,light)
            put(x,1870,f"{end[3]:.1f} J absorbed   /   face {end[2]:.2f} °C",44,1,text)
    if labels:
        line([(155,1950),(3670,1950)])
        put(155,2024,"TIME    /    0 → 15 MIN AWAY FROM VIEWER     •     PROFILES AT 1 MIN INTERVALS",34,2,ocean)
        put(155,2091,"128 layers · 5 s records · Height and colour show temperature. Fixed geometry. No flow or phase separation.",36,1,text)
        put(3680,2024,"B16   /   4–10 °C   •   1D MODEL",35,2,ocean,"rm")
        put(3680,2091,"Effective heat capacity · Unvalidated",36,1,text,"rm")
    else:
        # Re-centre the field in the type-free version without resampling.
        layer=im.crop((0,390*S,W*S,1630*S))
        im.paste(paper,(0,0,W*S,H*S));im.paste(layer,(0,460*S))
    result=im.resize((W,H),Image.Resampling.LANCZOS)
    result.save(str(dst)+('' if labels else '-clean')+'.png')
    if labels:
        result.resize((1440,810),Image.Resampling.LANCZOS).save(str(dst)+'.jpg',quality=94,subsampling=0)

draw(True)
draw(False)
