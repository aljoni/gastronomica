"""Independent strain solve and conditional inverse problem. Synthetic SI sensor inputs only."""
from pathlib import Path
import sys, json, math, random

if not __debug__: raise SystemExit('Assertions required')
root=Path(sys.argv[1])
def records(case):
    return list(map(json.loads,(root/case/'frames.jsonl').read_bytes().splitlines()))
n=32
A,H=1.e-4,.004
dx,dt=H/n,.25
def unit_stress(e):
    return ((1-e)**-8-1/(1-e))/7
def Rk(e):
    return dx*(1-e)/(2*A)*(1-e/.941)**-18.72

def forward(params):
    # Eliminate the receiver exactly, then linearise fluid balances in strain.
    # The resulting off-diagonal entries generally differ across a shared face.
    E,k,C,G,R=params
    wet=[0.]*n
    pr=col=0.
    for step in range(1,1441):
        t=step*dt
        L=375*min(t,20)-230*max(0,min(t-160,20))
        out=G*(.1 if t>60 else 1.)
        prev=wet.copy()
        r=[Rk(x)/k for x in prev]
        a=C+out*dt
        g=[0.]+[1/(x+y) for x,y in zip(r,r[1:])]+[1/(R+r[-1]+dt/a)]
        V=A*dx/dt
        for it in range(15):
            s=[E*unit_stress(x) for x in wet]
            q=[0.]+[g[i]*(s[i]-s[i-1]) for i in range(1,n)]+[g[-1]*(L-s[-1]-C*pr/a)]
            y=[q[i+1]-q[i]-V*(wet[i]-prev[i]) for i in range(n)]
            if max(map(abs,y))<V*1.e-14: break
            K=[E/7*(8*(1-x)**-9-(1-x)**-2) for x in wet]
            d=[V+(g[i]+g[i+1])*K[i] for i in range(n)]
            for i in range(1,n):
                f=g[i]*K[i-1]/d[i-1]
                d[i]-=f*g[i]*K[i]
                y[i]+=f*y[i-1]
            for i in reversed(range(n)):
                if i<n-1:y[i]+=g[i+1]*K[i+1]*y[i+1]
                y[i]/=d[i]
                wet[i]+=y[i]
                if not 0<=wet[i]<.941: raise ArithmeticError('inadmissible trial strain')
        else: raise ArithmeticError('strain solve failed')
        pr=(C*pr+dt*q[-1])/a
        col+=dt*out*pr
        if step%20==0:
            yield dict(t=t,bath=col,pw=pr,u=sum(wet)*dx,e=wet.copy())

def slope(XY):
    return sum(x*y for x,y in XY)/sum(x*x for x,y in XY)
def fit(training,noise=None):
    # No derived resistance, elastic, stored, or k fields from the forward solver.
    # Known exact geometry, beta, exponent and virgin porosity. Independent Gaussian
    # perturbations in SI for a precision stress test. Only the loading segment.
    def read(x,sigma):
        return x if noise is None else x+noise.gauss(0,sigma)
    stress,internal,chamber,exitflow,entrance=[],[],[],[],[]
    for row in training:
        pw=read(row['pw'],10)
        chamber.append((pw,A*read(row['u'],1e-6)-read(row['bath'],.1e-9)))
        exitflow.append((pw,read(row['out'],1e-12)))
        L=read(row['load'],10)
        p=[read(x,10) for x in row['p']]
        e=[read(x,.0001) for x in row['e']]
        old=[read(x,.0001) for x in row['old']]
        q=[read(x,1e-12) for x in row['q']]
        for i in (0,15,31):
            stress.append((unit_stress(e[i]),L-p[i]))
        for i in (8,16,24,31):
            internal.append((q[i]*(Rk(old[i-1])+Rk(old[i])),p[i-1]-p[i]))
        entrance.append((q[-1],p[-1]-pw,Rk(old[-1])))
    k=1/slope(internal)
    return (slope(stress),k,slope(chamber),slope(exitflow),
            slope([(x,y-x*r/k) for x,y,r in entrance]))

training=records('base')[1:33]
truth=(40000.,9.78e-12,2e-12,1e-13,1e12)
a=fit(training)
assert all(abs(x/y-1)<1e-10 for x,y in zip(a,truth))
held=records('restricted')[1:]
rec=list(forward(a))
assert len(held)==len(rec) and all(r['t']==s['t'] for r,s in zip(rec,held))
assert held[:12]==training[:12] and held[12]['G']!=training[12]['G']
held=held[12:]
rec=rec[12:]
assert len(rec)==60 and rec[0]['t']==65
err={k:max(abs(x[k]-y[k]) for x,y in zip(rec,held)) for k in ('bath','pw','u')}
err['e']=max(abs(u-v) for x,y in zip(rec,held) for u,v in zip(x['e'],y['e']))
assert err['bath']<1e-15 and err['pw']<1e-5 and err['e']<1e-9 and err['u']<1e-11
rng=random.Random(732017)
ensemble=[fit(training,rng) for _ in range(400)]
assert all(min(row)>0 for row in ensemble)
def report(j):
    vals=sorted(d[j]/truth[j] for d in ensemble)
    return dict(noiseless_SI=a[j],ratio_order_10_200_390=[vals[i] for i in (9,199,389)])
print(json.dumps(dict(recovery={k:report(i) for i,k in enumerate(['alpha','k0','C','G','R'])},
     withheld_restricted_max_SI=err,withheld_samples=len(rec),common_prefix=12,precision='synthetic, independent Gaussian perturbations, 400 trials'),
     sort_keys=True,indent=2,allow_nan=False))
