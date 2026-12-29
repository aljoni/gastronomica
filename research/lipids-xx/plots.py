"""Deterministic vector diagnostics. JDK calculations and parsed records are the only inputs."""
from pathlib import Path
from html import escape
from csv import DictReader
import sys
data, dest = map(Path,sys.argv[1:])
dest.mkdir()
def rows(p):
    with p.open() as f:
        return list(DictReader(f))
ink,teal,amber,red,muted,blue = "#102e35","#006d67","#da9127","#ad3c2c","#52696c","#4254a0"
def txt(x,y,string,size=20,color=ink,weight=400,anchor="start"):
    v.append(f'<text x="{x}" y="{y}" fill="{color}" font-size="{size}" font-weight="{weight}" text-anchor="{anchor}">{escape(string)}</text>')
def line(x,y,u,b,c="#c4d1ce",w=1,dash=""):
    v.append(f'<path d="M{x} {y} L{u} {b}" stroke="{c}" stroke-width="{w}" {dash}/>')
def rect(x,y,w,h,c):
    v.append(f'<rect x="{x}" y="{y}" width="{w}" height="{h}" fill="{c}"/>')
def start(number,title,sub):
    v[:]=['<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1280 820" width="1280" height="820" font-family="Helvetica Neue,Arial,sans-serif">',f'<title>{escape(title)}</title>']
    rect(0,0,1280,820,"#f8f8f2")
    rect(0,0,1280,10,teal)
    txt(64,61,'GASTRONOMICA    /    LIPIDS XX      +      MATERIAL VOLUME',18,teal,700)
    txt(1215,61,number+'   /   03',18,muted,600,'end')
    txt(61,126,title,46,ink,700)
    txt(64,168,sub,23,muted)
def end(name,note):
    line(63,747,1216,747)
    txt(64,789,note,19,muted)
    (dest/(name+'.svg')).write_text('\n'.join(v+['</svg>\n']))
def scale(lo,hi,l,r):
    return lambda val:l+(r-l)*(float(val)-lo)/(hi-lo)
def graph(left,top,width,height,xt,yt,title,xunit):
    x=scale(xt[0],xt[-1],left,left+width)
    y=scale(yt[0],yt[-1],top+height,top)
    txt(left,top-27,title,22,ink,700)
    for j in yt:
        line(left,y(j),left+width,y(j))
        txt(left-12,y(j)+6,str(j),17,muted,400,"end")
    for j in xt:
        txt(x(j),top+height+25,str(j),17,muted,400,"middle")
    txt(left+width/2,top+height+55,xunit,18,muted,500,"middle")
    return x,y
def path(points,c,style="",w=4):
    p=" ".join(f"{a:.3f},{b:.3f}" for a,b in points)
    v.append(f'<polyline fill="none" stroke="{c}" stroke-width="{w}" points="{p}" stroke-linejoin="round" {style}/>')
def key(x,y,label,c,style=""):
    line(x,y-7,x+32,y-7,c,5,style)
    txt(x+44,y,label,19,ink,500)
dash='stroke-dasharray="11 6"'
dot='stroke-dasharray="3 5"'
v=[]
history=rows(Path('audit/reference/history.csv'))
direct=[r for r in history if r['trial']=='Direct']
start('01','Did the missing height leave as liquid?',
      'XIX Direct   /   20 mm cube, 7.2 g initially. The 32 W heater stops at 180 s. The pan stays hot.')
x,y=graph(108,271,490,290,[0,90,180,270,360],[0,10,20,30,40],'Extra space needed   /   % of initial volume','Elapsed time  (s)')
line(x(180),y(0),x(180),y(40),muted,2,dash)
for k,c,s in [('cell_d',red,''),('global_d',teal,dash)]:
    path([(x(r['s']),y(float(r[k])*100)) for r in direct],c,s)
