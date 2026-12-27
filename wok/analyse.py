#!/usr/bin/env python3
"""Audit the twelve shell experiments directly from Trial output. Python 3.10+, NumPy."""
import argparse
import csv
import hashlib
import math
from html import escape
from pathlib import Path

import numpy as np

MAIN = ('still', 'stir', 'only', 'toss')
RUNS = MAIN + ('plane', 'flat', 'dry', 'friction', 'fine', 'depth', 'time', 'centre')
LABELS = ('Rest', 'Blade', 'Toss', 'Both')
MATERIALS = ('Beef', 'Pepper', 'Onion')
RATE = 60
INSERT = 90 * RATE


def require(condition, text):
    if not np.all(condition):
        raise ValueError(text)


def peak(a):
    return float(np.max(np.abs(a)))


def check(delta, limit, name):
    err = peak(delta)
    require(err < limit, f'{name} mismatch of {err:.12g} exceeds {limit}')
    return err


def sha(path):
    h = hashlib.sha256()
    with path.open('rb') as f:
        for chunk in iter(lambda: f.read(2**20), b''):
            h.update(chunk)
    return h.hexdigest()


def columns(path):
    with path.open() as f:
        labels = next(f).strip().split(',')
        rows = np.loadtxt(f, delimiter=',', ndmin=2)
    require(len(labels) == rows.shape[1] and np.isfinite(rows).all(), path.name)
    return dict(zip(labels, rows.T.copy()))


def actions(path, run, ticks):
    with path.open() as f:
        rd = csv.reader(f)
        require(next(rd) == ['tick','absorbedW','action','coatG','insert'], path.name)
        rows = list(rd)
    require(len(rows) == ticks, 'schedule length')
    for i, row in enumerate(rows):
        act = 'rest'
        if i >= 93*RATE and run not in ('plane','still'):
            if (i-93*RATE) % (6*RATE) < 3*RATE:
                if run != 'only':
                    act = 'stir'
            elif run != 'stir':
                act = 'toss'
        expect = [i, 1650 if i < 86*RATE else 950, act,
                  12 if i == 86*RATE and run != 'dry' else 0, int(i == INSERT)]
        require(row == list(map(str, expect)), f'{path.name} at {i}')
    return np.array([float(row[1]) for row in rows]), np.cumsum([float(row[3]) for row in rows])


def steel(records, x, audit):
    # Independently integrate the polar metric with the same cell-centre quadrature.
    nr, ns = int(x['nr'][0]), int(x['ns'][0])
    radius, h = x['radius'][0]/1000, x['height'][0]/1000
    r = np.repeat((np.arange(nr)+.5)*radius/nr, ns)
    areas = r*radius/nr*(2*np.pi/ns)*np.hypot(1, 2*h*r/radius**2)
    audit['shellAreaM2'] = areas.sum()
    audit['steelKg'] = areas.sum()*7850*.0015
    audit['peakOilMm'] = records[:,:,1].max()
    for i in range(0, len(records), 512):
        sub = slice(i, i+512)
        t, depth = records[sub].astype('d').transpose(2,0,1)
        require((t >= 20) & (t <= 300) & (depth >= 0), 'steel or coating bounds')
        oil = depth*917*areas  # grams
        specific = 425*t + .3865*t**2 - (.00169/3)*t**3 + 5.55e-7*t**4
        stored = (specific*areas*7850*.0015 + oil*2.010*t).sum(axis=1)
        avg = (t*areas).sum(axis=1)/areas.sum()
        moment = (oil * r*1000).sum(axis=1)
        radius_mm = np.divide(moment, oil.sum(axis=1), out=np.zeros_like(avg), where=moment>0)
        for key, actual, atol in [('shellJ',stored,.025), ('oilG',oil.sum(axis=1),1e-6),
                                   ('oilRadius',radius_mm,1e-5), ('steelC',avg,2e-5),
                                   ('peakC',t.max(axis=1),2e-5), ('minC',t.min(axis=1),2e-5)]:
            er = check(actual-x[key][sub], atol, key)
            audit['f32Err_'+key] = max(er, audit.get('f32Err_'+key,0))


