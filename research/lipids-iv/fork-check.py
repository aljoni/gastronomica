"""Continuous modal reference. The algorithm under test is Euler on the network."""
from pathlib import Path
import math,csv,json,sys
p=Path(sys.argv[1])
def exact(x,y,z,q,duration):
    # symmetric coordinate u, central z and antisymmetric d
    u,d=(x+y)/2,(x-y)/2
    gap=math.sqrt((3+q)**2-4*q)
    a,b=(-(3+q)+gap)/2, (-(3+q)-gap)/2
    A=(z-u-b*u)/gap
    g=A*math.exp(.1*a*duration)
    h=(u-A)*math.exp(.1*b*duration)
    asym=d*math.exp(-.1*duration)
    return (g+h+asym,g+h-asym,(1+a)*g+(1+b)*h)
errors={}; endpoints={}; maxerr=0
with (p/'fork.csv').open() as f:
    for r in csv.DictReader(f):
        k=r.pop('mode')
        d,t,x,y,z,m,tag,back,heat,w,loss=map(float,r.values())
        mass=.8 if k=='one' else .84
        maxerr=max(maxerr,abs(x+y+z+m-mass))
        assert min(x,y,z,m,tag,back,loss)>=0 and tag<=m+1e-12 and abs(heat)<1e-8 and abs(w)<1e-13
        if k!='one':
            v=(.80,.04,0)
            for start,end,q in ([(0,10,1),(10,40,0),(40,80,1)] if k=='recover' else [(0,80,dict(open=1,shut=0,partial=.05)[k])]):
                if t>start:v=exact(*v,q,min(t,end)-start)
            e=max(abs(r-s) for r,s in zip(v,(x,y,z)))
            tab=errors.setdefault(k,{})
            tab[d]=max(tab.get(d,0),e)
        if t in [10,40,80] and d==.0625:
            endpoints.setdefault(k,{})[int(t)]=dict(catch_kg=m,sourceA_kg=tag,back_to_B_kg=back,stored_kg=z)
for tab in errors.values():
    z=list(tab.values())
    assert len(z)==5 and all(1.9<x/y<2.6 for x,y in zip(z,z[1:])),z
assert maxerr<1e-12 and endpoints['shut'][80]['catch_kg']==0
assert endpoints['recover'][40]['catch_kg']==endpoints['recover'][10]['catch_kg']<endpoints['recover'][80]['catch_kg']
assert endpoints['open'][80]['sourceA_kg']<endpoints['one'][80]['sourceA_kg']
with (p/'fork.json').open('x') as f:
    json.dump(dict(max_mass_error_kg=maxerr,max_error_by_step_kg=errors,comparisons=endpoints),f,indent=2,allow_nan=False)
