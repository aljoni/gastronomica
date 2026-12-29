"""Native, silent RGB plate. Run with Pillow and NumPy. See README for visual encoding."""
import numpy as np
from PIL import Image, ImageDraw, ImageFont
import sys
from pathlib import Path

src,out=map(Path,sys.argv[1:3])
fields=np.fromfile(src/'grid6'/'field.f64',dtype='>f8').reshape(6,24,48,72,5)
T=fields[3]
assert T[:,:,:,0].max()<13 and T[:,:,:,1].max()>28
W,H=3840,2160
scale=2
Y,X=np.ogrid[:H,:W]
halo=np.exp(-((Y-1070)/970)**2)*(.24+.76*np.cos((X-1010)/1760*np.pi)**2)
im=Image.fromarray((np.array([5,12,24])+halo[:,:,None]*np.array([7,18,22])).astype('uint8'))
im=im.resize((W*scale,H*scale),Image.Resampling.BICUBIC)
d=ImageDraw.Draw(im)
def font(family,size):
    for item in [('Georgia.ttf','DejaVuSerif.ttf'),('Arial.ttf','DejaVuSans.ttf'),
                 ('Arial Bold.ttf','DejaVuSans-Bold.ttf'),('Courier New Bold.ttf','DejaVuSansMono.ttf')][family]:
        try:return ImageFont.truetype(item,size*scale)
        except OSError:pass
    raise OSError("Provide Georgia and Arial or DejaVu fonts")
cream='#fff3db'; aqua='#70dfce'; mist='#b4cbd6'
def text(x,y,s,size,f=1,col=cream,anchor='lm'):
    d.text((x*scale,y*scale),s,font=font(f,size),anchor=anchor,fill=col)
def line(points,color='#34505f',width=1):
    d.line([(a*scale,b*scale) for a,b in points],fill=color,width=width*scale)
def color(t):
    palette=[(10,22,49,86),(11.5,29,89,129),(13,26,156,171),(16,96,209,180),
             (20,212,218,138),(24,252,171,82),(27,255,117,62),(29,255,225,193)]
    for a,b in zip(palette,palette[1:]):
        if a[0]<=t<=b[0]:
            return tuple(round(u+(v-u)*(t-a[0])/(b[0]-a[0])) for u,v in zip(a[1:],b[1:]))
    raise ValueError(t)

def plane(cx,cy,a):
    def p(i,j):
        return (cx+(i-36)*15.4+(j-24)*9.1,cy+(i-36)*2.58-(j-24)*4.37)
    for y in reversed(range(48)):
        for x in range(72):
            rgb=color(a[y,x])
            coords=[p(x,y),p(x+1,y),p(x+1,y+1),p(x,y+1)]
            d.polygon([(round(i*scale),round(j*scale)) for i,j in coords],fill=rgb)
            if x==71 or y==0:
                for u,v in ([(0,1)] if y==0 else [])+([(1,2)] if x==71 else []):
                    i,j=coords[u]; k,l=coords[v]
                    d.polygon([(i*scale,j*scale),(k*scale,l*scale),(k*scale,(l+9)*scale),
                               (i*scale,(j+9)*scale)],fill=tuple(round(r*(.56 if v==1 else .76)) for r in rgb))
    line([p(0,0),p(72,0),p(72,48),p(0,48),p(0,0)],'#7dc5cc',1)
    for u in range(0,73,12):
        i,j=p(u,0);line([(i,j),(i-5,j+6)],mist,1)
    for v in range(0,49,12):
        i,j=p(0,v);line([(i,j),(i-6,j-1)],mist,1)

text(166,101,'G A S T R O N O M I C A      /      L I P I D S   V I I I',35,2,aqua)
text(3670,101,'01     FIXED THERMAL ARRAY      /      360 s',36,3,mist,'rm')
line([(166,160),(3674,160)])
text(159,272,'A memory of heat',135,0)
text(3680,246,'One array, 120 seconds after the bath cooled from 34 to 11 °C.',44,1,cream,'rm')
text(3680,315,'The peak records each cell’s history. It need not occur at the same time.',37,1,mist,'rm')
for field,x,title in [(0,988,'Temperature now'),(1,2852,'Highest temperature reached')]:
    text(x,450,title,54,0,cream,'mm')
    for height,z in enumerate([14,6,2,0]):
        y=713+height*310
        plane(x,y,T[z,:,:,field])
        if not field:text(1920,y,'%.2f mm'%((z+.5)*2/3),33,3,mist,'mm')
    text(x,1935,'Maximum   %.2f °C'%T[:,:,:,field].max(),42,2,aqua,'mm')
text(1920,510,'ABOVE BASE',29,2,mist,'mm')
for i in range(950):
    line([(1445+i,1874),(1445+i,1911)],color(10+i*19/949))
for v in (10,13,16,20,24,29):
    text(1445+(v-10)*50,1950,str(v)+(' °C' if v==29 else ''),33,1,mist,'mm')
line([(166,2004),(3674,2004)])
text(166,2076,'MODEL   /   AMF proxy     ·     45% liquid draw at 180 s     ·     No recrystallisation',36,1,mist)
text(3674,2076,'72 × 48 × 24 cells     /     Four separated sections     /     Unvalidated',36,1,mist,'rm')
im=im.resize((W,H),Image.Resampling.LANCZOS)
im.save(out.with_suffix('.png'))
im.resize((1440,810),Image.Resampling.LANCZOS).save(out.with_suffix('.jpg'),quality=93,subsampling=0)