def parcels(path, f, x, audit):
    n = f.shape[1]
    p = np.loadtxt(path, delimiter=',', skiprows=1).reshape(-1,n,11)
    require(np.isfinite(p).all() and p.shape[0] == 181, 'ID history shape')
    require(p[:,:,0] == np.arange(90,271)[:,None], 'ID history clock')
    require(p[:,:,1] == np.arange(n), 'ID ordering')
    require(p[:,:,2] == f[0,:,6], 'ID group')
    require((f[:,:,6] == p[0,:,2]) & (f[:,:,4] == 9.5), 'fixed ID / radius')
    require((f[:,:,5] == np.choose(p[0,:,2].astype(int), [4,3,3,3.5])), 'half-depth')
    require(f[:,:,15] > 0, 'mass')
    require((f[:,:,11:15] >= 0) & (f[:,:,11:15] <= 1), 'fraction bounds')
    require(f[:,:,16:19] >= 0, 'motion magnitudes')
    require(np.diff(f[:,:,17], axis=0) >= 0, 'path monotonicity')
    require(np.isin(f[:,:,7],(0,1)) & np.isin(f[:,:,19],(0,1,2)), 'class values')
    require(f[:,:,7]*(f[:,:,19] != 0) == 0, 'exclusive contact')
    require(np.diff(p[:,:,[3,4,5,6,8]],axis=0) >= 0, 'history monotonicity')
    require(p[:,:,3:6].sum(axis=2) <= p[:,:,0]-90+1e-8, 'time allocation')
    obs = slice(INSERT,None,RATE)
    for k, col, atol in [(10,10,2e-5),(15,9,5e-7),(17,8,.002)]:
        check(f[::RATE,:,k]-p[:,:,col],atol,'ID cross-check')
    for key, actual, tol in [('onS',p[:,:,3].mean(axis=1),1e-8), ('airS',p[:,:,4].mean(axis=1),1e-8),
                              ('turns',p[:,:,6].sum(axis=1),1e-8), ('contactJ',p[:,:,7].sum(axis=1),1e-6)]:
        audit['idErr_'+key] = check(actual-x[key][obs],tol,key)
    mass = f[:,:,15].astype('d')
    temp = mass*f[:,:,10]
    contact = f[:,:,7].sum(axis=1)
    items = [('massG',mass.sum(axis=1),1e-5), ('waterG',(mass*f[:,:,11]).sum(axis=1),1.5e-5),
             ('foodC',temp.sum(axis=1)/mass.sum(axis=1),2e-5),
             ('contact',contact.astype('d')/n,1e-12), ('air',(f[:,:,19]==2).mean(axis=1),1e-12),
             ('carried',(f[:,:,19]==1).mean(axis=1),1e-12),
             ('areaCm2',contact.astype('d')*math.pi*.95**2,1e-9),
             ('travel',f[:,:,17].mean(axis=1,dtype='d'),.002),('gapMm',f[:,:,18].max(axis=1),2e-5),
             ('hotC',f[:,:,8:10].max(axis=(1,2)),2e-5)]
    for kind in range(4):
        subset = p[0,:,2] == kind
        items.append(('mean'+str(kind),temp[:,subset].sum(axis=1)/mass[:,subset].sum(axis=1),2e-5))
    for key, actual, tol in items:
        audit['f32Err_'+key] = check(actual-x[key][INSERT:],tol,key)
    result = []
    for name, group in zip(MATERIALS,[(0,),(1,2),(3,)]):
        sel = np.isin(p[0,:,2],group)
        final = p[-1,sel]
        start = p[0,sel,9].sum()
        grams = final[:,9].sum()
        temperatures = final[:,10]
        result.append(dict(run=audit['run'], material=name, count=len(final), initialG=start, finalG=grams,
                           lostG=start-grams, meanC=np.average(temperatures,weights=final[:,9]),
                           coldestC=min(temperatures), hottestC=max(temperatures),
                           contactS=final[:,3].mean(), airS=final[:,4].mean(), carriedS=final[:,5].mean(),
                           contactJ=final[:,7].sum(), travelM=final[:,8].mean()/1000,
                           turns=int(final[:,6].sum()), meanWaterFraction=np.average(f[-1,sel,11],weights=final[:,9]),
                           meanParcelDenatured=f[-1,sel,14].mean(dtype='d')))
    return result


def read(folder, run):
    x = columns(folder/(run+'.csv'))
    nr,ns = (18,32) if run == 'fine' else (12,24)
    ticks = (60 if run == 'centre' else 270)*RATE+1
    require(np.array_equal(x['t'],np.arange(ticks)/RATE), 'time base')
    require((x['nr']==nr)&(x['ns']==ns)&(x['count']==91)&(x['radius']==180), 'grid')
    require(x['height']==(0 if run in ('flat','plane') else 95), 'shape')
    require(x['loaded']==(np.arange(ticks)>=INSERT), 'insertion')
    power, added = actions(folder/(run+'-actions.csv'),run,ticks)
    check(x['powerW'][1:]-power[:-1],1e-12,'power schedule')
    check(x['inputJ'][1:]-np.cumsum(power[:-1])/RATE,1e-6,'input integral')
    check(x['oilG']-added,1e-8,'coating mass')
    require((x['maxFourier']>=0)&(x['maxFourier']<.90),'shell step limit')
    food0 = x['massG'][INSERT] if ticks>INSERT else 0
    start = x['startJ']
    coating = added*2.010*22
    entry = start-start[0]-coating
    check(entry-(entry[-1]*x['loaded']),1e-8,'one loading event')
    # Split the energy ledger into two independent control volumes.
    shell = start[0]+coating+x['inputJ']+x['roomJ']-x['contactJ']-x['shellJ']
    food = entry+x['contactJ']+x['airJ']+x['conversionJ']-x['vaporJ']-x['foodJ']
    mass = food0*x['loaded']+added-x['massG']-x['oilG']-x['lostG']
    check(shell+food-x['residualJ'],1e-8,'reported energy residual')
    check(mass-x['residualG'],1e-9,'reported mass residual')
    m = dict(run=run, states=ticks, peakMassErrorG=check(mass,1e-7,'mass'),
             peakEnergyErrorJ=check(shell+food,1e-4,'energy'), peakShellErrorJ=check(shell,1e-4,'shell'),
             peakFoodErrorJ=check(food,1e-4,'food'), peakFourier=x['maxFourier'].max(),
             peakOverlap=x['maxOverlap'].max(), rimHits=x['rimHits'][-1], filmLimits=x['filmLimits'][-1],
             maxSteelC=x['peakC'].max(), maxGapMm=x['gapMm'].max(), peakFractionAir=x['air'].max())
    raw = np.memmap(folder/(run+'.f32'),mode='r',dtype='<f4').reshape(ticks,20*91+2*nr*ns)
    require(np.isfinite(raw), 'nonfinite Float32')
    f = raw[:,:20*91].reshape(ticks,91,20)
    require(f[:INSERT]==0,'pre-load material')
    steel(raw[:,20*91:].reshape(ticks,-1,2),x,m)
    ids = folder/(run+'-parcels.csv')
    if run=='centre':
        require(len(ids.read_text().splitlines())==1,'centre material')
        return x,m,[],None
    rows = parcels(ids,f[INSERT:],x,m)
    return x,m,rows,f[INSERT].copy()


def audit_all(folder):
    series, audits, materials = {},[],[]
    for name in RUNS:
        print('Checking',name,flush=True)
        x,m,groups,initial = read(folder,name)
        series[name]=x
        audits.append(m)
        materials.extend(groups)
        if name=='still':
            baseline=initial
        elif initial is not None:
            # The vertical coordinate follows bowl shape. Every cut starts with the same state.
            require(np.array_equal(np.delete(initial,2,axis=1),np.delete(baseline,2,axis=1)), 'matched insertion '+name)
    return series,audits,materials


def table(path, rows):
    with path.open('w', newline='', encoding='utf-8') as f:
        writer = csv.DictWriter(f, fieldnames=tuple(rows[0]), lineterminator='\n')
        writer.writeheader()
        for row in rows:
            writer.writerow({key:format(value,'.12g') if isinstance(value,(np.floating,float))
                             else value for key,value in row.items()})


