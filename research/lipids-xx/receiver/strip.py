"""Fixed receiver verification in SI. Only Python standard library. No files written."""
import csv
import json
import math
import sys
from dataclasses import dataclass
from decimal import Decimal, localcontext
from functools import lru_cache

RHO = 900.0          # kg/m^3
G = 9.81             # m/s^2
K = 2.5e-5           # 1/(Pa s)
M = 22.5e-6          # kg
Z = (.0105, .0015)   # m
T = .25              # s
SCHEMES = ('common', 'endpoint')


def require(test, reason):
    if not test:
        raise ValueError(reason)


@dataclass(frozen=True)
class Strip:
    area: float
    masses: tuple
    z: tuple = Z
    start: float = 0.
    rate: float = K

    def __post_init__(self):
        require(math.isfinite(self.area) and self.area > 0 and
                0 <= self.start < .010 and 0 <= self.rate <= 1e-4 and
                len(self.masses) == len(self.z) == 2 and
                all(math.isfinite(v) and v >= 0 for v in self.z + self.masses),
                'invalid strip')

    @property
    def linear_mass(self):
        return RHO*self.area   # kg per m of height


@dataclass(frozen=True)
class State:
    left: tuple
    h: float
    arrived: tuple = (0., 0.)
    loss: float = 0.
    elapsed: float = 0.
    caps: int = 0


def begin(p):
    return State(p.masses, p.start)


def step(p, s, dt, scheme):
    """Frozen common capacity or the root of the endpoint height equation."""
    require(0 < dt <= T and scheme in SCHEMES, 'unsupported step')
    beta = p.rate*RHO*G*dt

    def demand(h):
        return tuple(-m*math.expm1(-beta*(z-h)) if z > h else 0.
                     for m, z in zip(s.left, p.z))

    q = demand(s.h)
    total = sum(q)
    capped = False
    if total > 0:
        if scheme == 'common':
            cap = p.linear_mass * min(z-s.h for z, u in zip(p.z, q) if u > 0)
            if cap < total:
                q = tuple(u*(cap/total) for u in q)
                capped = True
        else:
            # F(lo) <= 0 and F(hi) >= 0. Demand decreases with trial height.
            lo, hi = s.h, max(p.z)
            for _ in range(128):
                mid = (lo+hi)*.5
                if mid == lo or mid == hi:
                    break
                if mid < s.h+sum(demand(mid))/p.linear_mass:
                    lo = mid
                else:
                    hi = mid
            require(math.nextafter(lo, hi) == hi, 'unresolved root')
            q = demand(hi)
            require(s.h+sum(q)/p.linear_mass <= hi, 'unbracketed delivery')
    h = s.h+sum(q)/p.linear_mass
    require(s.h <= h < .010, 'receiver exceeded test depth')
    loss = 0.
    for m, dm, z in zip(s.left, q, p.z):
        require(0 <= dm <= m, 'invalid parcel')
        if dm > 0:
            require(z >= h-1e-15, 'incoming mass below final head')
            loss += dm*G*(z-(h+s.h)*.5)
    require(loss >= 0, 'energy deficit')
    return State(tuple(m-u for m, u in zip(s.left, q)), h,
                 tuple(m+u for m, u in zip(s.arrived, q)),
                 s.loss+loss, s.elapsed+dt, s.caps+int(capped))


def audit(p, s):
    mass_error = abs((s.h-p.start)*p.linear_mass - sum(s.arrived))
    origin_error = max(abs(a-b-c) for a,b,c in zip(p.masses,s.left,s.arrived))
    total_error = abs(sum(p.masses)-sum(s.left)-(s.h-p.start)*p.linear_mass)
    initial = G*(sum(m*z for m,z in zip(p.masses,p.z)) + .5*p.linear_mass*p.start**2)
    final = G*(sum(m*z for m,z in zip(s.left,p.z)) + .5*p.linear_mass*s.h**2)
    residual = abs(initial-final-s.loss)
    mass = max(mass_error, origin_error, total_error)
    require(mass < 1e-12 and residual < 1e-10, 'ledger mismatch')
    return mass, residual


