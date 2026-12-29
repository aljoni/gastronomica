"""Vector scientific plate. Run with a fresh output SVG path."""
import argparse
from html import escape
import json
from pathlib import Path

HERE = Path(__file__).resolve().parent
MINT, GOLD, ICE, GRAY = '#77e5d1', '#ffc178', '#eff6fb', '#9badc1'


def build(data):
    nodes = ['''<svg xmlns="http://www.w3.org/2000/svg" width="1920" height="1080"
 viewBox="0 0 1920 1080" role="img" aria-labelledby="title desc">
<title id="title">The third cylinder</title>
<desc id="desc">A two-time relaxation fit on the first two polyvinyl alcohol gel cylinders overestimates stress loss in the third cylinder. During later holds the constant control predicts stress more accurately.</desc>
<defs>
 <linearGradient id="paper" x1="0" x2=".95" y1=".3" y2="1"><stop stop-color="#101c2b"/><stop offset="1" stop-color="#09111b"/></linearGradient>
 <linearGradient id="difference" x1=".3" y1="0" x2="1" y2="0"><stop stop-color="#ffc178" stop-opacity=".07"/><stop offset="1" stop-color="#ffc178" stop-opacity=".27"/></linearGradient>
</defs>
<rect width="1920" height="1080" fill="url(#paper)"/>''']
    add = nodes.append
    def text(x,y,content,size=24,color=ICE,anchor='start',family='Arial, sans-serif',weight=400):
        add(f'<text x="{x}" y="{y}" fill="{color}" font-size="{size}" font-family="{family}" '
            f'font-weight="{weight}" text-anchor="{anchor}">{escape(content)}</text>')
    def rule(x,y,x2,y2,c='#344153',width=1.5,dash='none'):
        add(f'<path d="M{x} {y}L{x2} {y2}" stroke="{c}" stroke-width="{width}" stroke-dasharray="{dash}"/>')
    def circle(x,y,r,c):
        add(f'<circle cx="{x:.2f}" cy="{y:.2f}" r="{r}" fill="{c}"/>')
    def points(x,y,values):
        return ' '.join(f'{x(i):.2f},{y(v):.2f}' for i,v in enumerate(values))
    text(96,80,'G A S T R O N O M I C A     /     L I P I D S   X',22,MINT,weight=700)
    text(1824,80,'MECHANICS     •     RELAXATION STUDY',22,GRAY,'end')
    rule(96,111,1824,111)
    text(92,206,'The third cylinder',84,ICE,family='Georgia, serif')
    text(98,263,'A model fitted to two gels predicts too much stress loss in the third.',34)
    rule(96,314,1824,314)
    records = data['records']
    text(98,375,'First compression hold',32,weight=700)
    text(98,423,'Stress remaining  /  % of each initial half-second mean',24,GRAY)
    x = lambda i:178+948*(i+.5)/60
    y = lambda v:481+(1-v)*1950
    for j in range(5):
        line = y(1-j*.05)
        rule(178,line,1126,line)
        text(156,line+7,str(100-5*j),23,GRAY,'end')
    for k in range(0,31,5):
        z=178+948*k/30
        rule(z,871,z,880,'#869ab2')
        text(z,909,str(k),22,GRAY,'middle')
    text(652,946,'Time into hold  /  s',23,GRAY,'middle')
    curves = [[a/v['measured_Pa'][0] for a in v['measured_Pa']]
              for v in (records['S1.1'],records['S2.1'],records['S3.1'])]
    target = data['fits']['two']['shape']
    rev = lambda j:x(59-j)
    add(f'<polygon fill="url(#difference)" points="{points(x,y,curves[2])} {points(rev,y,target[::-1])}"/>')
    for values,color in zip(curves,[MINT,'#8cb5ff',GOLD]):
        add(f'<polyline fill="none" stroke="{color}" stroke-width="2.5" points="{points(x,y,values)}"/>')
        for i,v in enumerate(values):
            circle(x(i),y(v),3.6,color)
    add(f'<polyline fill="none" stroke="{ICE}" stroke-width="3" stroke-dasharray="10 8" points="{points(x,y,target)}"/>')
    text(1100,y(curves[2][-1])-32,'S3   ·   withheld',25,GOLD,'end',weight=700)
    text(1100,855,'S1  &  S2   ·   calibration',24,MINT,'end')
    rule(795,367,866,367,ICE,3,'10 8')
    text(884,375,'Two relaxation times',23)
    rule(1207,354,1207,943)
    text(1270,375,'Withheld cylinder',32,weight=700)
    text(1270,423,'Error in nominal stress  /  kPa RMSE',24,GRAY)
    circle(1282,481,8,GOLD)
    text(1302,489,'Two times',23)
    add(f'<rect x="1486" y="473" width="16" height="16" fill="{ICE}"/>')
    text(1517,489,'Constant stress',23)
    pos = lambda a:1380+184*a
    for k in [1.,1.5,2.]:
        z=pos(k)
        rule(z,537,z,792)
        text(z,825,str(k),22,GRAY,'middle')
    for j in range(1,4):
        z=490+80*j
        text(1270,z+8,f'Hold {j}',23)
        a,b=[records['S3.'+str(j)][k]['RMSE_Pa']/1000 for k in ('two','constant')]
        rule(pos(a),z,pos(b),z,GRAY,3)
        circle(pos(a),z,10,GOLD)
        add(f'<rect x="{pos(b)-9:.2f}" y="{z-9}" width="18" height="18" fill="{ICE}"/>')
        for value,c,dy in ((a,GOLD,-18),(b,ICE,33)):
            text(pos(value),z+dy,f'{value:.2f}',21,c,'middle')
    text(1270,886,'Holding stress constant gives lower',25)
    text(1270,923,'error in the last two holds.',25)
    rule(96,971,1824,971)
    text(96,1010,'PVA gel  ·  3 mm compression  ·  20 °C  ·  initial mean supplied to both controls  ·  conditional fit  ·  one withheld cylinder',23,GRAY)
    text(96,1048,'Adapted from Schelkow et al. (2026)  ·  doi.org/10.5281/zenodo.21333840  ·  CC BY 4.0  ·  Gastronomica analysis',21,GRAY)
    add('</svg>')
    return '\n'.join(nodes)+'\n'


if __name__=='__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('output',type=Path)
    args = parser.parse_args()
    with args.output.open('x',encoding='utf-8') as f:
        f.write(build(json.loads((HERE/'hold.json').read_text())))
