"""Offline Phase IX annular cutaway, derived directly from the chamber records."""
from argparse import ArgumentParser
from csv import DictReader
from hashlib import sha256
from html import escape
from math import cos, isfinite, pi, radians, sin
from pathlib import Path

# Phase VIII geometry.csv, coupled, 0 ms, pieces 8 and 9. Lengths in mm.
INNER, OUTER = 17.69301446428622, 25.947112379345157
LOWER, UPPER = 4.223311359061866, 22.448955464443122 - 11.601907847244249
REST, DEAD = 11.601907847244249 - LOWER, 8.928096985983252e-6
AREA = pi*(OUTER**2 - INNER**2)*1e-6
SCALE, ELEV, FLOOR = 6.0, radians(15), 711
VERT = SCALE*cos(ELEV)
WHITE, DIM, GRID = '#f5eee1', '#afc1c3', '#345058'
GOLD, TEAL, BLUE = '#ffbf73', '#6ce2c4', '#91b8ff'
ARMS = ('frozen', 'finite', 'equilibrium')
PALETTE = (BLUE, GOLD, TEAL)
NAMES = ('Frozen species', 'Finite rate', 'Equilibrium')
STYLES = ('10 5', '', '2 6')


def require(ok, message):
    if not ok:
        raise ValueError(message)


def load(root):
    table = {name: [] for name in (*ARMS, 'cold_hot')}
    path = root/'trace.csv'
    digest = sha256(path.read_bytes()).hexdigest()
    hashes = (root/'SHA256SUMS').read_text(encoding='utf8').splitlines()
    require(digest+'  trace.csv' in hashes, 'Trace digest mismatch')
    with path.open(encoding='utf8', newline='') as stream:
        for row in DictReader(stream):
            name = row.pop('case')
            if name in table:
                record = {k: float(v) for k, v in row.items()}
                require(all(map(isfinite, record.values())), 'Nonfinite trace')
                table[name].append(record)
    for name, records in table.items():
        fixed = name == 'cold_hot'
        require(len(records) == 201, 'Incomplete trace for '+name)
        initial = records[0]
        if not fixed:
            require(initial == table['frozen'][0] and initial['base_m'] == 0 and
                    abs(initial['gap_m']*1000-REST)<1e-10, 'Unexpected launch state')
        for i, r in enumerate(records):
            require(abs(r['ms']-i*(6 if fixed else .05)) < 1e-8, 'Mismatched observation clock')
            require(abs(r['area_m2']-AREA)<1e-16 and abs(r['volume_m3']-DEAD-AREA*r['gap_m'])<1e-16,
                    'Volume inconsistent with annular reconstruction')
            require(min(r[k] for k in ('base_m','gap_m','vapor_kg','liquid_kg','air_kg'))>=0,
                    'Negative geometry or mass')
            if fixed:
                require(r['gap_m']==initial['gap_m'] and r['base_m']==0, 'Moving control')
    return table, digest


