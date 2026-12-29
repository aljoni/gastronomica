"""Lipids XVII. Elastic source feeding a prefilled fixed circular gap.

SI. Pressures relative to the vent. No resolved opening, entry or thermal source.
"""
from dataclasses import dataclass, fields
import math


@dataclass(frozen=True)
class Cell:
    radius: float = .010          # m
    gap: float = 80e-6            # m
    mu: float = .03               # Pa s
    conductance: float = 1.28e-7  # m/(Pa s) normal hydraulic wall mobility
    compliance: float = 1e-10     # m^3/Pa
    pressure: float = 100.        # Pa at t=0
    load: float = .005            # N closing

    def __post_init__(self):
        for f in fields(self):
            value = getattr(self, f.name)
            if type(value) not in (float, int) or not math.isfinite(value) or value < 0:
                raise ValueError(f.name)
        if not all((self.radius, self.gap, self.mu, self.compliance, self.load)):
            raise ValueError("positive dimensions, viscosity, compliance and load required")
        if not (self.K > 0 and self.area > 0 and
                all(map(math.isfinite, (self.area, self.K, self.beta2, self.volume,
                                        self.pressure*self.compliance*self.pressure)))):
            raise ValueError("invalid derived scale")

    @property
    def K(self):
        return self.gap**3/(12*self.mu)

    @property
    def area(self):
        return math.pi*self.radius**2

    @property
    def volume(self):
        return self.area*self.gap

    @property
    def beta2(self):
        return self.radius**2*self.conductance/self.K


@dataclass(frozen=True)
class Unit:
    # Quantities normalised by source pressure (powers by pressure squared).
    effective_area: float             # m^2
    discharge: float                  # m^3/(s Pa)
    wall_loss: float                  # m^3/(s Pa)
    film_loss: float                  # m^3/(s Pa)


@dataclass(frozen=True)
class State:
    pressure_Pa: float
    force_N: float
    source_m3: float
    out_m3: float
    flow_m3_s: float
    stored_J: float
    wall_J: float
    film_J: float
    onset_window_s: float


def _ratios(beta2):
    """Return I0, 2 I1/beta, I2. Positive series, no near-zero subtraction."""
    term = 1.
    sums = [0., 0., 0.]
    n = 0
    while True:
        terms = (term, term/(n+1), term*(beta2/4)/((n+1)*(n+2)))
        nxt = [x+dx for x, dx in zip(sums, terms)]
        if not all(map(math.isfinite, nxt)):
            raise ArithmeticError("Bessel series overflow, scaled approach required")
        if sums == nxt:
            return tuple(sums)
        sums = nxt
        n += 1
        term *= beta2/4/n**2


def analytic(c):
    if c.beta2 == 0:
        return Unit(0., 0., 0., 0.)
    i0, two_i1_over_beta, i2 = _ratios(c.beta2)
    q = two_i1_over_beta/i0
    m2 = (math.sqrt(c.beta2)*q/2)**2
    g = c.conductance*c.area
    result = Unit(c.area*i2/i0, g*q, g*(1-m2), g*(m2-i2/i0))
    if min(result.wall_loss, result.film_loss) <= 0:
        raise ArithmeticError("loss precision")
    return result


def continuum_ratio(c, radius):
    if not math.isfinite(radius) or not 0 <= radius <= c.radius:
        raise ValueError("radius outside disk")
    return 1-_ratios(c.beta2*(radius/c.radius)**2)[0]/_ratios(c.beta2)[0]


def discrete(c, n):
    """Conservative cell-centred finite volumes for unit source pressure.

    Return independent pressure, integral properties and max local flux error.
    """
    if type(n) is not int or n < 1:
        raise ValueError("require a positive integer number of rings")
    base = 2*math.pi*c.K
    face = [base*i for i in range(n)] + [2*base*n]  # half width at the rim
    area = [c.area*(2*i+1)/n**2 for i in range(n)]
    wall = [c.conductance*v for v in area]
    diag = [w+face[i]+face[i+1] for i,w in enumerate(wall)]
    rhs = wall[:]
    for i in range(1,n):
        v = face[i]/diag[i-1]
        diag[i] -= v*face[i]
        rhs[i] += v*rhs[i-1]
    p = [0.]*n
    for i in reversed(range(n)):
        p[i] = (rhs[i]+(face[i+1]*p[i+1] if i+1<n else 0.))/diag[i]
        if not 0 <= p[i] <= 1 or (i+1<n and p[i]<p[i+1]):
            raise ArithmeticError("invalid ring pressure")
    radial = [0.]+[face[i]*(p[i-1]-p[i]) for i in range(1,n)]+[face[n]*p[-1]]
    max_error = max(abs(radial[i+1]-radial[i]-wall[i]*(1-p[i])) for i in range(n))
    integral = Unit(math.fsum(v*z for v,z in zip(area,p)), radial[-1],
                    math.fsum(w*(1-z)**2 for w,z in zip(wall,p)),
                    math.fsum(q*q/f for f,q in zip(face[1:],radial[1:])))
    return p, integral, max_error


def hold(c, u, t):
    """Clamped solution at t, with duration of the initial overload condition."""
    if type(t) not in (float, int) or not math.isfinite(t) or t < 0:
        raise ValueError("require nonnegative finite time")
    k = u.discharge/c.compliance
    p = c.pressure*math.exp(-k*t)
    depleted = -math.expm1(-k*t)
    integrated = -math.expm1(-2*k*t)*c.pressure**2/(2*k) if k else t*c.pressure**2
    f0 = u.effective_area*c.pressure
    window = math.log(f0/c.load)/k if f0>c.load else 0.
    return State(p, u.effective_area*p, c.compliance*p, c.compliance*c.pressure*depleted,
                 u.discharge*p, .5*c.compliance*p*p, u.wall_loss*integrated,
                 u.film_loss*integrated, window)
