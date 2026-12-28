"""Dry thermal benchmark for an isolated sphere. No phase change or moving mesh."""
from math import pi, sin, cos, exp
import csv


def exact(bi):
    # Evaluate at one lumped time constant. For 0 < Bi < 1 all
    # positive roots lie in intervals [j*pi,(j+1/2)*pi].
    mean = surface = 0.
    for j in range(10):
        lo, hi = j*pi, (j+.5)*pi
        for _ in range(64):
            c = (lo+hi)*.5
            if 1-c*cos(c)/sin(c)<bi:
                lo = c
            else:
                hi = c
        r = (lo+hi)*.5
        moment = (sin(r)-r*cos(r))/(r*r)
        norm = .5-.25*sin(2*r)/r
        a = moment*exp(-r*r/(3*bi))/norm
        mean += 3*a*moment
        surface += a*sin(r)
    return mean, surface


def shells(bi, n, steps):
    # Backward Euler startup with two half steps. The remaining
    # steps use Crank-Nicolson with the same left tridiagonal.
    volume = [((j+1)**3-j**3)/(3*n**3) for j in range(n)]
    face = [j*j/n for j in range(n)]+[bi/(1+.5*bi/n)]
    half = 1/(6*bi*steps)
    pivot, above = [], []
    for j in range(n):
        diag = volume[j]+half*(face[j]+face[j+1])
        if j:
            diag -= half*face[j]*above[-1]
        pivot.append(diag)
        above.append(half*face[j+1]/diag)
    u = [1.]*n
    leak = 0.
    for t in range(steps+1):
        rhs = [0.]*n
        for j in range(n):
            z = volume[j]*u[j]
            if t>=2:
                right = u[j+1] if j+1<n else 0.
                z += half*(face[j]*(u[j-1]-u[j])+face[j+1]*(right-u[j]))
            if j:
                z += half*face[j]*rhs[j-1]
            rhs[j] = z/pivot[j]
        if t>=2:
            leak += half*face[-1]*u[-1]
        for j in reversed(range(n-1)):
            rhs[j] += above[j]*rhs[j+1]
        u = rhs
        leak += half*face[-1]*u[-1]
    avg = 3*sum(v*a for v,a in zip(volume,u))
    return avg, u[-1]/(1+.5*bi/n), avg+3*leak-1


def solve(dest):
    with (dest/'radial.csv').open('x',encoding='utf8',newline='') as f:
        out=csv.writer(f,lineterminator='\n')
        out.writerow('gas_WmK,water_WmK,Bi,shells,steps,tau_us,lumped,exact_mean,exact_surface,mean,surface,mean_error,surface_error,balance'.split(','))
        for k in (.03,.12,.24):
            bi=k/.68
            mean,surf=exact(bi)
            tau=1000*4180*(2e-6)**2/(3*k)
            for n,steps in [(4,2048),(8,2048),(16,2048),(32,2048),(64,2048),(128,2048),
                            (128,128),(128,256),(128,512),(128,1024)]:
                a,b,c=shells(bi,n,steps)
                if abs(c)>1e-8 or (n==128 and steps==2048 and max(abs(a-mean),abs(b-surf))>1e-5):
                    raise ValueError('Radial benchmark failed')
                out.writerow([k,.68,'%.8g'%bi,n,steps,'%.8g'%(1e6*tau)]+
                             ['%.9g'%v for v in (exp(-1),mean,surf,a,b,abs(a-mean),abs(b-surf),c)])
