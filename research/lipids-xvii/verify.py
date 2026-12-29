"""Independent reconstruction using only the standard library and printed SI records."""
from pathlib import Path
from math import exp, log, pi, sqrt, isclose, isfinite, fsum
import sys,csv
root=Path(sys.argv[1])
sys.path.insert(0,str(Path('../lipids-xvi/thermal').resolve()))
from slab import slab

def require(ok,why):
    if not ok:raise ValueError(why)

def near(a,b,eps=1e-11):
    require(abs(a-b)<eps,(a,b,eps))

def rows(path):
    with path.open() as src:
        yield from csv.DictReader(src)

def data(row):
    return [float(v) for v in row.values()]

# Independent integration of the viscosity moments, on a smooth manufactured gradient.
N=50000
weight=[50*2**((60-20*(i+.5)/N-50)/15) for i in range(N)]
centre=fsum(w*(i+.5)/N for i,w in enumerate(weight))/fsum(weight)
mob=fsum(w*((i+.5)/N-centre)**2 for i,w in enumerate(weight))/N
for name in ['slab','Sweep']:
    base=list(rows(Path(name+'.csv')))
    actual=list(rows(root/(name+'.csv')))
    require(len(base)==len(actual),'case count')
    for a,b in zip(base,actual):
        for k,v in a.items():
            if k=='profile':require(v==b[k],v)
            else:require(isclose(float(b[k]),float(v),rel_tol=2e-10,abs_tol=5e-11),(k,v,b[k]))
static=[]
for row in rows(root/'slab.csv'):
    gap,n,s,l,m,h=data(row)
    lid,bulk=slab(gap,.06,64)
    static.append((gap,n,s,l-lid,m-bulk,h/mob-1))
    if n==128 and s==6000:
        near(h/mob,1,3e-6)
        if gap==200: near(lid,l,.001);near(m,bulk,.05)
with (root/'comparison.csv').open('w') as f:
    w=csv.writer(f,lineterminator='\n')
    w.writerow(['um','n','steps','lid_bias_K','liquid_bias_K','manufactured_mobility_relative_bias'])
    w.writerows(static)
print('Continuum depth profile mobility',mob)
sweep=list(rows(root/'Sweep.csv'))
require(list(sweep[0].values())[1:]==list(sweep[1].values())[1:],'label dependence')
require(float(sweep[2]['stop_s'])<float(sweep[3]['stop_s'])<float(sweep[1]['stop_s']),'substitution')
for r in sweep:require(float(r['max_residual_J'])<1e-8,'budget')
# The middle point was known during design. Diagnostic omission only.
for name in ['Olive','Canola','Safflower']:
    v=Path('lab',name+'.dose').read_text().splitlines()[0].split()
    a,b,c=map(float,v[9:12])
    print(name,'relative error at 50 C omitting the measured middle knot',sqrt(a*c)/b-1)
for p in sorted(Path('lab').glob('*.dose')):
    lines=[x.split() for x in p.read_text().splitlines()]
    n=int(lines[0][2])
    stop,gap,V,T,R,C,a,b,c=map(float,lines[0][3:12])
    radial=iter(rows(root/p.stem/'slices.csv'))
    h=gap
    work=0
    last=0
    for i,row in enumerate(rows(root/p.stem/'balance.csv')):
        r={k:float(v) for k,v in row.items() if v}
        require(all(map(isfinite,r.values())),'finite')
        force,bath=map(float,next(z for z in lines[1:] if i<int(z[0]) or z is lines[-1])[1:])
        near(r['time_s'],i/20,5e-10)
        if i:work+=last*(h-r['gap_m'])
        last=force
        require(stop<=r['gap_m']<=h and min(r['inside_kg'],r['out_kg'])>=0,'geometry or inventory')
        h=r['gap_m']
        v=r['inside_kg']/900
        near(v+r['out_kg']/900,V,1e-12/900)
        near(pi*r['radius_m']**2*h,v,1e-15)
        near(r['work_J'],work)
        near(r['force_N']+r['rail_N'],force)
        near(r['rail_N'],force if h==stop else 0)
        near(r['residual_J'],0,1e-8)
        if not V:
            require('mean_C' not in r and r['base_J']==0,'dry state')
            continue
        temps=[];mus=[];press=[];q=[];loss=[]
        for j in range(n):
            k,l,z,t,mu,share,heat,radius,pr=data(next(radial))
            require(k==i and l==j and min(share,heat,pr)>=0,'index or sign')
            x=(j+.5)/n
            near(z,h*x);near(radius,r['radius_m']*x)
            near(pr,2*r['force_N']*h/v*(1-x*x),1e-9)
            near(mu,exp(log(a)+(t-35)/15*log(b/a)) if t<50 else exp(log(b)+(t-50)/15*log(c/b)))
            temps.append(t);mus.append(mu);q.append(share);loss.append(heat);press.append(pr)
        near(fsum(q),1);near(fsum(loss),1)
        near(fsum(temps)/n,r['mean_C'])
        near(1.8e6*(v*r['mean_C']-V*T)+C*(r['lid_C']-T)+r['out_J']-work-r['base_J'],0,1e-8)
        near((bath-temps[0])/(R+h/(.3*n)),r['base_Wm2'],1e-6)
        # Two-point Gaussian rule per layer integrates all three moments exactly.
        pts=[((l+.5+d/sqrt(12))/n,1/(2*n*mu)) for l,mu in enumerate(mus) for d in (-1,1)]
        I,J,H=(fsum(w*x**pwr for x,w in pts) for pwr in range(3))
        near(8*pi*r['force_N']*h**5*(H-J*J/I)/v**2,r['speed_ms'],1e-14)
    require(next(radial,None) is None and i==int(lines[-1][0]),'extent')
    print('PASS',p.stem,i+1)


contact=list(rows(root/'Contact.csv'))
base=list(rows(Path('Contact.csv')))
require(len(contact)==len(base)==270,'contact cases')
for a,b in zip(contact,base):
    for key,u in a.items():
        if key=='path':require(u==b[key],'wrong path')
        else:near(float(u),float(b[key]),1e-9)
print('PASS thermal path, carrier and phase accounting')
