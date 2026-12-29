"""One-sided, closed warming of a fixed slab. SI within the solver, °C differences."""
import csv
import json
import math
from pathlib import Path
import sys

MODEL=(970.,5010.,.22)  # effective parameters, see Evidence.md
L=.010
M=.020


def problem(wall,h,mass=M,length=L,init=4.,model=MODEL):
    if not (all(math.isfinite(v) for v in (*model,wall,h,mass,length,init))
            and min(*model,mass,length)>0 and h>=0 and 4<=init<=wall<=10):
        raise ValueError("closed warming only, 4–10 degrees C")


def slab(n,dt,seconds,h,wall=10.,mass=M,length=L,initial=4.,model=MODEL):
    """Backward Euler in material cells, natural order rear to contact.
    Yield the full temperature vector, integrated heat, face temperature and residual."""
    problem(wall,h,mass,length,initial,model)
    if not(isinstance(n,int) and n>0 and dt>0 and seconds>0 and (seconds/dt).is_integer()):
        raise ValueError("require a positive mesh and a whole number of steps")
    rho,cp,k=model
    area=mass/(length*rho)
    dz=length/n
    # half-cell conduction in series with contact
    g=h/(1+h*dz/(2*k))
    c=rho*cp*dz/dt
    r=k/dz
    inv=[]
    for j in range(n):
        diagonal=c+r*(j>0)+r*(j+1<n)+g*(j==n-1)
        inv.append(1/(diagonal-(r*r*inv[-1] if j else 0)))
    x=(initial,)*n
    Q=0.
    for m in range(1,round(seconds/dt)+1):
        # Solve for increments. Each interface flux has a single sign convention.
        q=[0.]+[r*(x[i]-x[i-1]) for i in range(1,n)]+[g*(wall-x[-1])]
        y=[]
        for i in range(n):
            y.append((q[i+1]-q[i]+(r*y[-1] if i else 0))*inv[i])
        for i in range(n-2,-1,-1):
            y[i]+=r*inv[i]*y[i+1]
        x=tuple(a+b for a,b in zip(x,y))
        face=x[-1]+g*(wall-x[-1])*dz/(2*k)
        Q+=dt*area*g*(wall-x[-1])
        err=mass*cp*(math.fsum(x)/n-initial)-Q
        if not(initial<=min(x) and max(x)<=face<=wall and abs(err)<1e-7):
            raise ArithmeticError("bounds or energy")
        yield m*dt,x,Q,face,err


def root(i,bi):
    # mu*tan(mu)=Bi in the ith positive tangent branch.
    a,b=i*math.pi,(i+.5)*math.pi
    for _ in range(60):
        m=.5*(a+b)
        if m*math.tan(m)<bi:
            a=m
        else:
            b=m
    return .5*(a+b)


def exact(s,h,z,length=L,model=MODEL,terms=100):
    """4→10 °C. z in [0,1] from insulated rear to exposed contact. None gives mean."""
    rho,c,k=model
    fo=k*s/(rho*c*length**2)
    if h<=0 or s<=0 or z is not None and not (0<=z<=1):
        raise ValueError("series requires heating with positive time")
    def mode(i):
        m=root(i,h*length/k)
        amp=4*math.sin(m)/(2*m+math.sin(2*m))
        value=math.cos(m*z) if z is not None else math.sin(m)/m
        return amp*value*math.exp(-fo*m*m)
    return 10-6*math.fsum(mode(i) for i in range(terms))


def crossing(h):
    """Separate half-space domain-exit diagnostic, never continue heating the slab."""
    if not (math.isfinite(h) and h>0):
        raise ValueError("positive conductance")
    a,b=0.,1.
    for _ in range(60):
        u=(a+b)/2
        if math.exp(u*u)*math.erfc(u)>80/86:
            a=u
        else:
            b=u
    rho,cp,k=MODEL
    return (u/h)**2*k*rho*cp


def diagnostic(out):
    heat_max=0.
    results={}
    n=128
    dt=.5
    seconds=900
    with (out/"cold.csv").open("x",newline="") as f:
        w=csv.writer(f)
        w.writerow(["h_W_m2K","second","rear_C","face_C","Q_J","error_J"]+
                   ["cell_%d_C"%j for j in range(n)])
        for h in (11,110,1100):
            for s,cell,q,face,err in slab(n,dt,seconds,h):
                heat_max=max(heat_max,abs(err))
                if s%5==0:
                    w.writerow([h,s,cell[0],face,q,err,*cell])
            results[h]=dict(rear_cell_C=cell[0],face_C=face,Q_J=q,
                            rear_exact_C=exact(s,h,0),face_exact_C=exact(s,h,1),
                            Q_exact_J=M*MODEL[1]*(exact(s,h,None)-4))
    # Resolve space separately via extrapolation of backward Euler to dt=0.
    # Time convergence is against the two-step extrapolate on the same grid.
    h=110
    def end(n,dt):
        for s,x,q,t,e in slab(n,dt,seconds,h):
            pass
        return [x[0],t,q]
    def difference(a,b):
        return [abs(x-y) for x,y in zip(a,b)]
    def limit(a,b):
        return [2*y-x for x,y in zip(a,b)]
    ref=[results[h][key] for key in ("rear_exact_C","face_exact_C","Q_exact_J")]
    space={n:difference(limit(end(n,.5),end(n,.25)),ref) for n in (8,16,32,64,128)}
    semidiscrete=limit(end(64,.125),end(64,.0625))
    temporal={
        dt:difference(end(64,dt),semidiscrete) for dt in (4.,2.,1.,.5)}
    times={h:crossing(h) for h in (100,250,500)}
    return dict(steady_limit_J=M*MODEL[1]*6,maximum_mismatch_J=heat_max,by_conductance=results,
                halfspace_s_to_10C_at_90C=times,space_errors=space,time_errors=temporal)


if __name__=="__main__":
    print(json.dumps(diagnostic(Path(sys.argv[1])),indent=2,sort_keys=True,allow_nan=False))
