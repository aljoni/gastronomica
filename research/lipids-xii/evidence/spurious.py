"""A matched-density static interface test, in dimensionless units. No time evolution."""
import cmath
import json
from math import cos, hypot, pi, sin, sqrt


def fft(x, sign=-1):
    if len(x) == 1:
        return x
    a,b = fft(x[::2],sign),fft(x[1::2],sign)
    c = [v*cmath.exp(2j*pi*sign*k/len(x)) for k,v in enumerate(b)]
    return [v+w for v,w in zip(a,c)] + [v-w for v,w in zip(a,c)]


def fft2(x,sign):
    out = x
    for _ in range(2):
        out = [fft(row,sign) for row in zip(*out)]
    return out


def difference(a,axis,d):
    """Difference to next or from previous point in units of grid spacing."""
    n = len(a)
    if axis == 0:
        return [[(q[(j+d)%n]-q[j])*d for j in range(n)] for q in a]
    return [[(a[(i+d)%n][j]-q[j])*d for j in range(n)] for i,q in enumerate(a)]


def divergence(u,v):
    return [[a+b for a,b in zip(x,y)] for x,y in zip(difference(u,0,-1),difference(v,1,-1))]


def peak(a):
    return max(max(map(abs,row)) for row in a)


def projection(n,exact):
    """Periodic [−2,2)², square cells, cylinder of unit radius at rest."""
    if type(n) is not int or n<16 or n&(n-1):
        raise ValueError("power of two >= 16 required")
    h = 4/n
    coord = [h*(j+.5)-2 for j in range(n)]
    r = [[hypot(x,y) for x in coord] for y in coord]
    colour = [[int(v<=1) for v in row] for row in r]
    # A constant normal pressure jump at every interface face, or the
    # average of the exact cylindrical curvature field at two cell centres.
    # The second estimate wrongly samples concentric shells, not r=1.
    def force(axis):
        a = difference(colour,axis,1)
        for i,row in enumerate(a):
            for j,sgn in enumerate(row):
                if sgn:
                    k = 1. if exact else (1/r[i][j] + 1/r[(i+axis)%n][(j+1-axis)%n])/2
                    row[j] = k*sgn
        return a
    fx,fy = force(0),force(1)
    rhs = divergence(fx,fy)
    p = fft2(rhs,-1)
    lam = [-4*sin(pi*k/n)**2 for k in range(n)]
    for i,row in enumerate(p):
        for j,b in enumerate(row):
            row[j] = b/(lam[i]+lam[j]) if i+j else 0.
    p = [[q.real/n**2 for q in row] for row in fft2(p,1)]
    def residual(f,axis):
        return [[(q-z)/h for q,z in zip(x,y)] for x,y in zip(f,difference(p,axis,1))]
    u,v = residual(fx,0),residual(fy,1)
    # Recompute divergence after the projection rather than from the FFT.
    div = peak(divergence(u,v))/h
    rms = sqrt(sum(q*q for field in (u,v) for row in field for q in row))/n
    jump = p[n//2][n//2]-p[0][0]
    return dict(max_divergence=div,peak_component=max(peak(u),peak(v)),
                rms_acceleration=rms,pressure_jump=jump,
                area_relative_error=h*h*sum(map(sum,colour))/pi-1)


def verify():
    report = []
    for n in (16,32,64,128):
        exact = projection(n,True)
        sampled = projection(n,False)
        if max(exact["max_divergence"],sampled["max_divergence"]) >= 1e-8:
            raise ValueError("projection error")
        if exact["peak_component"] >= 1e-9 or abs(exact["pressure_jump"]-1) >= 1e-9:
            raise ValueError("balanced jump failed")
        report.append(dict(N=n,constant=exact,offset=sampled))
    return report


if __name__ == "__main__":
    print(json.dumps(verify(),indent=2,allow_nan=False))
