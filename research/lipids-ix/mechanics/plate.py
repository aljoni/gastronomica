"""Static vector plate from withheld measurements and frozen fits. Python standard library."""
import json
from pathlib import Path
from statistics import mean
import sys
from xml.sax.saxutils import escape

HERE=Path(__file__).resolve().parent
INK='#fff1d7'
MUTED='#adc1cf'
GRID='#33495a'
SEA='#69e0cc'
APRICOT='#ffae74'
LILAC='#d3c4ff'
DARK='#091724'
SANS='Helvetica Neue,Arial,sans-serif'
SERIF='Georgia,Times New Roman,serif'


def points():
    def read(key):
        return json.loads((HERE/(key+'.json')).read_text(encoding='utf-8'))
    primary,slip,coupled=(read(k) for k in ('primary','slip','coupled'))
    if len(set(x['SHA256'] for x in (primary,slip,coupled)))!=1:
        raise ValueError('Inconsistent source records')
    for group in ('1p2','0p6','0p3'):
        base=primary['groups'][group]
        for name in base['held']:
            per={**base['per_unit'][name],**slip['primary'][group]['per_unit'][name]}
            spans=coupled['primary'][group]['dwells'][name]['compression2']
            if len(spans)!=3 or None in spans:
                raise ValueError('Missing dwell')
            left=[per[k]['area'][1]-per[k]['area'][0] for k in ('observed','slip','maxwell')]
            right=[mean(x['observed_Pa'] for x in spans)]
            right.extend(mean(x['predicted_Pa'][k] for x in spans) for k in ('slip','maxwell'))
            yield group.replace('p','.')+'%',name,left,right


def draw():
    svg=['<svg xmlns="http://www.w3.org/2000/svg" width="1920" height="1080" viewBox="0 0 1920 1080" role="img" aria-labelledby="title desc">',
         '<title id="title">A smaller loop, a missed pause</title>',
         '<desc id="desc">Six withheld alginate cylinders. During near-holds the weakening slider predicts small stress increases while measured and Maxwell stresses decline. In cycle two all measured loops and all weakening slider loops shrink while all Maxwell loops grow.</desc>',
         '<rect width="1920" height="1080" fill="'+DARK+'"/>']
    add=svg.append

    def label(x,y,s,size=24,color=INK,anchor='start',family=SANS,weight='normal',space=0):
        add(f'<text fill="{color}" x="{x}" y="{y}" font-family="{family}" font-size="{size}" '
            f'font-weight="{weight}" letter-spacing="{space}" text-anchor="{anchor}">{escape(s)}</text>')

    def rule(x1,y1,x2,y2,color=GRID,width=1):
        add(f'<path d="M{x1} {y1} L{x2} {y2}" stroke="{color}" stroke-width="{width}"/>')

    def marker(x,y,i):
        if i==0:
            add(f'<circle cx="{x}" cy="{y}" r="9" fill="{SEA}"/>')
        if i==1:
            add(f'<rect x="{x-7}" y="{y-7}" width="14" height="14" fill="{APRICOT}"/>')
        if i==2:
            add(f'<path d="M{x} {y-10} l10 10 -10 10 -10 -10 Z" fill="{LILAC}"/>')

    def numeric(x):
        return str(x).replace('-', '−')

    label(80,64,'GASTRONOMICA    /    LIPIDS IX',20,SEA,weight='bold',space=3)
    label(1840,64,'MATERIAL MEMORY      01',20,MUTED,'end',space=3)
    rule(80,89,1840,89)
    label(80,173,'A smaller loop, a missed pause',74,INK,family=SERIF)
    label(82,223,'Six withheld alginate cylinders. Both models fit the first cycle on three other specimens in each group.',27,MUTED)
    for i,(x,name) in enumerate([(95,'Derived from observations'),(570,'Weakening slider'),(965,'Maxwell')]):
        marker(x,278,i)
        label(x+24,286,name,24,[SEA,APRICOT,LILAC][i])
    label(1840,286,'Negative values indicate a decrease.',23,MUTED,'end')
    for x,head,sub,step in ((80,'Loop area change   ·   J/m³','Cycle 2 minus cycle 1, with a closing chord',20),
                            (1120,'Stress change at the pause   ·   Pa','Mean of three near-holds at peak compression',40)):
        label(x,369,head,37,INK,family=SERIF)
        label(x,408,sub,23,MUTED)
        for j in range(7):
            xi=x+j*120
            label(xi,460,numeric((j-5)*step),22,INK if j==5 else MUTED,'middle')
            rule(xi,478,xi,895,MUTED if j==5 else GRID,1.5 if j==5 else 1)
    label(960,460,'Group   /   Cylinder',21,MUTED,'middle')
    for i,(group,name,left,right) in enumerate(points()):
        y=506+65*i+20*(i//2)
        if i in (2,4):
            rule(80,y-42,1840,y-42)
        label(931,y+8,group,24,INK,'end')
        label(960,y+8,'/',22,GRID,'middle')
        label(989,y+8,name,24,MUTED)
        for x,step,values in [(80,20,left),(1120,40,right)]:
            if any(z<-5*step or z>step for z in values):
                raise ValueError('Revise plate domain')
            obs,weak,relax=[x+600+120*z/step for z in values]
            rule(obs,y+9,x+600,y+9,SEA,2)
            marker(obs,y+9,0)
            marker(weak,y-12,1)
            marker(relax,y-12,2)
            add(f'<rect x="{obs+11}" y="{y-2}" width="{78 if values[0] < -100 else 66}" height="25" fill="{DARK}"/>')
            label(obs+15,y+17,numeric(f'{values[0]:.1f}'),22,SEA)
    rule(80,925,1840,925)
    label(80,969,'The weakening slider predicts six smaller loops. It also predicts a slight rise in mean stress during the pauses for every cylinder.',26,INK)
    label(80,1005,'Stress fell in each case. Fixture motion, fluid exchange and structural damage remain unresolved. Exploratory fits only.',24,MUTED)
    label(80,1050,'Faber et al. (2026)   /   doi:10.5281/zenodo.18171138   /   CC BY 4.0   /   Derived data and models by Gastronomica   /   Primary cadence',19,MUTED)
    add('</svg>')
    return '\n'.join(svg)+'\n'


if __name__=='__main__':
    path=Path(sys.argv[1]) if len(sys.argv)==2 else HERE/'comparison.svg'
    with path.open('x',encoding='utf-8') as output:
        output.write(draw())
