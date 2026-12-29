"""Optional independent method of lines. No Java integrator or plate ODE."""
import csv,json,sys,math
from pathlib import Path
import numpy as np
from scipy.integrate import solve_ivp

if not __debug__:
    raise RuntimeError("Verification requires assertions enabled")
d=Path(sys.argv[1])
n=24
dx=.12/n
rho,cp,g=916.4,2179.,9.80665
scale=rho*.03*dx
x=(np.arange(n)-(n-1)/2)*dx
c=math.cos(math.radians(.4))
s=math.sin(math.radians(.4))
m0=scale*.001
state=np.concatenate([np.full(n,m0),np.full(n,m0*cp*32),m0*(x<0)])
def energy(y,slope):
    m,en,tag=np.split(y,3)
    return en.sum()+g*m@(slope*x+c*.5*m/scale)
def rate(_,y):
    m,en,tag=np.split(y,3)
    plate=(total-energy(y,slope))/16
    h=m/scale
    t=en/m/cp
    mu=.041671*np.exp((1/(t+273.15)-1/303.15)/(1/323.15-1/303.15)*math.log(.021416/.041671))
    head=x*slope+h*c
    h0,h1=h[:-1],h[1:]
    cube=(h0**3+h0*h0*h1+h0*h1*h1+h1**3)/4
    flux=-.03*rho*rho*g*cube*np.diff(head)/(1.5*(mu[1:]+mu[:-1])*dx)
    def adv(w):
        return flux*np.where(flux>0,w[:-1],w[1:])
    def div(q):
        return -np.diff(q,prepend=0.,append=0.)
    q=adv(cp*t)-.03*.162*(h0+h1)/2*np.diff(t)/dx
    return np.concatenate([div(flux),div(q)+.03*dx*25*(plate-t),div(adv(tag/m))])
expected={}
for start,end,slope in [(0,45,s),(45,120,-s)]:
    if start==0: plate=48
    total=plate*16+energy(state,slope)
    sol=solve_ivp(rate,[start,end],state,method="DOP853",rtol=2e-11,atol=np.tile([1e-17],3*n),
                  t_eval=np.arange(start,end+1))
    assert sol.success and len(sol.t)==end-start+1 and np.isfinite(sol.y).all()
    for sec,y in zip(sol.t,sol.y.T):
        m,en,tag=np.split(y,3)
        expected[sec]=np.stack([m*1000/scale,en/m/cp,1e6*tag],axis=1)
    state=sol.y[:,-1]
    plate=(total-energy(state,slope))/16
assert set(expected)==set(range(121))
result={}
columns="s,cell,angle_deg,h_mm,T_C,left_mg,right_mg,flux_mg_s,plate_C,liquid_J,potential_J,work_J,loss_J,residual_J,steps".split(",")
for name in ('n24','slow24','slower24'):
    diff=[]
    with (d/(name+'.csv')).open() as fin:
        rows=csv.reader(fin)
        assert next(rows)==columns,name
        for i,raw in enumerate(rows):
            sec,cell=divmod(i,n)
            row=dict(zip(columns,map(float,raw),strict=True))
            assert sec<121 and row['s']==sec and row['cell']==cell,(name,i)
            assert all(math.isfinite(v) for v in row.values()),(name,i)
            assert row['angle_deg']==(.4 if sec<45 else -.4),(name,i)
            ref=expected[sec][cell]
            diff.append(abs(ref-np.array([row[k] for k in ('h_mm','T_C','left_mg')])))
    assert len(diff)==121*n,name
    result[name]=np.max(diff,axis=0).tolist()
errors=np.array(list(result.values()))
assert (errors>0).all() and (np.diff(errors,axis=0)<0).all()
# Explicit outer bounds in mm, K and mg preserve the scale as well as the trend.
assert np.all(errors[0] < np.array([.0016,.0069,.34]))
assert np.all(errors[1:]/errors[:-1]<.52)
print(json.dumps(result,indent=2,allow_nan=False))