def datasets(out, series, audits, materials):
    suffix = ['steelC','peakC','minC','oilG','oilRadius','massG','foodC','hotC','waterG','lostG','brown',
              'denatured','contactJ','inputJ','roomJ','airJ','vaporJ','startJ','shellJ','foodJ',
              'conversionJ','turns','airS','onS','travel','contact','air','carried','areaCm2','gapMm']
    table(out/'run-audit.csv',audits)
    table(out/'materials.csv',materials)
    summary=[]
    histories=[]
    for name,x in series.items():
        subs = [r for r in materials if r['run']==name]
        for i in range(0,len(x['t']),RATE):
            histories.append(dict(run=name,t=x['t'][i],loaded=int(x['loaded'][i]),
                                  **{k:x[k][i] for k in suffix}))
        if not subs:
            continue
        held = sum(r['carriedS']*r['count'] for r in subs)/91
        time = x['onS'][-1]
        air = x['airS'][-1]
        summary.append(dict(run=name,**{k:x[k][-1] for k in suffix},carriedS=held,
                            indirectS=180-time-air-held,meanAreaCm2=91*math.pi*.95**2*time/180,
                            peakHotC=x['hotC'].max(),peakFractionAir=x['air'].max(),
                            maxGapMm=x['gapMm'].max(),peakBrown=x['brown'].max()))
    table(out/'endpoints.csv',summary)
    table(out/'per-second.csv',histories)
    fields = ['foodC','lostG','onS','airS','contactJ','travel','turns','brown','denatured']
    changes = [dict(run=r['run'], **{k:r[k]-series['toss'][k][-1] for k in fields})
               for r in summary if r['run']!='toss']
    table(out/'delta-from-combined.csv',changes)
    return {r['run']:r for r in summary}


BG='#10191d'
PANEL='#19252b'
TEXT='#fcf6e8'
MUTED='#acbfc5'
GRID='#34474e'
COLORS=('#c8d5dd','#ffb065','#a299ff','#59d5bc')
GOLD=COLORS[1]
GREEN=COLORS[-1]


class Plate:
    def __init__(self, number, title, description):
        self.svg=['<svg xmlns="http://www.w3.org/2000/svg" width="1320" height="888" viewBox="0 0 1320 888">',
                  '<title>'+escape(title)+'</title>', '<desc>'+escape(description)+'</desc>']
        self.box(0,0,1320,888,BG,0)
        self.label(54,52,'G A S T R O N O M I C A     /     B R E A T H   O F   T H E   W O K',15,GOLD,bold=True)
        self.label(1266,52,'VIRTUAL EXPERIMENT    /    '+number,15,MUTED,end='end')
        self.label(52,119,title,49,TEXT,serif=True)
        self.label(54,160,description,21,MUTED)
        self.rule(54,831,1266,831)
        self.label(54,862,'Gastronomica    /    Deterministic model outputs     •     No experimental uncertainty estimates',16,MUTED)
        self.label(1266,862,'Not for food safety assessment',16,MUTED,end='end')

    def label(self,x,y,s,size=18,color=TEXT,end='start',serif=False,bold=False):
        font = 'Georgia, serif' if serif else 'Helvetica Neue, Arial, sans-serif'
        weight='600' if bold else '400'
        self.svg.append(f'<text x="{x:.2f}" y="{y:.2f}" font-family="{font}" font-weight="{weight}" font-size="{size}" fill="{color}" text-anchor="{end}">{escape(str(s))}</text>')

    def box(self,x,y,w,h,col=PANEL,r=10):
        self.svg.append(f'<rect x="{x:.2f}" y="{y:.2f}" width="{max(0,w):.2f}" height="{h:.2f}" rx="{r}" fill="{col}"/>')

    def dot(self,x,y,r,col):
        self.svg.append(f'<circle cx="{x:.2f}" cy="{y:.2f}" r="{r}" fill="{col}"/>')

    def rule(self,x,y,x1,y1,col=GRID,width=1):
        self.svg.append(f'<path d="M{x:.2f} {y:.2f}L{x1:.2f} {y1:.2f}" stroke="{col}" stroke-width="{width}" stroke-linecap="round"/>')

    def line(self,xs,ys,c,w=3):
        points=' '.join(f'{x:.2f},{y:.2f}' for x,y in zip(xs,ys))
        self.svg.append(f'<polyline fill="none" stroke="{c}" stroke-linejoin="round" stroke-width="{w}" points="{points}"/>')

    def save(self,out,name):
        (out/(name+'.svg')).write_text('\n'.join(self.svg+['</svg>','']),encoding='utf-8')