class Plate:
    def __init__(self):
        self.rows = ['<svg xmlns="http://www.w3.org/2000/svg" width="2200" height="1580" '
                     'viewBox="0 0 2200 1580" role="img" aria-labelledby="title desc">',
                     '<title id="title">Gastronomica · Motion of two annular masses</title>',
                     '<desc id="desc">Three phase-change laws applied to a ten millisecond release. '
                     'The upper surface moves both through base motion and gap growth. '
                     'A separate held thermal cycle compares water phases.</desc>', '<defs>']
        for name, stops in (
                ('back', ('#14252b','#0e1c21','#101e23')),
                ('lidSide', ('#73472c','#d89456','#a25d31')),
                ('lidInner', ('#4b3226','#8b5431','#cf8d4f')),
                ('lidTop', ('#ffdfab','#eabe83','#cb874e')),
                ('footSide', ('#256567','#66a9a2','#467f7c')),
                ('footInner', ('#18393b','#356565','#629a94')),
                ('footTop', ('#bcebd8','#87cabb','#4b978e'))):
            self.rows.append(f'<linearGradient id="{name}" x1="0" y1="0" x2="1" y2=".35">')
            for i, color in enumerate(stops):
                self.rows.append(f'<stop offset="{i/2}" stop-color="{color}"/>')
            self.rows.append('</linearGradient>')
        self.rows.append('</defs><rect width="2200" height="1580" fill="url(#back)"/>')

    def text(self, x, y, content, size=21, color=WHITE, weight=400, align='start', serif=False, space=0):
        face = 'Georgia,serif' if serif else 'Helvetica Neue,Arial,sans-serif'
        self.rows.append(f'<text x="{x:.2f}" y="{y:.2f}" font-family="{face}" font-size="{size}" '
                         f'font-weight="{weight}" text-anchor="{align}" letter-spacing="{space}" '
                         f'fill="{color}">{escape(str(content))}</text>')

    def path(self, data, fill='none', stroke='none', width=1, dash=''):
        extra = f' stroke-dasharray="{dash}"' if dash else ''
        self.rows.append(f'<path d="{data}" fill="{fill}" stroke="{stroke}" stroke-width="{width}"'
                         f' stroke-linecap="round" stroke-linejoin="round"{extra}/>')

    def line(self, x1, y1, x2, y2, color=GRID, width=1.4, dash=''):
        self.path(f'M{x1:.2f},{y1:.2f} L{x2:.2f},{y2:.2f}', 'none', color, width, dash)

    def legend(self,x,y,label,color,dash=''):
        self.line(x,y-7,x+32,y-7,color,4,dash)
        self.text(x+44,y,label,20,color,600)

    def ring(self, cx, bottom, height, kind):
        # Orthographic 90-degree front cut. Back inner wall first,
        # then front outer flanks, exposed radial faces and top annulus.
        def point(r, a, h):
            x = cx+SCALE*r*sin(radians(a))
            y = FLOOR-VERT*h+SCALE*r*cos(radians(a))*sin(ELEV)
            return f'{x:.3f},{y:.3f}'

        def arc(r,a,b,h):
            return (f'A{SCALE*r:.3f},{SCALE*r*sin(ELEV):.3f} 0 {int(abs(b-a)>180)} '
                    f'{int(b<a)} '+point(r,b,h))

        ro, ri, top = OUTER, INNER, bottom+height
        for r,a,b,style in ((ri,90,270,'Inner'),(ro,45,90,'Side'),(ro,270,315,'Side')):
            d = 'M'+point(r,a,top)+arc(r,a,b,top)+'L'+point(r,b,bottom)+arc(r,b,a,bottom)+'Z'
            self.path(d,'url(#'+kind+style+')')
        for a in (45,315):
            face = ('#ffd39d','#d79053') if kind=='lid' else ('#a7dcc6','#539890')
            self.path('M'+'L'.join(point(r,a,h) for r,h in
                      ((ro,top),(ri,top),(ri,bottom),(ro,bottom)))+'Z',face[a==315])
        d = ('M'+point(ro,45,top)+arc(ro,45,315,top)+'L'+point(ri,315,top)+arc(ri,315,45,top)+'Z')
        self.path(d,'url(#'+kind+'Top)', '#ffe0ac' if kind=='lid' else '#bfe6d7', 1.4)

    def section(self, cx, record, title, color, rule, launch):
        x = cx-210
        self.text(x,228,title,32,color,600)
        self.text(x,261,rule,21,DIM)
        base, gap = record['base_m']*1000, record['gap_m']*1000
        top = base+LOWER+gap
        self.rows.append(f'<ellipse cx="{cx}" cy="{FLOOR}" rx="{OUTER*SCALE:.3f}" '
                         f'ry="{OUTER*SCALE*sin(ELEV):.3f}" fill="#102125" stroke="#6d8b8b" '
                         'stroke-dasharray="6 7" stroke-width="1.4"/>')
        self.ring(cx,base,LOWER,'foot')
        self.ring(cx,top,UPPER,'lid')
        # Dimensions reference the two points at the same azimuth on the right meridian.
        for lo,hi,col in [(0,base,TEAL),(base+LOWER,top,GOLD)]:
            if hi-lo<=0:
                continue
            a,b,c = FLOOR-VERT*lo,FLOOR-VERT*hi,cx+178
            self.line(c,a,c,b,col,2)
            for y in (a,b):
                self.line(c-20,y,c+7,y,col,1.8)
        if launch:
            self.text(x,345,'UPPER FACE MOVEMENT',18,GOLD,600,space=2)
            self.text(x,396,'Base lift + gap growth',34,WHITE,serif=True)
            self.text(x,445,'The two annuli translate vertically.',21,DIM)
            self.text(x,470,'Their thicknesses stay fixed.',21,DIM)
            self.text(x,511,f'Initial gap   {gap:.2f} mm',22,GOLD,600)
        else:
            self.text(cx,FLOOR-78,f'{base:.2f} mm lift',20,TEAL,600,'middle')
        self.line(x,774,x+420,774)
        self.text(x,808,'UPPER RISE',17,DIM,600,space=2)
        self.text(x+420,812,f'{base+gap-REST:.2f} mm',31,color,600,'end')
        for i,(label,value,unit) in enumerate([
                ('Gap growth',gap-REST,'mm'),('Wall heat to fluid',record['heat_J']*1e3,'mJ'),
                ('Gauge work',record['gauge_work_J']*1e3,'mJ'),('Liquid',record['liquid_kg']*1e6,'mg')]):
            y=850+33*i
            self.text(x,y,label,21,DIM)
            self.text(x+420,y,f'{value:.3f} {unit}',22,WHITE,500,'end')

    def chart(self, x, name, unit, series, times, ticks, ymin, ymax, fixed=False):
        left, right, floor, ceil = x+57, x+600, 1403, 1154
        def tx(t): return left+(right-left)*t/times[-1]
        def ty(v): return floor-(v-ymin)/(ymax-ymin)*(floor-ceil)
        self.text(x,1069,name,31,WHITE,600)
        self.text(x+600,1069,unit,22,DIM,500,'end')
        if fixed:
            self.legend(x,1115,'Liquid',GOLD)
            self.legend(x+140,1115,'Vapour',BLUE,'10 5')
            self.line(tx(500),ceil,tx(500),floor,DIM,1.5,'4 5')
            self.text(x+600,1115,'Power reverses at 500 ms',19,DIM,400,'end')
        else:
            for at,label,col,dash in zip((x,x+205,x+371),NAMES,PALETTE,STYLES):
                self.legend(at,1115,label,col,dash)
        for tick in ticks:
            y=ty(tick)
            self.line(left,y,right,y,GRID if tick else '#78999b',1.4)
            self.text(left-13,y+7,str(tick),19,DIM,400,'end')
        for t in times:
            self.line(tx(t),floor,tx(t),floor+6,DIM,1.5)
            self.text(tx(t),floor+31,str(t),19,DIM,400,'middle')
        self.text((left+right)/2,1467,'Elapsed time (ms)',19,DIM,400,'middle')
        for data,field,k,col,dash in series:
            points=[]
            for r in data:
                if r['ms'] > times[-1]+1e-9:
                    break
                v=r[field]*k
                require(ymin<=v<=ymax,'Chart range exceeded for '+field)
                points.append(f"{tx(r['ms']):.2f},{ty(v):.2f}")
            require(len(points)>1,'Empty trace')
            self.path('M'+'L'.join(points),'none',col,3.3,dash)


