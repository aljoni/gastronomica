"""Resolution-independent research diagrams. All coordinates use recorded data."""
import sys,csv
from html import escape
from pathlib import Path
out=Path(sys.argv[1])
def records(name):
    with (out/name).open() as f:
        for r in csv.DictReader(f):
            yield {k:(v if k in ('case','stroke') else float(v)) for k,v in r.items()}
ink,sea,fire,ochre,mist,pale,grey='#153531','#06796f','#b1461f','#f3bb4a','#b7d7ce','#faf9f3','#526863'
def txt(x,y,s,size=18,c=ink,w='normal',side='start',font='Arial, sans-serif'):
    draw(f'<text x="{x}" y="{y}" font-size="{size}" fill="{c}" font-weight="{w}" text-anchor="{side}" font-family="{font}">{escape(str(s))}</text>')
def box(x,y,w,h,c):
    draw(f'<rect x="{x}" y="{y}" width="{w}" height="{max(h,0)}" fill="{c}"/>')
def line(coords,c,width=2,d='none'):
    pts=' '.join(f'{x:.3f},{y:.3f}' for x,y in coords)
    draw(f'<polyline fill="none" points="{pts}" stroke="{c}" stroke-width="{width}" stroke-dasharray="{d}"/>')
def header(title,subtitle,number):
    items.clear()
    draw('<svg xmlns="http://www.w3.org/2000/svg" width="1100" height="700" viewBox="0 0 1100 700" role="img"><title>'+title+'</title>')
    box(0,0,1100,700,pale)
    box(0,0,1100,45,ink)
    txt(38,30,'G A S T R O N O M I C A     /     L I P I D S   X X I',15,pale,'bold')
    txt(1062,30,'SYNTHETIC    /    '+number,15,ochre,'bold','end')
    txt(40,101,title,44,ink,'normal','start','Georgia, serif')
    txt(40,137,subtitle,21,grey)
def save(name,caption):
    line([(40,635),(1060,635)],mist)
    txt(40,674,caption,18,grey)
    draw('</svg>')
    (out/(name+'.svg')).write_text('\n'.join(items)+'\n')
items=[]
draw=items.append
hist=[r for r in records('history.csv') if r['case']=='Reference']
header('When the outlet stops, the inside keeps changing','Liquid in the bed, crystals and collected liquid add to 1,404 mg. The 840 mg frame stays inside.','01')
for x,label,color in [(42,'Liquid inside',sea),(267,'Crystals',mist),(456,'Collected',fire)]:
    box(x,169,22,18,color)
    txt(x+32,185,label,19)
box(110,244,720*1.27,310,fire)
for keys,c in [(('in_liquid_g','crystal_g'),mist),(('in_liquid_g',),sea)]:
    points=['110,554']
    for t,r in enumerate(hist):
        y=554-sum(r[k] for k in keys)*310/1.404
        points.extend(f'{110+u*1.27:.3f},{y:.3f}' for u in (max(0,t-.5),min(720,t+.5)))
    points.append('1024.4,554')
    draw(f'<polygon points="{" ".join(points)}" fill="{c}"/>')
for i in [0,350,700,1050,1404]:
    y=554-i*310/1404
    txt(97,y+6,i,17,ink,'normal','end')
txt(55,225,'mg')
for t in [0,180,360,540,720]:
    x=110+t*1.27
    txt(x,583,f'{t} s',17,ink,'normal','middle')
    if t in (180,540):line([(x,242),(x,557)],pale,2,'6 5')
for t,words in [(90,'46 °C   /   4 kPa'),(360,'12 °C   /   1 kPa'),(630,'46 °C   /   4 kPa')]:
    txt(110+t*1.27,226,words,18,ink,'bold','middle')
txt(1040,185,'16 layers   /   16 steps per second',17,grey,'normal','end')
txt(550,617,'From 180 to 540 s, liquid inside falls from %.0f to %.0f mg. Collection stays at %.2f mg.'%(
    hist[180]['in_liquid_g']*1000,hist[540]['in_liquid_g']*1000,hist[180]['total_out_g']*1000),20,ink,'bold','middle')
save('Inventory','One sample per second. Colour bands show how the mass is divided. Height on this plot has no spatial meaning.')
header('Same height, different internal stress','A 300 s piston stroke either precedes or follows a sealed hold. The outlet opens again at 601 s.','02')
timing={(r['stroke'],r['s']):r for r in records('timing.csv') if r['hz']==256}
for j,(name,label) in enumerate([('early','Stroke first'),('late','Hold first')]):
    x=52+527*j
    v=timing[name,601]
    txt(x,199,label,26,ink,'bold')
    txt(x,235,'5.700 mm   ·   108 mg collected   ·   2 kPa applied',18,grey)
    txt(x,293,'Who carries the load at 601 s?',20,ink,'bold')
    u=445*v['stress_Pa']/2000
    box(x,311,u,36,sea)
    box(x+u,311,445-u,36,ochre)
    txt(x,378,'Frame    %.1f Pa'%v['stress_Pa'],18,sea,'bold')
    txt(x+445,378,'Liquid    %.1f Pa'%v['p_Pa'],18,'#835012','bold','end')
    txt(x,448,'Additional liquid over the next 120 s',20,ink,'bold')
    delivered=(timing[name,721]['out_g']-v['out_g'])*1000
    box(x,473,445,37,'#e0e4db')
    box(x,473,445*delivered/20,37,fire)
    txt(x,537,'0',16)
    txt(x+445,537,'20 mg',16,ink,'normal','end')
    txt(x,597,'+ %.3f mg'%delivered,38,fire,'normal','start','Georgia, serif')
save('Timing','Single layer with a liquid carrier. Temperatures differ by less than 0.00002 °C. Bar lengths represent pressure or mass.')
if not (out/'fine').exists():sys.exit()
header('A narrow front still resists refinement','At 120 s, one layer spans the transition in band B. Compare it with two half-thickness layers.','03')
cells=list(records('fine/layers.csv'))
def layer(n,i):
    return next(r for r in cells if r['case']=='Reference'+str(n) and r['s']==120 and r['i']==i)
def val(n,i):
    c=layer(n,i)
    return c['phi']*(1-c['e'])
for j,(n,a,b) in enumerate([(128,22,35),(256,44,70)]):
    x=92+j*522
    txt(x,198,str(n)+' layers',22,ink,'bold')
    for y in (0,.2,.4,.6):
        line([(x,515-440*y),(x+403,515-440*y)],mist,1)
        txt(x-10,521-440*y,f'{y:.1f}',16,grey,'normal','end')
    step=403/(b-a)
    for k in range(a,b):
        h=440*val(n,k)
        mark=k*128//n==28
        box(x+step*(k-a),515-h,step-1,h,fire if mark else sea)
    txt(x+201,548,'Original height 1.031 to 1.641 mm',17,grey,'normal','middle')
    txt(x+201,589,'%.5f'%val(128,28) if j==0 else 'Mean of two   %.5f'%((val(256,56)+val(256,57))/2),23,fire,'bold','middle')
txt(40,623,'Liquid volume per initial local volume  ·  orange marks the same material interval on both grids.',18)
save('Front','Each block is one computed cell at 2,048 steps/s. The difference in orange exceeds the 0.01 local test.')
