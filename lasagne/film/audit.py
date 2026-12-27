"""Audit every caption input and GPU cell against the original CLI files.

Uses the standard library and never executes the renderer or the edit generator.
The flexible fields in this script are explicit so edits require a review.
"""
import csv, hashlib, math, os, re, struct
from pathlib import Path
from collections import defaultdict
if not __debug__: raise RuntimeError('Run Python with assertions enabled')
src=Path(os.environ['STATES'])
edit=Path(os.environ['EDIT'])
folder=edit.parent
digest=lambda f:hashlib.sha256(f.read_bytes()).hexdigest()
seen={}
for line in (folder/'inputs.sha256').read_text().splitlines():
    sha,name=line.split('  ')
    assert digest(src/name)==sha,name
    seen[name]=sha
assert set(seen)==set('config.txt pasta.csv cuts.csv white.csv ragu.csv cool.csv cells.csv'.split())

def rows(f):
    with f.open(encoding='utf-8') as fp:
        yield from csv.DictReader(fp)

def data(n):
    for r in rows(src/(n+'.csv')):
        for k,v in r.items():
            try:r[k]=float(v)
            except ValueError: continue
            assert math.isfinite(r[k])
        yield r

# Independent observation tables. Only continuous records permit intermediate
# values. Input changes, changes to the active law and cuts have left limits.
bulk={n:{int(q['t']):q for q in data(n)} for n in ('white','pasta','ragu')}
cols={}
for name in ('cells','cool'):
    cols[name]=defaultdict(list)
    for r in data(name):cols[name][int(r['t'])].append(r)
    assert sorted(cols[name])==list(range(0,2701,10))
    assert all(len(v)==62 for v in cols[name].values())
tools=list(data('cuts'))
assert len(tools)==6 and all(abs(s['lengthM']-.3)<=math.ulp(.3) for s in tools[:5])
assert abs(sum(s['kg'] for s in tools)-bulk['pasta'][2461]['kg'])<1e-12
def close(got,x,tag,tol=1e-10):
    assert math.isclose(float(got),x,abs_tol=tol,rel_tol=0),(tag,got,x)
def blend(a,b,t):
    return (1-t)*a+t*b
def avg(rr,k):return sum(r[k]*r['kg'] for r in rr)/sum(r['kg'] for r in rr)
def specific(c,kind):return [r for r in c if r['kind']==kind]
def pasta_g(c):return sum(r['kg']*r['water'] for r in specific(c,'pasta'))*1000
def half(c):return next(r for r in c if 2*r['hiMm']>c[-1]['hiMm'])['tempC']
clocks=list(rows(folder/'shots.csv'))
assert len(clocks)==72 and clocks[-1]['firstFrame']=='52800' and clocks[-1]['shot']=='credits'
clock_map={r['shot']:r for r in clocks}
assert len(clock_map)==len(clocks)
# Chart fields are read as doubles in the rendering client.
graphs={
 'onion':lambda x:tuple(bulk['ragu'][round(x)][k] for k in ('panC','tempC')),
 'dose':lambda x:tuple(bulk['white'][round(x)][k] for k in ('panC','tempC')),
 'reduce':lambda x:(1000*bulk['ragu'][round(60*x)]['kg'],bulk['ragu'][round(60*x)]['evapG']),
 'network':lambda x:tuple(100*bulk['white'][round(x)][k] for k in ('hydration','gel')),
 'knead':lambda x:tuple(100*bulk['pasta'][round(x)][k] for k in ('hydration','gluten')),
 'roll':lambda x:tuple(bulk['pasta'][2355+round(x)][k] for k in ('strain','stress')),
 'bakeControl':lambda x:tuple(half(cols[n][round(x*60)]) for n in ('cells','cool')),
 'uptake':lambda x:tuple(pasta_g(cols[n][round(x*60)]) for n in ('cells','cool'))}