def treatment_chart(out,series):
    s=Plate('01','Motion redistributed heat and reduced mass loss',
            'Same load and heating schedule. The combined treatment alternated blade strokes and vessel motion.')
    for j,(label,color) in enumerate(zip(LABELS,COLORS)):
        x=60+170*j
        s.rule(x,203,x+28,203,color,4)
        s.label(x+42,209,label,19,color,bold=True)
    s.label(1266,209,'Elapsed seconds after loading    /    91 parcels',18,MUTED,end='end')
    for k,(title,key,step,scale) in enumerate([
        ('Food mean   /   °C','foodC',20,1),('Net mass loss   /   g','lostG',3,1),
        ('Mean cumulative steel contact   /   s','onS',40,1),('Mean distance travelled   /   m','travel',4,.001)]):
        x,y=54+(k%2)*618,235+(k//2)*273
        s.box(x,y,594,253)
        s.label(x+22,y+34,title,20,bold=True)
        l,r,base=x+60,x+505,y+210
        for j in range(4):
            v=base-j*48
            s.rule(l,v,r,v)
            s.label(l-13,v+6,j*step,16,MUTED,end='end')
        for sec in (0,45,90,135,180):
            s.label(l+(r-l)*sec/180,base+27,sec,16,MUTED,end='middle')
        labels=[]
        for name,c in zip(MAIN,COLORS):
            obs = series[name][key][INSERT::30]*scale
            xp=np.linspace(l,r,len(obs))
            yp=base-obs*48/step
            s.line(xp,yp,c,2.8)
            s.dot(r,yp[-1],4,c)
            labels.append((float(yp[-1]),float(obs[-1]),c))
        prev=y+43
        for v,n,c in sorted(labels):
            label_y=max(prev+18,v)
            s.rule(r+6,v,r+18,label_y,c,1)
            number = f'{n:.2f}' if 0 < n < .1 else f'{n:.1f}'
            s.label(r+23,label_y+5,number,16,c,bold=True)
            prev=label_y
    s.label(54,809,'Means use current mass for food temperature and equal parcel weights for distance and contact. Lines sampled every 0.5 s.',17,MUTED)
    s.save(out,'motion')


def material_chart(out,materials):
    s=Plate('02','A common average hides different exposures',
            'At 180 seconds after loading, the same mechanical treatment can heat one group while cooling another relative to rest.')
    groups={(r['run'],r['material']):r for r in materials}
    for j,m in enumerate(MATERIALS):
        x=54+410*j
        s.box(x,202,391,555)
        s.label(x+21,254,m,35,serif=True)
        s.label(x+366,251,str(groups['still',m]['count'])+' parcels',17,MUTED,end='end')
        for v,(field,unit,ticks) in enumerate([('meanC','Mean temperature   /   °C',(0,40,80)),
                                               ('contactS','Mean contact   /   s',(0,90,180))]):
            y=301+v*232
            s.label(x+21,y,unit,19,bold=True)
            l=x+99
            w=213
            for tick in ticks:
                xt=l+w*tick/ticks[-1]
                s.rule(xt,y+20,xt,y+163)
                s.label(xt,y+188,tick,15,MUTED,end='middle')
            for i,(key,tag,col) in enumerate(zip(MAIN,LABELS,COLORS)):
                dy=y+36+i*37
                n=groups[key,m][field]
                s.label(x+21,dy+6,tag,16,col)
                s.rule(l,dy,l+n/ticks[-1]*w,dy,col,6)
                s.label(x+364,dy+6,f'{n:.1f}',17,col,end='end',bold=True)
    s.label(54,790,'The two pepper colours share one formulation. Temperatures use remaining mass. Contact uses equal weights within a group.',17,MUTED)
    s.label(54,814,'Group placement and thickness also vary. The differences cannot be attributed to composition alone.',17,MUTED)
    s.save(out,'materials')


def sensitivity_chart(out,data):
    s=Plate('03','Turn counts were sensitive to the time step',
            'One perturbation at a time around the combined treatment. Values are endpoints after 180 seconds with food present.')
    rows=[('toss','Both · reference'),('fine','Finer shell'),('depth','Twice the depth cells'),('time','Half time steps'),
          ('friction','More friction'),('dry','No added oil')]
    cols=[('foodC','Mean °C',2,5),('lostG','Loss g',2,1.5),('onS','Contact s',2,8),
          ('turns','Turns',0,100),('denatured','Protein %',2,20)]
    s.box(54,201,1212,498)
    for j,(_,name,_,_) in enumerate(cols):
        s.label(400+185*j,245,name,19,MUTED,end='middle',bold=True)
    s.label(78,245,'Treatment',19,MUTED,bold=True)
    for i,(run,title) in enumerate(rows):
        y=286+i*72
        s.rule(76,y-25,1244,y-25)
        s.label(78,y+12,title,20,GREEN if not i else TEXT,bold=not i)
        for j,(key,name,digits,span) in enumerate(cols):
            center=400+j*185
            factor=100 if key=='denatured' else 1
            value=data[run][key]*factor
            ref=data['toss'][key]*factor
            delta=value-ref
            require(abs(delta)<=span,'sensitivity chart scale')
            s.label(center,y+6,f'{value:.{digits}f}',23,GREEN if not i else TEXT,end='middle',bold=True)
            if i:
                s.rule(center-72,y+27,center+72,y+27,GRID,3)
                s.rule(center,y+20,center,y+34,MUTED,1.2)
                end=center+72*delta/span
                s.rule(center,y+27,end,y+27,GOLD if i==3 else GREEN,5)
    s.label(54,741,'Bars show change from the reference. Full scales from zero are ±5 °C, ±1.5 g, ±8 s, ±100 turns and ±20 percentage points.',17,MUTED)
    s.label(54,775,'Protein is the fraction denatured, weighted by protein mass. The orange row halves each motion and thermal step.',17,MUTED)
    s.label(54,807,'Small changes in the mean temperature can coexist with substantial differences in discrete turnover and transformation.',17,TEXT)
    s.save(out,'sensitivity')


def fields_chart(out,folder):
    s=Plate('04','The heat source changed where the steel ran hot',
            'Two empty curved vessels, each with 99 kJ supplied in the first 60 seconds. Each annulus has 24 recorded sectors.')
    grid=np.array([[36,41,79],[45,86,137],[52,154,160],[196,194,100],[253,155,80],[246,80,55]],float)
    def shade(t):
        w=np.clip(t/300,0,1)*(len(grid)-1)
        i=min(len(grid)-2,int(w))
        v=grid[i]+(grid[i+1]-grid[i])*(w-i)
        return '#'+''.join(f'{round(z):02x}' for z in v)
    for j,(name,title) in enumerate([('still','Annular power'),('centre','Central power')]):
        x=54+j*618
        s.box(x,201,594,523)
        s.label(x+32,251,title,30,serif=True)
        fields=np.memmap(folder/(name+'.f32'),dtype='<f4',mode='r').reshape(-1,91*20+12*24*2)
        t=fields[60*RATE,91*20::2].reshape(12,24)
        require((np.ptp(t,axis=1)<1e-4).all(),'empty heating symmetry')
        for k in range(11,-1,-1):
            radius=(k+1)*15
            s.dot(x+297,470,radius,shade(float(t[k,0])))
        s.label(x+566,250,f'Peak   {t.max():.1f} °C',19,GOLD,end='end',bold=True)
        s.label(x+297,693,f'Inner ring  {t[0,0]:.1f} °C      •      Outer ring  {t[-1,0]:.1f} °C',19,TEXT,end='middle')
    s.label(54,772,'Steel temperature   /   °C',19,bold=True)
    for i in range(300):
        s.box(416+i*2.8,756,4.2 if i<299 else 2.8,17,shade(i+.5),0)
    for tick in range(0,301,50):
        s.label(416+tick*2.8,800,tick,16,MUTED,end='middle')
    s.label(54,804,'Equal horizontal scale. Twelve radial cells.',16,MUTED)
    s.save(out,'steel')


def flight_chart(out,series):
    s=Plate('05','A short loss of support, recorded at 60 Hz',
            'The combined treatment over one six-second cycle, starting three seconds after insertion. Time here is the solver clock.')
    run=series['toss']
    interval=slice(RATE*93,RATE*99+1)
    entries=[('contact','On steel',COLORS[1]),('carried','Blade-supported',GREEN),('air','Airborne',COLORS[2])]
    s.box(54,218,1212,469)
    for j,(_,name,c) in enumerate(entries):
        x=93+j*239
        s.rule(x,258,x+25,258,c,4)
        s.label(x+38,265,name,19,c,bold=True)
    s.label(1227,265,'Share of all parcels',18,MUTED,end='end')
    l,w=147,1056
    for pct in (0,15,30,45,60,75):
        y=615-4*pct
        s.rule(l,y,l+w,y)
        s.label(l-20,y+6,f'{pct}%',17,MUTED,end='end')
    for second in range(93,100):
        x=l+w*(second-93)/6
        s.rule(x,315,x,615)
        s.label(x,655,f'{second} s',17,MUTED,end='middle')
    for field,_,color in entries:
        values=run[field][interval]
        require(max(values) <= .75,'flight plot scale')
        s.line(np.linspace(l,l+w,len(values)),615-400*values,color,3)
    s.label(54,738,'The categories omit indirectly supported pieces. A stack touching a grounded piece can be clear of steel without being airborne.',17,MUTED)
    s.label(54,777,'The blade sweeps from 93 to 94.25 s. Vessel motion begins at 96 s. Time integrals use the finer mechanical step.',17,TEXT)
    s.save(out,'flight')


def oil_tail(raw, nr, ns):
    # Fixed-cell Nyquist amplitude with an intercept and first-order drift removed.
    # 61 points include both endpoints of the final, mechanically quiet second.
    d = raw[-RATE-1:,20*91+1::2].astype('d')
    require(d.shape == (RATE+1,nr*ns), 'oil tail shape')
    q = 1.-2.*(np.arange(RATE+1)%2)
    q -= q.mean()   # also orthogonal to the centred time column by symmetry
    alternation = 2*np.abs((q[:,None]*(d-d[0])).sum(axis=0)/(q*q).sum())
    index = int(np.argmax(alternation))
    return d,dict(tailPeakMm=d.max(),tailPeakJumpMm=peak(np.diff(d,axis=0)),
                  tailAltMm=alternation[index],ring=index//ns,sector=index%ns)


def traces(folder, label, audits):
    rows, values = [], []
    for run in RUNS:
        nr,ns = (18,32) if run=='fine' else (12,24)
        raw = np.memmap(folder/(run+'.f32'),mode='r',dtype='<f4').reshape(-1,20*91+2*nr*ns)
        d, diag = oil_tail(raw,nr,ns)
        rec = next(a for a in audits if a['run']==run)
        if label=='pilot':
            # A single pass through the pilot binary recovers the full-run peak.
            max_mm = float(raw[:,20*91+1::2].max())
        else:
            max_mm = rec['peakOilMm']
            rec.update(diag)
        rows.append(dict(dataset=label,run=run,peakOilMm=max_mm,**diag))
        cell = ns*diag['ring']+diag['sector']
        for i, depth in enumerate(d[:,cell]):
            values.append(dict(dataset=label,run=run,t=(len(raw)-RATE-1+i)/RATE,ring=cell//ns,
                               sector=cell%ns,cellDepthMm=depth,deepestCellMm=d[i].max()))
    return rows,values


def coating_diagnostic(out, folder, pilot, audits):
    now, series = traces(folder,'definitive' if pilot else 'recording',audits)
    base = next(r for r in now if r['run']=='toss')
    fine = next(r for r in now if r['run']=='fine')
    notes = f"""
## Stability of the coating

The maximum depth anywhere in the combined recording was {base['peakOilMm']:.4f} mm. In the final second its largest fixed-cell jump was {base['tailPeakJumpMm']:.4g} mm. The largest fitted even/odd depth separation was {base['tailAltMm']:.4g} mm for the reference grid and {fine['tailAltMm']:.4g} mm for the finer shell.

[Oil diagnostics](oil-diagnostics.csv) give the full-recording maximum, last-second maximum, largest absolute adjacent-sample change across fixed cells and the strongest alternating signal in any fixed cell. For each cell fit depth as an intercept plus a linear drift plus an alternating ±1 term over 61 samples including both endpoints of the last second. The diagnostic is twice the absolute alternating coefficient in mm. [Fixed-cell records](oil-tail.csv) follow the cell with the largest alternating signal in each run, with zero-based ring and sector. The deepest cell in the vessel can change between samples.

These are export-rate checks. In particular, the 120 Hz thermal trial saves only every second update. Its 60 Hz recording cannot exclude a two-step oscillation in the unsaved samples. No oscillation diagnostic establishes accurate oil rheology or grid convergence.
"""
    if pilot:
        prev, trace = traces(pilot,'pilot',audits)
        s = Plate('06','An unstable pool survived the balance checks',
                  'A fixed cell alternated between deep and shallow oil in the pilot. The vessel was at rest during this interval.')
        series.extend(trace)
        now.extend(prev)
        pairs=[]
        for i, (name, tag) in enumerate([('toss','12 × 24 shell'),('fine','18 × 32 shell')]):
            l=54+618*i
            s.box(l,207,594,491)
            cell=next(r for r in prev if r['run']==name)
            r=cell['ring']
            a=cell['sector']
            step=3 if i else 2
            s.label(l+28,251,tag,25,serif=True)
            s.label(l+559,251,f'Ring {r}, sector {a}',17,MUTED,end='end')
            x0=l+65
            width=481
            for j in range(5):
                y=591-j*67
                s.rule(x0,y,x0+width,y)
                s.label(x0-14,y+5,j*step,16,MUTED,end='end')
            for j in range(5):
                xt=x0+width*j/4
                s.label(xt,624,f'{269+j*.25:.2f}',16,MUTED,end='middle')
            for dataset,run_dir,color in [('pilot',pilot,GOLD),('definitive',folder,GREEN)]:
                ns=32 if i else 24
                nr=18 if i else 12
                raw=np.memmap(run_dir/(name+'.f32'),mode='r',dtype='<f4').reshape(-1,20*91+2*nr*ns)
                d=raw[-61:,20*91+2*(r*ns+a)+1].astype('d')
                require(d.max()<=4*step,'coating trace outside scale')
                s.line(np.linspace(x0,x0+width,61),591-67*d/step,color,2.4 if dataset=='pilot' else 4)
                pairs.extend(dict(run=name,dataset=dataset,ring=r,sector=a,t=269+t/RATE,depthMm=depth)
                             for t,depth in enumerate(d))
            s.label(l+28,294,'Oil depth    /    mm',17,MUTED)
            s.label(l+305,668,'Simulation time    /    s',17,MUTED,end='middle')
        s.rule(72,741,98,741,GOLD,4)
        s.label(112,747,'Diagnostic pilot',19,GOLD,bold=True)
        s.rule(315,741,341,741,GREEN,4)
        s.label(355,747,'With head-exchange limit',19,GREEN,bold=True)
        s.label(54,792,'Each pair tracks the same cell, selected by the strongest alternating signal in that grid’s pilot. Vertical scales differ.',17,MUTED)
        s.save(out,'coating')
        table(out/'coating-figure.csv',pairs)
        pa = next(r for r in prev if r['run']=='toss')
        pf = next(r for r in prev if r['run']=='fine')
        changed=[]
        for trial in RUNS:
            old = columns(pilot/(trial+'.csv'))
            new = columns(folder/(trial+'.csv'))
            require(np.array_equal(old['t'],new['t']),'paired time grids')
            require(sha(pilot/(trial+'-actions.csv'))==sha(folder/(trial+'-actions.csv')), 'paired action files')
            changed.append(dict(run=trial,**{k:new[k][-1]-old[k][-1] for k in
                              ('foodC','peakC','lostG','onS','airS','travel','contactJ','turns','brown','denatured')}))
        table(out/'changed-flux.csv',changed)
        d = next(r for r in changed if r['run']=='toss')
        notes+=f"""
### Diagnostic pilot and definitive calculation

The original flux rule gave alternating separations of {pa['tailAltMm']:.3f} mm and {pf['tailAltMm']:.3f} mm on the two grids despite passing global inventory checks. The definitive run caps head exchange across each edge. The treatment comparisons in this report use the revised calculation. Treat its rule as a numerical stabilisation, with no claim of experimental calibration. [These plotted values](coating-figure.csv) compare identical cells within each grid using the worst original location, even if the maximum in the revised run is elsewhere. The image uses independent vertical scales. See [pilot input digests](pilot-inputs.sha256).

[Paired endpoint differences](changed-flux.csv) subtract the diagnostic pilot from the definitive run. Both use byte-identical action files for each paired trial. For the combined treatment the changes were {d['foodC']:+.3f} °C in mean food temperature, {d['lostG']:+.3f} g in net loss, {d['onS']:+.3f} s in mean contact and {d['turns']:+.0f} turns.

![Fixed-cell comparison](coating.svg)
"""
    table(out/'oil-diagnostics.csv',now)
    table(out/'oil-tail.csv',series)
    return notes


def report(out,summary,audits,series,materials,extra,paired,replay):
    errors=lambda k:max(r[k] for r in audits if k in r)
    entries=sum(r['states'] for r in audits)
    t=summary['toss']
    b=summary['stir']
    h=summary['time']
    separation=b['foodC']-t['foodC']
    shift=h['foodC']-t['foodC']
    groups={(r['run'],r['material']):r for r in materials}
    mode = ''
    flags = ''
    if paired:
        mode = '**Definitive film recordings.** All reported outcomes use the revised head-exchange limit. The earlier, unstable pilot is retained solely for the diagnostic comparison in the coating section.'
        flags += ' --pilot "/path/to/pilot-states"'
    if replay:
        mode += ' All 48 recording files had the same SHA-256 digests as their independent replay copies.'
        flags += ' --replay "/path/to/replay"'
    document=f"""# Breath of the Wok · Audit and results

{mode.strip()}

These are deterministic virtual experiments. They do not establish food safety, suitability for consumption or predictive accuracy.

## What changed?

All four treatments received the same 91 parcels at 90 s, after 86 s of empty preheating and 4 s with oil. The reference load had 38 beef, 36 pepper and 17 onion pieces. A mechanical cycle lasts 6 s. **Blade** uses a repeated sweep, **Toss** moves the vessel, and **Both** alternates the two. **Rest** means no prescribed motion. Gravity and contacts can still move the load.

| Treatment | Mass-weighted temperature °C | Net loss g | Contact s | Airborne s | Travel m | Contact heat kJ | Turns |
|---|---:|---:|---:|---:|---:|---:|---:|
"""
    for key,tag in zip(MAIN,LABELS):
        r=summary[key]
        document+=f"| {tag} | {r['foodC']:.2f} | {r['lostG']:.2f} | {r['onS']:.2f} | {r['airS']:.2f} | {r['travel']/1000:.2f} | {r['contactJ']/1000:.2f} | {int(r['turns'])} |\n"
    document+=f"""
![Matched histories](motion.svg)

At rest the average beef piece spent {groups['still','Beef']['contactS']:.2f} s touching steel. The corresponding pepper average was {groups['still','Pepper']['contactS']:.2f} s. Under the combined treatment these became {groups['toss','Beef']['contactS']:.2f} and {groups['toss','Pepper']['contactS']:.2f} s. This is a property of one seeded arrangement, the assigned sizes and the mechanical approximation. It does not isolate a biochemical difference.

![Material comparisons](materials.svg)

The combined run reached {t['peakFractionAir']*100:.1f}% airborne at a recorded instant. Over 180 s the mean piece spent {t['airS']:.2f} s airborne, {t['onS']:.2f} s on steel, {t['carriedS']:.2f} s on the blade and {t['indirectS']:.2f} s indirectly supported. These times come from the mechanical substeps. The larger peak fraction does not imply prolonged flight. The model's whole-load browning index reached only {t['peakBrown']:.3g}. It supplies no evidence of wok hei.

![Support classes during the first blade and toss cycle](flight.svg)

## Sensitivity and controls

Halving thermal and motion steps changed the combined mean by {shift:+.2f} °C. Compare this with the {separation:.2f} °C separation between blade alone and both at the original step. The finer step produced {h['turns']:.0f} turns versus {t['turns']:.0f} and {h['denatured']*100:.2f}% protein transformation versus {t['denatured']*100:.2f}%. Close energy balance does not establish a resolved mechanical history. These single perturbations provide no confidence interval or proof of convergence.

![Sensitivity of the combined run](sensitivity.svg)

The flat controls use the same horizontal radius and absorbed power. Their shell area and steel mass differ from those of the curved vessel, so geometry, thermal capacity and oil pooling change together. The uncoated run removes the oil and its enthalpy. The comparison at 60 s varies only the heater distribution. The centre-heated trial stops before loading.

![Steel maps at one minute](steel.svg)

{extra}
## Independent checks

The Python audit read {entries:,} CSV observations and their corresponding binary states. It verified each prescribed action, the 60 Hz clocks, matched initial cuts, legal class flags and field bounds, as well as the separately recorded parcel histories at one-second intervals. The raw binary fields use Float32. All ledger calculations use double precision.

| Largest absolute difference over all runs | Value |
|---|---:|
| Mass including coating and net loss | {errors('peakMassErrorG'):.4g} g |
| Combined heat ledger | {errors('peakEnergyErrorJ'):.4g} J |
| Steel and oil ledger | {errors('peakShellErrorJ'):.4g} J |
| Food ledger | {errors('peakFoodErrorJ'):.4g} J |
| Parcel heat sum vs. integrated contact transfer | {errors('idErr_contactJ'):.4g} J |
| Steel plus oil enthalpy recomputed from rounded fields | {errors('f32Err_shellJ'):.4g} J |
| Mass-weighted food temperature from rounded fields | {errors('f32Err_foodC'):.4g} °C |
| Oil inventory from rounded fields | {errors('f32Err_oilG'):.4g} g |

The check separately closes the shell and food accounts. The shell receives initial enthalpy, 22 °C coating enthalpy, absorbed energy and signed room heat, and transfers contact heat to food. Food receives its entry enthalpy, contact heat, signed air heat and conversion heat, then loses exported vapour and gas enthalpy. The audit independently integrates the power schedule and recomputes the steel and oil inventory from the radial geometry and temperature fields. It uses the recorded food enthalpy because depthwise constituent inventories are absent from the film stream. No mechanical work is included in this thermal account. These checks can catch export or accounting errors but cannot validate the underlying constitutive physics.

### Reproduction

From the research checkout with Python 3.10+ and NumPy, replace the example paths with the recording and replay folders as applicable. Use a new empty results directory. Inputs are read only.

```sh
python3 wok/analyse.py "/path/to/states" "/path/to/analysis"{flags}
```

* [Endpoints](endpoints.csv) covers 11 loaded runs at 270 s. [Time histories](per-second.csv) includes empty heating. Pre-insertion food columns are zero sentinels. Distance is in mm unless a column explicitly specifies metres. Contact and airborne times are means per piece. Contact area uses the circular numerical footprints. Net loss includes any gas export and subtracts condensation.
* [Per-material endpoints](materials.csv) combines both pepper colours. Mean temperature and water fraction use current mass. Mean parcel denaturation uses equal piece weights, whereas the whole-load denaturation in the main output uses protein mass. Minima and maxima refer to piece means.
* [Perturbations](delta-from-combined.csv) subtract the combined endpoint in the indicated units. In the filenames, `only` is vessel motion alone and `toss` combines both actions. `plane` and `flat` are stationary and combined flat controls. `dry` omits oil. `friction` uses 0.40 instead of 0.25. `fine` uses 18 × 32 shell cells instead of 12 × 24. `depth` uses 12 cells per piece instead of six. `time` uses 120 Hz thermal and 600 Hz mechanical stepping instead of 60 and 300 Hz.
* [Audit maxima](run-audit.csv) distinguishes ledger residuals from Float32 reconstruction differences. Blank fields indicate no food. The largest recorded shell conduction step ratio was {errors('peakFourier'):.4f}. The maximum solver overlap diagnostic was {100*errors('peakOverlap'):.2f}%. The combined coating calculation invoked flux limits {int(totals(audits,'toss','filmLimits')):,} times. This is a count of limited edge updates and does not measure experimental film accuracy.
* [Input checksums](inputs.sha256) refer to the recording directory. [Result checksums](SHA256SUMS) refer to this directory. Last digits and file hashes may vary with floating-point libraries. The charts are scalable vector graphics with no external resources.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from ChatGPT and OpenAI Codex.
"""
    (out/'README.md').write_text(document,encoding='utf-8')


def film_evidence(out,folder,x):
    # No editorial interpolation in these tables. Indices are measured in the source recording.
    selections = [
        ('first sweep',93.02,94.23), ('first burst',95.97,97.12),
        ('flight',102.32,102.94), ('landing',108.42,109.20),
        ('scrape',165.24,166.15), ('withdrawal',190.16,190.34), ('arc',222.29,222.97)]
    samples=[]
    for title,a,b in selections:
        for idx in np.flatnonzero((x['t'] >= a)&(x['t'] <= b)):
            direct,air,held = [int(round(91*x[k][idx])) for k in ['contact','air','carried']]
            samples.append(dict(sequence=title,tick=idx,t=x['t'][idx],blade=int(x['blade'][idx]),
                                onSteel=direct,carried=held,airborne=air,indirect=91-direct-held-air,
                                gapMm=x['gapMm'][idx],areaCm2=x['areaCm2'][idx],turns=int(x['turns'][idx])))
    tab = [r for r in samples if r['sequence']=='withdrawal']
    at = next(j for j,r in enumerate(tab) if r['blade']==0)
    peak_arc = max((r for r in samples if r['sequence']=='arc'),key=lambda r:r['airborne'])
    table(out/'motion-evidence.csv',samples)
    timeline=np.loadtxt(folder/'toss-parcels.csv',skiprows=1,delimiter=',').reshape(-1,91,11)
    low,high=np.argmin(timeline[-1,:,10]),np.argmax(timeline[-1,:,10])
    traces=[]
    plate=Plate('07','Two pieces, two contact histories',
                'Selected by their final temperatures among all 91 pieces. Both started at 8 °C in the combined run.')
    for k,(label,col,scale,unit) in enumerate([('Mean within each piece',10,100,'°C'),('Cumulative time on steel',3,180,'s')]):
        left=54+618*k
        plate.box(left,302,594,393)
        plate.label(left+26,347,label+'   /   '+unit,22,TEXT,bold=True)
        x0=left+72
        for j in range(5):
            y=619-58*j
            plate.rule(x0,y,x0+473,y)
            plate.label(x0-16,y+6,f'{j*scale/4:g}',17,MUTED,end='end')
        for sec in (0,45,90,135,180):
            pos=x0+473*sec/180
            plate.label(pos,657,str(sec),17,MUTED,end='middle')
        for item,color in zip((low,high),(GREEN,GOLD)):
            ys=timeline[:,item,col]
            require(ys.max()<=scale+1e-6,'history scale')
            line_y=619-232*ys/scale
            plate.line(np.linspace(x0,x0+473,len(line_y)),line_y,color,3.5)
            plate.dot(x0+473,line_y[-1],5,color)
    for j,(item,color) in enumerate(zip((low,high),(GREEN,GOLD))):
        end=timeline[-1,item]
        material=('Beef','Pepper','Pepper','Onion')[int(end[2])]
        left=64+j*618
        plate.rule(left,218,left+30,218,color,5)
        plate.label(left+46,225,f'{material}   /   ID {item}',22,color,bold=True)
        plate.label(left+46,267,f'{end[10]:.2f} °C after {end[3]:.3f} s of contact',21,TEXT)
        for row in timeline[:,item]:
            traces.append(dict(t=int(row[0]),loadedSeconds=int(row[0]-90),id=int(item),material=material,
                               meanC=row[10],onSteelS=row[3],airborneS=row[4],carriedS=row[5],
                               turns=int(row[6]),heatJ=row[7],travelMm=row[8],massG=row[9]))
    table(out/'trace-evidence.csv',traces)
    plate.label(660,735,'Elapsed seconds after loading',20,MUTED,end='middle')
    plate.label(54,793,'Endpoints are extremes. They describe a single numerical realisation. They are neither representative samples nor safety criteria.',17,MUTED)
    plate.save(out,'histories')
    return f"""
## Evidence for selected film sequences

The [motion samples](motion-evidence.csv) are original 60 Hz observations in seconds from the start of preheating. In the 222.29–222.97 s burst the largest recorded flight count was **{peak_arc['airborne']} of 91** at tick {peak_arc['tick']} ({peak_arc['t']:.6f} s). At that instant {peak_arc['onSteel']} pieces touched steel directly. The other {peak_arc['indirect']} were indirectly supported.

Withdrawal was instantaneous. At {tab[at-1]['t']:.6f} s the blade carried {tab[at-1]['carried']} pieces and the flight count was {tab[at-1]['airborne']}. At {tab[at]['t']:.6f} s the blade disappeared and {tab[at]['airborne']} were airborne. This is a support change at the end of a prescribed stroke. It should be distinguished from flight during vessel motion.

The [two plotted histories](trace-evidence.csv) select IDs {low} and {high} by their extreme mean temperatures at the last observation. Labels are zero-based. The graph clock starts at loading. The solver has no resolved heat exchange through neighbouring pieces. A parcel that spends almost no time on steel can remain cold even while touching other hot pieces. The contrast may therefore be overstated.

![The two endpoint extremes and their cumulative steel contact](histories.svg)
"""


def totals(rows, name, key):
    return next(r[key] for r in rows if r['run']==name)


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('states', type=Path)
    parser.add_argument('output', type=Path)
    parser.add_argument('--pilot', type=Path, help='diagnostic pilot recordings for comparison with the definitive states')
    parser.add_argument('--replay', type=Path, help='independent replay of the main states to verify')
    args=parser.parse_args()
    folder=args.states.resolve(strict=True)
    out=args.output.resolve()
    pilot=args.pilot.resolve(strict=True) if args.pilot else None
    replay=args.replay.resolve(strict=True) if args.replay else None
    inputs=[path for path in (folder,pilot,replay) if path]
    require(len(set(inputs))==len(inputs),'Use distinct input directories')
    if any(out==path or path in out.parents for path in inputs):
        parser.error('Use a results directory separate from the recording directory')
    files=sorted(name+suffix for name in RUNS for suffix in ('.csv','.f32','-actions.csv','-parcels.csv'))
    for path in inputs:
        require(all((path/name).is_file() and (path/name).stat().st_size>0 for name in files), 'Incomplete input set')
    out.mkdir(exist_ok=True,parents=True)
    if any(out.iterdir()):
        parser.error('Use an empty results directory')
    series,audits,materials=audit_all(folder)
    extra=coating_diagnostic(out,folder,pilot,audits)
    extra+=film_evidence(out,folder,series['toss'])
    summary=datasets(out,series,audits,materials)
    treatment_chart(out,series)
    material_chart(out,materials)
    sensitivity_chart(out,summary)
    fields_chart(out,folder)
    flight_chart(out,series)
    original={name:sha(folder/name) for name in files}
    if replay:
        for name in files:
            require(sha(replay/name)==original[name], 'replay mismatch '+name)
    report(out,summary,audits,series,materials,extra,pilot,replay)
    (out/'inputs.sha256').write_text(''.join(f'{digest}  {name}\n' for name,digest in original.items()), encoding='utf-8')
    if pilot:
        (out/'pilot-inputs.sha256').write_text(''.join(f'{sha(pilot/name)}  {name}\n' for name in files), encoding='utf-8')
    items=sorted(p for p in out.iterdir() if not p.name.startswith('.'))
    (out/'SHA256SUMS').write_text(''.join(f'{sha(p)}  {p.name}\n' for p in items), encoding='utf-8')
    print(f'PASS. {len(files)} input files, {sum(r["states"] for r in audits)} recorded states checked.')


if __name__=='__main__':
    main()
