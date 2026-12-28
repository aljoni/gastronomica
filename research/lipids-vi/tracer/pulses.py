"""Dimensionless periodic finite-volume tests. All lengths, speeds and diffusivities are controls."""
from pathlib import Path
from math import comb, exp, fsum, pi, sin
import sys, csv, json

def require(ok, reason):
    if not ok:
        raise ArithmeticError(reason)

def step(c, courant, scheme):
    if courant < 0:
        return step(c[::-1],-courant,scheme)[::-1]
    require(0<=courant<=1,'CFL')
    q=[courant*x for x in c]
    if scheme!='donor':
        for j,(x,y,z) in enumerate(zip(c[-1:]+c[:-1], c, c[1:]+c[:1])):
            a,b=y-x,z-y
            limited=min(a,b) if min(a,b)>0 else max(a,b) if max(a,b)<0 else 0
            slope=b if scheme=='unlimited' else limited
            q[j]+=.5*courant*(1-courant)*slope
    return [c[i]+(q[i-1]-q[i]) for i in range(len(c))]

def spread(c,mu):
    require(0<=mu<=.5,'diffusion CFL')
    return [v+mu*((c[i-1]-v)+(c[(i+1)%len(c)]-v)) for i,v in enumerate(c)]

def pulse(n,shift=0):
    return [float(n//4 <= (i-shift)%n < 3*n//8) for i in range(n)]

def sine(n,t,speed,d):
    a=.4*sin(pi/n)/(pi/n)*exp(-4*pi*pi*d*t)
    return [.5+a*sin(2*pi*((i+.5)/n-speed*t)) for i in range(n)]

def stats(v,exact):
    err=fsum(abs(x-y) for x,y in zip(v,exact))/len(v)
    false=fsum(x for x,y in zip(v,exact) if y==0)/len(v)
    return [err,false,abs(fsum(v)-fsum(exact))/len(v),min(v),max(v)]

def benchmarks(root):
    table=[]
    rejected=step(pulse(32),.5,'unlimited')
    require(min(rejected)<0 and max(rejected)>1,'missing unlimited failure')
    for n in [32,64,128,256]:
        for steps in sorted({n//2,128,*([32,64,256] if n==128 else [])}):
            dt=.25/steps
            courant=n*dt
            for scheme in ['donor','limited']:
                for problem,speed,d in [('pulse',1,0),('sine',1,0),('sine',1,1/2048),('sine',0,1/2048)]:
                    if d*n*n*dt>.5:continue
                    y=pulse(n) if problem=='pulse' else sine(n,0,speed,d)
                    for sign in ([1,-1] if problem=='pulse' else [1]):
                        for _ in range(steps):
                            if speed:
                                y=step(y,sign*speed*courant,scheme)
                            if d:
                                y=spread(y,d*n*n*dt)
                            require(min(y)>=-1e-14 and max(y)<=1+1e-14,'transport bounds')
                        ref=pulse(n,n//4 if sign==1 else 0) if problem=='pulse' else sine(n,.25,speed,d)
                        if problem=='pulse' and sign==1 and scheme=='donor':
                            # Independent push-forward of the finite binomial stencil.
                            z=[0.]*n
                            for k in range(steps+1):
                                p=comb(steps,k)*courant**k*(1-courant)**(steps-k)
                                for j in range(n//4,3*n//8):
                                    z[(j+k)%n]+=p
                            require(max(abs(a-b) for a,b in zip(z,y))<2e-14,'binomial')
                        t=stats(y,ref)
                        require(t[2]<1e-14,'pulse budget')
                        if courant==1 and problem=='pulse':require(t[0]==0,'exact translation')
                        table.append([problem if sign==1 else 'return',scheme,n,dt,courant*speed,d,*t])
    with (root/'pulse.csv').open('x',newline='') as f:
        out=csv.writer(f,lineterminator='\n')
        out.writerow(['field','scheme','n','dt','abs_C','D','L1','false_mass','budget','min','max'])
        out.writerows(table)
    return dict(count=len(table),low=min(rejected),high=max(rejected),max_budget=max(row[8] for row in table))

def orientation(root):
    with (root/'orientation.csv').open('x',newline='') as f:
        w=csv.writer(f,lineterminator='\n')
        w.writerow(['scheme','n','ux','uy','L1','false_mass','budget','min','max'])
        for method in ['donor','limited']:
            for n in (40,80,160):
                for vx,vy in ((5,0),(3,4),(4,3)):
                    y=[[a*b for a in pulse(n)] for b in pulse(n)]
                    for _ in range(n//2):
                        y=[step(row,vx/10,method) for row in y]
                        if vy:
                            y=list(map(list,zip(*(step(list(col),vy/10,method) for col in zip(*y)))))
                    actual=[x for row in y for x in row]
                    exact=[a*b for b in pulse(n,vy*n//20) for a in pulse(n,vx*n//20)]
                    t=stats(actual,exact)
                    require(t[2]<1e-14 and t[3]>=-1e-14 and t[4]<=1+1e-14,'2D')
                    w.writerow([method,n,vx/5,vy/5,*t])

def network():
    # Distinct impulse origins, conservative fractional split, two exact shift registers and a blind arm.
    delays=[2,5,3]
    fractions=[.75,.25,0.]
    sources={0:[1.,0.,0.],1:[0.,1.,0.],3:[0.,0.,1e-10]}
    stores=[[[0.]*3 for _ in range(d)] for d in delays]
    ledger=[]
    for frame in range(10):
        charge=sources.get(frame,[0.,0.,0.])
        arrival=[0.]*3
        for queue,weight in zip(stores,fractions):
            out=queue.pop(0)
            queue.append([w*weight for w in charge])
            for k,x in enumerate(out):
                arrival[k]+=x
        for k in range(3):
            exact=.75*sources.get(frame-2,[0.]*3)[k]+.25*sources.get(frame-5,[0.]*3)[k]
            require(exact==arrival[k],'split impulse')
            require(all(packet[k]==0 for packet in stores[-1]),'closed arm')
        ledger.append(arrival)
    require(ledger[5][0]==.25 and ledger[5][2]==.75e-10,'weak vs strong source')
    for k in range(3):
        require(fsum(v[k] for v in ledger)==fsum(v[k] for v in sources.values()),'label closure')
    return ledger

if __name__=='__main__':
    root=Path(sys.argv[1])
    summary=benchmarks(root)
    orientation(root)
    summary['network_arrivals']=network()
    with (root/'pulse-checks.json').open('x') as f:
        json.dump(summary,f,indent=2,sort_keys=True)
