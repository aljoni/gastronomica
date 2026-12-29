"""Liquid share by calculated thermal band. Matched axes, exact samples, no spatial claim."""
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
import csv,sys
import numpy as np
src,base=map(Path,sys.argv[1:])
def records(name):
    with (src/(name+'.csv')).open() as f:return list(csv.DictReader(f))
data=records('bands')
budget=records('bath')
W,H=3840,2160
S=2
im=Image.new('RGB',(W*S,H*S),'#091723')
d=ImageDraw.Draw(im)
def font(n,h):
    for face in [('Georgia.ttf','DejaVuSerif.ttf'),('Arial.ttf','DejaVuSans.ttf'),
                 ('Arial Bold.ttf','DejaVuSans-Bold.ttf'),('Courier New Bold.ttf','DejaVuSansMono.ttf')][n]:
        try:return ImageFont.truetype(face,h*S)
        except OSError:pass
    raise ValueError('Install DejaVu fonts')
ivory='#FFF4DC'
sea='#83D6D3'
cool='#A3BECE'
ember='#FFBB75'
def text(x,y,t,size=42,face=1,c=ivory,anchor='lm'):
    box=d.textbbox((x*S,y*S),t,font=font(face,size),anchor=anchor)
    assert box[0]>=0 and box[2]<W*S and box[1]>=0 and box[3]<H*S,(box,t)
    d.text((x*S,y*S),t,font=font(face,size),anchor=anchor,fill=c)
def line(x,y,u,v,c='#314C5A',w=2):
    d.line([(x*S,y*S),(u*S,v*S)],fill=c,width=S*w)
def rect(x,y,u,v,c):
    d.rectangle((x*S,y*S,u*S-1,v*S-1),fill=c)
def ramp(x):
    lut=np.array([[23,42,76],[41,84,133],[39,144,163],[124,199,178],[244,226,149],[255,160,78],[255,92,56]])
    return np.stack([np.interp(x,np.linspace(0,1,len(lut)),a) for a in lut.T],axis=-1).round().astype('uint8')
text(180,125,'G A S T R O N O M I C A      /      MATERIAL STUDIES                                         IX    •    01',40,2,sea)
text(180,279,'What cooling remembers',133,0)
text(183,428,'Two withdrawals. The same bath. Only the rule for crystallisation changes.',52,1,cool)
text(3640,105,'LIQUID SHARE OF EACH BAND',36,2,ivory,'rm')
strip=Image.fromarray(ramp(np.linspace(0,1,700*S)[None,:])).resize((700*S,38*S))
im.paste(strip,(2940*S,168*S))
text(2940,262,'0%',42,3,cool)
text(3640,262,'100%',42,3,cool,'rm')
text(3640,422,'TWO LOTS    /    ONE THERMAL CELL',36,2,sea,'rm')
left=330
dx=10
right=left+241*dx
top=628
text(180,533,'Bath',36,2,cool)
for i in range(4):
    x=left+i*600
    rect(x,510,x+596+(10 if i==3 else 0),563,'#573A2D' if i%2==0 else '#193B54')
    text(x+299,534,('35 °C' if i%2==0 else '10 °C'),40,3,ivory,'mm')
for i,(case,label) in enumerate([('history','Rate-limited return'),('suppressed','Freezing suppressed')]):
    r=[v for v in data if v['case']==case]
    s,l,t,m=[np.array([float(v[k]) for v in r]).reshape(241,192) for k in ['solid_kg','liquid_kg','s','threshold_C']]
    assert (s>=0).all() and (l>=0).all() and ((s+l)>0).all()
    assert np.all(t==np.arange(241)[:,None]*2) and np.all(m==m[0])
    cut=[x for x in budget if x['case']==case]
    # Initially liquid channel A/0 also contributes to the first draw.
    base_liq=.014*.576
    for j,z in enumerate(cut):
        if j==45:base_liq*=(1-float(z['exportedA_g'])/(float(z['liquidA_g'])+float(z['exportedA_g'])))
        assert abs(1000*(l[j].sum()+base_liq)-float(z['liquidA_g']))<1e-9
    y=top+600*i
    # Exact 10,10,5 degree intervals mapped at 20 pixels/K.
    liq=(l/(s+l)).T
    for j in range(3):
        h=[200,200,100][j]
        z=[300,100,0][j]
        sub=liq[64*j:64*(j+1)][::-1]
        plane=Image.fromarray(ramp(sub)).resize((241*dx*S,h*S),Image.Resampling.NEAREST)
        im.paste(plane,(left*S,(y+z)*S))
    for v in [10,20,30,35]:
        pos=y+(35-v)*20
        text(left-36,pos,str(v),38,3,cool,'rm')
        line(left-23,pos,left-7,pos,'#8BB3B7')
    def x0(j):return left+dx*j+5
    def y0(v):return y+(35-float(v['C']))*20
    for phase,col,weight in [(0,'#102438',10),(1,ivory,4)]:
        d.line([(x0(j)*S,y0(v)*S) for j,v in enumerate(cut)],fill=col,width=weight*S,joint='curve')
    for j in [45,165]:
        x=x0(j)
        for a in range(0,500,23):
            line(x,y+a,x,y+a+9,'#112133',5)
            line(x+2,y+a,x+2,y+a+9,ivory,2)
    xx=2880
    text(xx,y+22,['01    /    2 K LAG','02    /    NO RETURN'][i],34,2,sea)
    text(xx,y+112,label,64,0)
    text(xx,y+212,'At 480 s',39,1,cool)
    text(xx,y+296,'%.2f °C'%float(cut[-1]['C']),84,0)
    text(xx,y+411,'%.3f g liquid in A'%float(cut[-1]['liquidA_g']),47,2,ember)
    text(xx,y+484,'%.2f J excess, both lots'%float(cut[-1]['excess_J']),39,1,cool)
for t in [0,90,120,240,330,360,480]:
    text(left+5+t*5,1795,str(t),38,3,ivory,'mm')
text(left,1885,'Time (s)      /      Dashed: 3 g from pool at 90 s, 1 g from B at 330 s',40,1,cool)
line(1935,1886,2024,1886,ivory,5)
text(2060,1885,'Cell temperature',40,1)
text(3640,1885,'Vertical axis: A transition threshold (°C)',40,1,cool,'rm')
line(180,1960,3640,1960)
text(180,2042,'192 transition bands in lot A   /   2 s records   /   0.25 s solver step',40,1,sea)
text(3640,2042,'Conditional thermal model   ·   No physical validation',40,1,ivory,'rm')
full=im.resize((W,H),Image.Resampling.LANCZOS)
full.save(base.with_suffix('.png'))
full.resize((1440,810),Image.Resampling.LANCZOS).save(base.with_suffix('.jpg'),quality=95,subsampling=0)