assert set(graphs)=={r['graph'] for r in clocks if r['graph']}
npoints=0
for key,curve in graphs.items():
    with (folder/(key+'.csv')).open() as f:
        plot=csv.reader(f)
        header=next(plot)
        z=-math.inf
        for row in plot:
            x,u,v=map(float,row)
            assert x>z and float(header[3])<=min(u,v)<=max(u,v)<=float(header[4])
            z=x
            for got,expected in zip((u,v),curve(x)):close(got,expected,(key,x))
            npoints+=1

# Validate 12 packed binary32 fields in every GPU observation, including
# numeric cell extents. 2^-24 is the round-to-nearest unit in binary32.
fields=['loMm','hiMm','layer','kind','tempC','water','fat','melt','gel','hydration','denatured','brown']
palette=['ragu','white','pasta','cheese']
packed=(folder/'cells.f32').read_bytes()
assert packed[:48]==bytes(48)
index=1
amounts={
 'vegetables':('tempC',1,' °C',1),'soft':('softening',100,'%',1),
 'mince':('kg',1000,' g',1),'press':('particleMm',1,' mm',2),
 'protein':('denatured',100,'%',1),'tomato':('tempC',1,' °C',1),
 'recover':('tempC',1,' °C',1),'simmer':('evapG',1,' g lost',1),
 'solids':('solids',100,'%',1),'sauce':('kg',1000,' g',1),
 'butter':('tempC',1,' °C',1),'melt':('liquidFatKg',1000,' g',1),
 'flour':('kg',1000,' g',1),'roux':('dispersed',100,'%',1),
 'thin':('hydration',100,'%',1),'doseOne':('tempC',1,' °C',1),
 'doses':('water',100,'%',1),'gel':('gel',100,'%',1),
 'viscosity':('viscosity',1,'',2),'eggWell':('kg',1000,' g',1),
 'mix':('water',100,'%',1),'kneading':('gluten',100,'%',1),
 'hydration':('hydration',100,'%',1),'rest':('tempC',1,' °C',1),
 'rollFirst':('thicknessMm',1,' mm',2),'stretch':('lengthMm',1,' mm',2),
 'passes':('strain',1,'',2),'cut':('thicknessMm',1,' mm',2),
 'join':('kg',1000,' g',1),'sheets':('pastaG',1,' g',1),
 'assembled':('thicknessMm',1,' mm',2),'radiation':('dishC',1,' °C',1),
 'drying':('topWater',100,'%',1),'cheese':('melt',100,'%',1),
 'netEvap':('evapG',1,' g net loss',1),'hotBalance':('pastaG',1,' g',1),
 'reveal':('thicknessMm',1,' mm',2),'last':('pastaG',1,' g',1)}