def integrate(p, n, scheme):
    require(type(n) is int and n > 0, 'steps must be positive')
    s = begin(p)
    errors = (0., 0.)
    for _ in range(n):
        s = step(p, s, T/n, scheme)
        errors = tuple(map(max, errors, audit(p, s)))
    return s, errors


@lru_cache(maxsize=None)
def reference(p):
    """Analytic segment solution with independent stops. Decimal time and events."""
    with localcontext() as ctx:
        ctx.prec = 60
        def dec(x):
            return Decimal(str(x))
        z = tuple(map(dec, p.z))
        left = list(map(dec, p.masses))
        b = dec(RHO)*dec(p.area)
        gain = dec(p.rate)*dec(RHO)*dec(G)
        h, time = dec(p.start), dec(T)
        active = {i for i in range(2) if left[i] and z[i] > h}
        while active and time and gain:
            H = h+sum(left[i] for i in active)/b
            bottom = min(z[i] for i in active)

            def solve(t):
                weights = {}
                scale = Decimal(1)
                for i in sorted(active):
                    a = H-z[i]
                    factor = (gain*a*t).exp()
                    weights[i] = left[i]*factor
                    scale += left[i]/b*((factor-1)/a if a else gain*t)
                now = [weights[i]/scale if i in active else m for i,m in enumerate(left)]
                level = h+(sum(left)-sum(now))/b
                return level, now

            level, rest = solve(time)
            if level <= bottom:
                left = rest
                break
            lo, hi = Decimal(), time
            for _ in range(132):
                mid = (lo+hi)/2
                if solve(mid)[0] < bottom:
                    lo = mid
                else:
                    hi = mid
            level, left = solve(hi)
            require(abs(level-bottom) < dec(1e-30), 'event residual')
            time -= hi
            h = bottom
            active = {i for i in active if z[i] > bottom}
        require(all(0 <= x <= dec(m) for m, x in zip(p.masses,left)), 'analytic inventory')
        return tuple(float(dec(m)-r) for m,r in zip(p.masses,left))


def single(m, capacity, c):
    a, b = sorted((m, capacity))
    if a == b:
        return c*a*a*T/(1+c*a*T)
    u = -math.expm1(-c*(b-a)*T)
    return a*b*u/(b-a+a*u)


def rk4(p, n=32768):
    """Independent integration of accumulated mass, with no event formula."""
    q = (0.,0.)
    dt = T/n
    def slope(q):
        h = p.start+sum(q)/(RHO*p.area)
        return tuple(p.rate*RHO*G*(m-u)*max(0., z-h) for m,u,z in zip(p.masses,q,p.z))
    def shifted(x, ds):
        return tuple(a+r*ds for a,r in zip(q,x))
    for _ in range(n):
        a = slope(q)
        b = slope(shifted(a,dt/2))
        c = slope(shifted(b,dt/2))
        d = slope(shifted(c,dt))
        q = tuple(u+dt*(i+2*j+2*k+l)/6 for u,i,j,k,l in zip(q,a,b,c,d))
    return q


def case(area, ratio):
    return Strip(area/1e6, (M,ratio*M))


