"""Independent 1-D gravity current. No surface tension, angle law, or precursor."""
from math import ceil, fsum, gamma, sqrt

R0 = .015               # m
H0 = .0005              # m
K0 = 900*9.81/(3*.1)    # 1/(m s)
T0 = .3*R0**2/(K0*H0**3)
CROSS_SECTION = R0*H0*sqrt(3.141592653589793)*gamma(4/3)/gamma(11/6)


def integral(x, radius, h):
    """Wet cross-section between centre and x.

    Remove the cube-root endpoint by setting x/R = 1-u^3 on the right.
    """
    lo = max(0., 1 - abs(x)/radius)**(1/3)
    n = 128
    step = (1-lo)/n
    def sample(i):
        z = (lo+i*step)**3
        return z*(2-z)**(1/3)
    total = sample(0) + sample(n) + fsum((4 if i%2 else 2)*sample(i) for i in range(1, n))
    return (-1 if x < 0 else 1) * h*radius*step*total


def profile(n, dilation):
    dx = 4*R0/n
    edge = [integral((j-n/2)*dx, R0*dilation, H0/dilation) for j in range(n+1)]
    return [(b-a)/dx for a,b in zip(edge, edge[1:])]


def film(n, cfl, history):
    if not isinstance(n, int) or n < 4 or not 0 < cfl <= .5:
        raise ValueError("grid or explicit step rejected")
    h = profile(n, 1.)
    dx = 4*R0/n
    area = dx*fsum(h)
    if abs(area/CROSS_SECTION-1) > 2.e-8:
        raise ArithmeticError("check initial quadrature")
    cumulative = 0.
    for duration, mobility in history:
        # Duration scaled by T0 and mobility by K0. Allow complete arrest.
        if not 0 <= mobility <= 1 or not 0 < duration <= 4:
            raise ValueError("invalid duration or relative mobility")
        cumulative += mobility*duration
        if cumulative > 4:
            raise ValueError("beyond tested time")
        steps = ceil(mobility*K0*H0**3*duration*T0/(cfl*dx**2))
        if steps:
            r = mobility*K0*duration*T0/(4*dx**2*steps)
            for _ in range(steps):
                pressure = [d**4 for d in h]
                exchanged = [0.] + [r*(a-b) for a,b in zip(pressure,pressure[1:])] + [0.]
                h = [u+(a-b) for u,a,b in zip(h, exchanged, exchanged[1:])]
                if not 0 <= min(h) <= max(h) <= H0:
                    raise ArithmeticError("positivity or maximum principle")
        dilation = (1+cumulative)**.2
        reference = profile(n, dilation)
        l1 = dx*fsum(abs(u-v) for u,v in zip(h,reference))/area
        imbalance = dx*fsum(h)/area-1
        if abs(imbalance) > 2.e-13:
            raise ArithmeticError("conservation error")
        # The threshold can only change observation. The solver never discards fluid.
        def footprint(threshold):
            numer = dx*sum(u > threshold for u in h)
            exact = 2*R0*dilation*sqrt(1-(threshold*dilation/H0)**3)
            invisible = dx*fsum(u for u in h if u <= threshold)/area
            return numer/exact-1, invisible
        yield (steps, dilation, l1, imbalance, *footprint(0), *footprint(1.e-6), *footprint(1.e-4), tuple(h))