counts=defaultdict(int)
shotNames=[]
volume=[]
take=None
for i,r in enumerate(rows(edit)):
    shot=r['shot']
    if shot!=take:
        take=shot
        shotNames.append(shot)
        block=clock_map[shot]
    assert int(r['frame'])==i and block['src']==r['src']
    assert block['firstFrame']==r['start'] and block['endExclusive']==r['end']
    start,stop=int(r['start']),int(r['end'])
    assert start<=i<stop and stop-start==int(float(block['seconds'])*60)
    t=float(r['tick'])
    close(t,blend(float(block['t0']),float(block['t1']),(i-start)/(stop-start-1)),i,5.01e-8)
    times=re.findall(r'[0-9]{2,3}:[0-9]{2}',r['label'])
    if times:
        assert len(times)==1 and times[0]==('%02d:%02d'%divmod(int(t+1e-6),60))
        counts['timecodes']+=1
    if i in (0,53999):assert float(r['expose'])==0
    if i>=52800:assert shot=='credits'
    name=block['src']
    rec={}
    if name in bulk:
        assert r['index']=='0' and r['count']=='1'
        before=bulk[name][int(t)]
        after=bulk[name][math.ceil(t)]
        roll=2355<=t<=2450 and name=='pasta'
        hold=before['inputKg']!=after['inputKg'] or (before['stage']!=after['stage'] and not roll)
        u=0 if hold else t-int(t)
        for k in before:
            if isinstance(before[k],float):rec[k]=blend(before[k],after[k],u)
        if roll:
            # Derive the expected shape directly from the prescribed log-ramp
            # and the first packed volume, independent of the edit interpolator.
            origin=bulk[name][2355]
            passNo,remainder=divmod(t-2355,12)
            strain=math.log(12/1.1)*(passNo+min(1,remainder/4))/8
            close(rec['strain'],strain,(shot,t))
            rec['thicknessMm']=12*math.exp(-strain)
            rec['lengthMm']=origin['lengthMm']*math.exp(strain)
            volume.append(float(r['thicknessMm'])*float(r['lengthMm'])*float(r['widthMm']))
        for k in 'tempC water fat gel hydration denatured brown kg particleMm viscosity dispersed panC widthMm lengthMm thicknessMm gluten'.split():
            close(r[k],rec[k],(i,k))
        rec['solids']=1.-rec['water']
        counts['bulk']+=1
    else:
        assert int(r['index'])==index and int(r['count'])==62
        lower,delta=divmod(t,10)
        a=cols[name][round(10*lower)]
        b=cols[name][min(2700,round(10*lower)+10)]
        col=[]
        for left,right in zip(a,b):
            state={'kg':blend(left['kg'],right['kg'],delta*.1)}
            cell=struct.unpack_from('<12f',packed,index*48)
            index+=1
            for key,got in zip(fields,cell):
                if key=='kind':
                    x=palette.index(left[key]);state[key]=left[key]
                else:
                    x=blend(left[key],right[key],delta*.1)
                    state[key]=x
                assert math.isclose(got,x,rel_tol=2**-24+1e-14,abs_tol=1e-16),(i,index,key,got,x)
            col.append(state)
        rec=dict(pastaG=pasta_g(col),thicknessMm=col[-1]['hiMm'],topWater=col[-1]['water'],
            kg=sum(v['kg'] for v in col),melt=avg(specific(col,'cheese'),'melt'),
            dishC=blend(a[0]['dishC'],b[0]['dishC'],delta*.1),
            evapG=blend(a[0]['evapG'],b[0]['evapG'],delta*.1))
        close(r['level'],rec['thicknessMm'],i)
        close(r['kg'],rec['kg'],i)
        if shot in ('inner','sliceHot','coolTrial'):
            assert r['right']==f"Half depth   {half(col):.1f} °C    ·    Top   {col[-1]['tempC']:.1f} °C"
            counts['temperature pairs']+=1
        counts['stack']+=1
    if shot in amounts:
        k,m,suffix,dp=amounts[shot]
        assert r['value'].endswith(suffix)
        val=r['value'][:-len(suffix)] if suffix else r['value']
        close(val,rec[k]*m,(i,k),.500000001*10**(-dp))
        counts['readouts']+=1
    if shot=='outcome' and i==start:
        start_g,end_g,cold,hot=(pasta_g(cols[name][t]) for name,t in [('cells',0),('cells',1800),('cool',2700),('cells',2700)])
        assert all(f'{x:.1f} g' in r['value'] for x in (start_g,end_g))
        assert f'{hot-end_g:.1f} g' in r['left'] and f'{cold:.1f} g' in r['right']
    if i==50279:
        poster=next(rows(folder/'thumbnail.csv'))
        assert poster['tick']=='2700.0' and poster['index']==r['index'] and poster['count']==r['count']
assert index*48==len(packed)
assert i==53999 and [r['shot'] for r in clocks]==shotNames
drift=max(abs(v/volume[0]-1) for v in volume)
assert drift<1e-13
print('Edit SHA-256',digest(edit))
print(i+1,'frames,',len(shotNames),'shots,',len(graphs),'graphs,',npoints,'pairs of plotted values')
print(index-1,'section cells,',(index-1)*12,'binary32 fields')
for k,n in sorted(counts.items()):print(k,n)
print('Maximum packed volume drift at display times',drift)
print('PASS')