def controls():
    one = case(.004, 0)
    two = case(.004, 1)
    eq = Strip(4e-9, (3.78e-8,0.))
    for p in (one, eq):
        expected = single(p.masses[0],p.linear_mass*Z[0],p.rate*G/p.area)
        require(abs(reference(p)[0]-expected)<1e-17, 'single closed form')
    rkerr = max(abs(x-y) for a in (.002,.004)
                for x,y in zip(reference(case(a,1)),rk4(case(a,1))))
    require(rkerr < 1e-15, 'RK4 vs event')
    for scheme in SCHEMES:
        for quiet in (Strip(one.area,(M,M),(.0015,.001),.0015),
                      Strip(one.area,(M,M),rate=0), Strip(one.area,(0.,0.))):
            require(integrate(quiet,5,scheme)[0].arrived == (0.,0.) == reference(quiet),
                    'zero supply')
        uneven = case(.004,.25)
        flip = Strip(uneven.area, uneven.masses[::-1], Z[::-1])
        half = Strip(uneven.area/2, tuple(x/2 for x in uneven.masses))
        s, _ = integrate(uneven,64,scheme)
        require(s == integrate(uneven,64,scheme)[0], 'replay')
        require(s.arrived == integrate(flip,64,scheme)[0].arrived[::-1], 'donor order')
        require(s.arrived == tuple(2*x for x in integrate(half,64,scheme)[0].arrived),
                'parallel strips')
        r = begin(uneven)
        for _ in range(32):
            r = step(uneven,r,T/64,scheme)
        # Test lossless restart in memory. Plan and solver choice stay fixed.
        record = json.loads(json.dumps(vars(r), allow_nan=False))
        for key in ('left','arrived'):
            record[key] = tuple(record[key])
        r = State(**record)
        audit(uneven,r)
        for _ in range(32):
            r = step(uneven,r,T/64,scheme)
        require(r == s, 'midpoint')
    for invalid in (lambda: case(0.,1), lambda: case(.004,-1),
                    lambda: Strip(.004e-6,(M,math.nan)),
                    lambda: step(one,begin(one),0,'common'),
                    lambda: integrate(two,1,'unknown')):
        try:
            invalid()
        except ValueError:
            continue
        raise ValueError('missed refusal')
    # Fixed-step trace limit. Any positive lower donor invokes the smaller cap
    # here, independently of its own available mass. Compare against that limit.
    trace = case(.004,1e-12)
    low_cap = trace.linear_mass*Z[1]
    require(abs(sum(integrate(trace,1,'common')[0].arrived)-low_cap)<1e-17,
            'trace cap identity')
    require(abs(sum(reference(trace))-sum(reference(one))) <= trace.masses[1],
            'trace reference bound')
    print('Controls passed. Worst independent RK4 difference %.5g kg.' % rkerr,file=sys.stderr)


def report():
    controls()
    out = csv.writer(sys.stdout, lineterminator='\n')
    out.writerow('sweep,scheme,area_mm2,low_ratio,steps,ref_ug,ref_low_ug,released_ug,low_ug,delta_ug,origin_L1_ug,height_mm,cap_steps,loss_J,max_mass_kg,max_energy_J'.split(','))
    def trial(series,area,ratio,n):
        p = case(area, ratio)
        ref = reference(p)
        errors = []
        for scheme in SCHEMES:
            s, ledger = integrate(p,n,scheme)
            error = sum(abs(x-y) for x,y in zip(s.arrived,ref))
            errors.append(error)
            numbers = [sum(ref)*1e9,ref[1]*1e9,sum(s.arrived)*1e9,s.arrived[1]*1e9,
                       (sum(s.arrived)-sum(ref))*1e9,error*1e9,s.h*1e3,s.caps,s.loss,*ledger]
            out.writerow([series,scheme,area,ratio,n]+[format(x,'.12g') for x in numbers])
        return errors
    for area in (4,.4,.04,.008,.004,.002):
        for ratio in (0,1,1e-12):
            trial('area',area,ratio,1)
    for ratio in (1,.001,1e-6,1e-9,1e-12,0):
        trial('trace',.004,ratio,1)
    for area in (.004,.002):
        for ratio in (0,1):
            seq = [trial('time',area,ratio,2**i) for i in range(11)]
            for law,err in zip(SCHEMES,zip(*seq)):
                a,b = err[-3]/err[-2], err[-2]/err[-1]
                print('Time %.3g mm2 low %d %s %.6f %.6f %s' %
                      (area,ratio,law,a,b,'PASS' if min(a,b)>=1.8 else 'FAIL'),file=sys.stderr)


if __name__ == '__main__':
    report()