key(108,667,'Worst element',red)
key(336,667,'Whole specimen',teal,dash)
txt(108,709,'Peak shortfall equals 35.54% of initial cell volume.',19,ink,500)
x,y=graph(729,271,458,290,[0,90,180,270,360],[0,0.4,0.8,1.2,1.6],'Where the convertible 1.44 g went   /   g','Elapsed time  (s)')
line(x(180),y(0),x(180),y(1.6),muted,2,dash)
for func,c,s in [(lambda r:float(r['internal_liquid_g']),teal,''),(lambda r:.9*float(r['film_mL']),red,dash),
                 (lambda r:1.44-float(r['internal_liquid_g'])-.9*float(r['film_mL']),blue,dot)]:
    path([(x(r['s']),y(func(r))) for r in direct],c,s)
key(711,667,'Internal liquid',teal)
key(895,667,'Film',red,dash)
key(1007,667,'Unconverted',blue,dot)
txt(711,709,'At 360 s, 1.137 g remains liquid inside.',19,ink,500)
end('Packing','Left assumes additive volumes at 900 kg/m³ throughout. Right shows recorded mass. Synthetic model, 4³ cells, 1 s samples.')
start('02','Melting can lift the surface as liquid leaves',
      'XX fixed-area column   /   The base touches a 49 °C bath, then 12 °C, then 49 °C. Outlets are sealed or metered.')
hist=rows(data/'history.csv')
standard=[r for r in hist if r['case']=='standard']
x,y=graph(100,270,509,291,[0,180,360,540,720],[18,18.5,19,19.5,20,20.5],'Free top height   /   mm','Elapsed time  (s)')
for u in (180,540):line(x(u),270,x(u),561,muted,2,dot)
for name,c,s in [('retained',teal,''),('equalSealed',blue,dot),('standard',red,dash)]:
    path([(x(r['s']),y(r['height_mm'])) for r in hist if r['case']==name],c,s)
key(84,661,'Sealed',teal)
key(204,661,'Sealed, equal density',blue,dot)
key(459,661,'Metered',red,dash)
txt(84,711,'The metered top rises 0.015 mm before falling.',18)
x,y=graph(737,270,450,291,[0,180,360,540,720],[0,0.2,0.4,0.6,0.8,1],'Liquid mass in the metered trial   /   g','Elapsed time  (s)')
for u in (180,540):line(x(u),270,x(u),561,muted,2,dot)
for k,c,s in [('liquid_g',teal,''),('collected_g',red,dash)]:
    path([(x(r['s']),y(r[k])) for r in standard],c,s)
key(737,661,'Inside',teal)
key(891,661,'Cumulative collection',red,dash)
txt(721,711,'At 540 s, 0.425 g collected. No liquid remains inside.',18)
end('Column','32 layers, 64 steps/s, 1 s samples. Synthetic liquid at 810 kg/m³ or 900 in the equal-density control. Height axis starts at 18 mm.')
start('03','A way to tell the histories apart',
      'At 25 °C, draw 0.360 g from 0.720 g of liquid. Vary which fractions leave. Then cool to a common target.')
sel=[r for r in rows(data/'selection.csv') if r['bands']=='40']
txt(68,235,'Heat given up during cooling from 25 °C   /   J',23,ink,700)
for i,(p,c,label) in enumerate([('low',teal,'Lowest melting first'),('mixed',blue,'Equal share of each'),('high',red,'Highest melting liquid first')]):
    rect(70+i*385,261,20,20,c)
    txt(102+i*385,278,label,20)
for j,target in enumerate((22.5,20,15)):
    x=107+j*390
    txt(x+139,346,f'Cool to {target} °C',22,ink,600,'middle')
    for yv in [0,50,100]:
        line(x-12,620-2.5*yv,x+281,620-2.5*yv)
        if j==0:txt(x-24,626-2.5*yv,str(yv),16,muted,500,'end')
    for i,(p,c) in enumerate([('low',teal),('mixed',blue),('high',red)]):
        q=next(float(r['heat_rejected_from_25_J']) for r in sel if r['policy']==p and float(r['T_C'])==target)
        rect(x+i*95,620-2.5*q,77,2.5*q,c)
        txt(x+i*95+38.5,612-2.5*q,f'{q:.1f}',20,ink,600,'middle')
txt(66,700,'At 22.5 °C, the three samples differ by up to 27 J. Once fully solid, all three agree.',23,ink,500)
end('Selection','Synthetic equilibrium bands. Each bar is a separate hold from 25 °C. The 4, 40 and 400 band calculations agree at these targets.')