def build(table, digest):
    page=Plate()
    page.text(75,58,'GASTRONOMICA     /     THE BRITISH KITCHEN     /     IX',21,GOLD,600,space=2.2)
    page.text(2125,58,'COMPUTATIONAL STUDY     ·     CHAMBER  06',19,DIM,600,'end',space=1.8)
    page.text(72,130,'What moved the upper surface?',62,WHITE,serif=True)
    page.text(75,171,'One annular chamber, three phase-change laws. The guides allow vertical motion only. '
                    f"Each release starts at {table['finite'][0]['gauge_Pa']/1000:+.2f} kPa gauge.",24,DIM)
    page.line(75,192,2125,192)
    page.text(88,311,'mm',18,DIM,600,'end')
    for mm in range(0,61,10):
        y=FLOOR-mm*VERT
        page.text(88,y+6,str(mm),19,DIM,400,'end')
        page.line(101,y,120,y,DIM)
        page.line(120,y,2125,y,'#243a41' if mm else '#688488',1.3)
    page.section(350,table['finite'][0],'At release',WHITE,'0 ms   ·   common geometry',True)
    for i,name in enumerate(ARMS):
        page.section(865+515*i,table[name][-1],NAMES[i],PALETTE[i],
                     ('10 ms   ·   no phase exchange','10 ms   ·   transfer speed 1 m/s',
                      '10 ms   ·   immediate exchange')[i],False)
    page.text(75,1000,'Axisymmetric cutaway   /   Upper mass in gold, lower mass in green. '
              'The open quadrant is a viewing cut. Brackets show the full gap and base lift.',21,DIM)
    page.line(75,1023,2125,1023)
    for x,title,field,k,unit,times,ticks,lo,hi in (
            (75,'Pressure during release','gauge_Pa',.001,'kPa gauge',[0,.5,1,1.5,2],[0,10,20,30,40],-4,46),
            (791,'Fluid temperature','gas_C',1,'°C',[0,2,4,6,8,10],[70,80,90,100,110],60,113)):
        series=[(table[key],field,k,col,dash) for key,col,dash in zip(ARMS,PALETTE,STYLES)]
        page.chart(x,title,unit,series,times,ticks,lo,hi)
    page.chart(1506,'Separate fixed chamber','mg',[(table['cold_hot'],'liquid_kg',1e6,GOLD,''),
               (table['cold_hot'],'vapor_kg',1e6,BLUE,'10 5')],[0,300,600,900,1200],[0,3,6,9,12],0,13,True)
    page.line(75,1493,2125,1493)
    page.text(75,1530,'The held control starts from a different state. Its wall is cooled then heated. '
              'Shading is illustrative. No continuous bake or physical validation is implied.',21,WHITE)
    page.text(75,1562,'TRACE  /  SHA-256     '+digest,16,DIM,500,space=.75)
    page.text(2125,1562,'FIXED RADII AND THICKNESSES    /    COMPUTED DISPLACEMENTS',16,DIM,600,'end',space=1.6)
    return '\n'.join(page.rows+['</svg>',''])


if __name__ == '__main__':
    parser=ArgumentParser(description=__doc__)
    parser.add_argument('results',type=Path)
    parser.add_argument('output',type=Path)
    args=parser.parse_args()
    svg=build(*load(args.results))
    with args.output.open('x',encoding='utf8',newline='\n') as stream:
        stream.write(svg)
