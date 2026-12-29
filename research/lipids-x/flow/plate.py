"""Native 4K orthographic history sections. No inferred motion or trajectories."""
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
import numpy as np
import csv,sys

run,dest=map(Path,sys.argv[1:])
dest.mkdir(exist_ok=True)
W,H,K=3840,2160,2
def font(size,kind=0):
    for name in (("Arial","DejaVuSans"),("Georgia","DejaVuSerif"),
                 ("Courier New Bold","DejaVuSansMono"),("Arial Bold","DejaVuSans-Bold"))[kind]:
        try:return ImageFont.truetype(name+'.ttf',K*size)
        except OSError:pass
    raise ValueError("Supply DejaVu fonts")
cream='#f7ecda'
teal='#82ddda'
copper='#ffb16d'
fog='#aac1ca'
def text(x,y,v,s,face=0,col=cream,anchor='lm'):
    face=font(s,face)
    a,b,c,d=pen.textbbox((x*K,y*K),v,font=face,anchor=anchor)
    assert 0<a<c<W*K and 0<b<d<H*K,(v,a,b,c,d)
    pen.text((x*K,y*K),v,font=face,fill=col,anchor=anchor)
def poly(points,c):
    pen.polygon([(int(x*K),int(y*K)) for x,y in points],fill=c)
def line(a,b,c,width=2):
    pen.line([(int(x*K),int(y*K)) for x,y in (a,b)],fill=c,width=width*K)
def tint(c,k):
    return tuple(int(v*k) for v in c)
def colour(t):
    ramp=np.array([[61,148,183],[107,218,210],[228,226,164],[255,160,88],[225,85,59]])
    assert 32<=t<=44
    return tuple(int(np.interp(t,[32,35,38,41,44],a)) for a in ramp.T)
def pos(i,s,h=0):
    return (243+45*i+5.75*(120-s),1422+8.3*i-6.9*(120-s)-248*h)
def draw(s,j,h,temp):
    x,y=pos(j,s,h)
    r,z=pos(j+1,s,h)
    u,v=pos(j,s)
    a,b=pos(j+1,s)
    c=colour(temp)
    lit=(.42+.20*(120-s)/120)
    poly([(x,y),(r,z),(a,b),(u,v)],tint(c,lit))
    if j==47:poly([(r,z),(r+17,z-19),(a+17,b-19),(a,b)],tint(c,.29))
    poly([(x,y),(r,z),(r+17,z-19),(x+17,y-19)],c)
    line((x,y),(r,z),c,2)
def dump(name):
    pic=im.resize((W,H),Image.Resampling.LANCZOS)
    pic.save(dest/(name+'.png'))
    pic.resize((1440,810),Image.Resampling.LANCZOS).save(dest/(name+'.jpg'),quality=94,subsampling=0)
with (run/'turn.csv').open() as inp:
    rows=list(csv.DictReader(inp))
assert len(rows)==48*121 and float(rows[45*48]['angle_deg'])==-.4
def left(s):
    return sum(float(r['left_mg'])+float(r['right_mg']) for r in rows[s*48:s*48+24])/1000
# Smooth archival background. Twofold supersampling with a fixed ordered vignette.
yy,xx=np.mgrid[:540,:960]
v=np.exp(-((xx-422)**2+(yy-285)**2)/76000)
bg=np.stack((7+v*13,16+v*34,26+v*35),axis=-1)
im=Image.fromarray(bg.astype('uint8')).resize((W*K,H*K),Image.Resampling.BICUBIC)
pen=ImageDraw.Draw(im)
# Align leading and trailing edges after projection. Sections drawn in time order.
for s in range(0,121,5):
    for j in range(47,-1,-1):
        r=rows[s*48+j]
        assert int(r['cell'])==j and float(r['s'])==s
        draw(s,j,float(r['h_mm']),float(r['T_C']))

pen=ImageDraw.Draw(im)
dump("Tide")
text(180,118,"G A S T R O N O M I C A     /     L I P I D S   X",33,3,teal)
text(180,230,"A change of inclination",88,1)
text(3650,125,"01    /    GRAVITY + HEAT",35,2,fog,'rm')
text(3650,242,"LIQUID TEMPERATURE   /   °C",31,2,cream,'rm')
for i in range(700):
    line((2950+i,304),(2950+i,328),colour(32+12*i/699),2)
for i in (0,1,2):
    text(2950+350*i,385,str(32+6*i),34,2,cream,'mm')
for s,note in [(0,"Start"),(45,"Reverse"),(120,"End")]:
    x,y=pos(48,s,float(rows[s*48+47]['h_mm']))
    line((x+31,y-11),(3205,y-11),fog)
    text(3230,y-11,f"{s:3d} s   {note}",36,2,cream)
    text(3230,y+47,f"{left(s):.3f} g on left",32,0,fog)
text(180,1680,"+0.4°   to   −0.4°",55,1,copper)
text(180,1767,"The right end drops at 45 s.",42)
text(180,1830,"The slope of the liquid responds over time.",38,0,fog)
line((180,1934),(3650,1934),'#3b5866')
text(180,2015,"25 sections  /  5 s apart     •     48 cells across 120 mm     •     1 mm initial depth     •     Depth axis enlarged 13.8× relative to horizontal projection",36,0,cream)
text(180,2083,"Predicted pre-wetted strip     /     diagonal axis is time     /     assumed contact     /     gravity only, no capillarity     /     no physical validation",34,0,fog)
dump("Inclination")
