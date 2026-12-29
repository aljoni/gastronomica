"""Finite-charge sharp front in a horizontal slit. SI except angles in degrees.

The source is external. This is an isothermal partial-fill benchmark, with
neither specimen release nor motion of either plate. See README for limits.
"""
from dataclasses import dataclass, fields
import math


def _finite(v):
    return type(v) in (float, int) and math.isfinite(v)


def _log_loss(z):
    """z - log(1+z), including the quadratic limit needed for work accounting."""
    if abs(z) >= 1e-3:
        return z - math.log1p(z)
    return math.fsum((-z)**n/n for n in range(2, 9))


@dataclass(frozen=True)
class Surface:
    recede: float = 65.
    young: float = 75.
    advance: float = 85.

    def __post_init__(self):
        if not (all(_finite(getattr(self, f.name)) for f in fields(self))
                and 0 < self.recede <= self.young <= self.advance < 180):
            raise ValueError("require 0 < recede <= Young <= advance < 180 degrees")


@dataclass(frozen=True)
class Slit:
    width: float = .010
    gap: float = .0001
    length: float = .015
    seed: float = .001
    total_m3: float = 6e-9      # includes the seed
    stiffness: float = 5e10     # Pa/m^3 storage modulus of the feed apparatus
    mu: float = .1              # Pa s
    gamma: float = .030         # N/m
    line_drag: float = 2.       # Pa s per wall
    top: Surface = Surface()
    bottom: Surface = Surface()
    atmosphere: float = 101325.
    closed: bool = False
    dead_m3: float = 0.         # additional connected gas volume

    def __post_init__(self):
        for f in fields(self):
            value = getattr(self, f.name)
            if f.name in ("top", "bottom"):
                if not isinstance(value, Surface):
                    raise ValueError(f.name)
            elif f.name == "closed":
                if type(value) is not bool:
                    raise ValueError("closed must be Boolean")
            elif not _finite(value) or value < 0:
                raise ValueError(f.name)
        if not all((self.width, self.gap, self.length, self.mu, self.atmosphere)):
            raise ValueError("positive dimensions, viscosity and gas pressure required")
        if not (0 <= self.seed <= self.limit < self.length):
            raise ValueError("require seed volume <= charge < channel capacity")
        # Reject an unresolved distance to breakthrough. Nominal equality
        # expressed as decimal SI inputs can differ by several operations'
        # rounding in width*gap and total/area. No volume is adjusted.
        if self.length-self.limit <= 8*math.ulp(self.length):
            raise ValueError("clearance to breakthrough not resolvable")
        if not self.closed and self.dead_m3:
            raise ValueError("dead volume applies only to sealed gas")
        if not self.line_drag and not self.seed:
            raise ValueError("unresolved dry-start resistance")
        derived = (self.a, self.b, self.k, self.u0, self.gas(self.limit),
                   self.suction("recede"), self.suction("advance"))
        if not all(map(math.isfinite, derived)):
            raise ValueError("non-finite derived value")

    @property
    def area(self):
        return self.width*self.gap

    @property
    def limit(self):
        return self.total_m3/self.area

    @property
    def a(self):
        return 12*self.mu/self.gap**2

    @property
    def b(self):
        return 2*self.line_drag/self.gap

    @property
    def k(self):
        return self.area*self.stiffness

    @property
    def u0(self):
        return self.length-self.seed + self.dead_m3/self.area

    def u(self, x):
        return self.length-x + self.dead_m3/self.area

    def gas(self, x):
        return self.atmosphere*(x-self.seed)/self.u(x) if self.closed else 0.

    def suction(self, mode):
        def cosine(wall):
            angle = getattr(wall, mode)
            return 0. if angle == 90 else math.cos(math.radians(angle))
        return self.gamma*(cosine(self.top)+cosine(self.bottom))/self.gap

    def source(self, x, applied):
        return applied + self.k*(self.limit-x)

    def mode(self, x, applied):
        drive = self.source(x, applied)-self.gas(x)
        if drive+self.suction("advance") > 0:
            return "advance" if x < self.limit else "starved"
        if drive+self.suction("recede") < 0:
            return "recede" if x > 0 else "empty"
        return "pinned"

    def check(self, x, applied):
        if not (_finite(x) and 0 <= x <= self.limit and _finite(applied)):
            raise ValueError("invalid state or forcing")
        if not self.line_drag and x == 0:
            raise ValueError("dry mouth with no line resistance")
        if self.atmosphere + self.source(x, applied) <= 0:
            raise ValueError("nonpositive source absolute pressure")

    def pressure(self, x, applied):
        """Instantaneous gauge pressures and integrated LIQUID pressure only.

        No reaction inferred at a mechanical stop. Gas pressure is available
        separately. A zero mouth length has no liquid pressure profile.
        """
        self.check(x, applied)
        mode = self.mode(x, applied)
        if x == 0 or mode in ("starved", "empty"):
            return None
        p = self.source(x, applied)
        v = 0. if mode == "pinned" else (
            p+self.suction(mode)-self.gas(x))/(self.b+self.a*x)
        pf = p-self.a*x*v
        if self.atmosphere + pf <= 0:
            raise ValueError("nonpositive liquid absolute pressure")
        return p, pf, self.width*x*(p+pf)/2


@dataclass(frozen=True)
class Step:
    x: float
    mode: str
    moving_s: float = 0.
    work_J: float = 0.
    spring_J: float = 0.
    gas_J: float = 0.
    walls_J: float = 0.
    hysteresis_J: float = 0.
    drag_J: float = 0.
    numerical_J: float = 0.

    @property
    def residual_J(self):
        return self.work_J - math.fsum(
            (self.spring_J, self.gas_J, self.walls_J, self.hysteresis_J,
             self.drag_J, self.numerical_J))


def advance(s: Slit, x: float, applied: float, dt: float) -> Step:
    """One monotone implicit step at constant forcing, split at hard stops."""
    if not _finite(dt) or dt <= 0:
        raise ValueError("require finite positive seconds")
    s.pressure(x, applied)
    mode = s.mode(x, applied)
    if mode not in ("advance", "recede"):
        return Step(x, mode)
    forward = mode == "advance"
    cap = s.suction(mode)

    def drive(y):
        return s.source(y, applied)+cap-s.gas(y)

    def impulse(y):
        return (s.b + s.a*(y+x)/2)*(y-x)

    def residual(y):
        return impulse(y) - dt*drive(y)

    end = s.limit if forward else 0.
    if (residual(end) <= 0 if forward else residual(end) >= 0):
        y = end
        moving = impulse(y)/drive(y)
    else:
        lo, hi = sorted((x, end))
        while True:
            mid = lo + (hi-lo)*.5
            if mid == lo or mid == hi:
                break
            if residual(mid) < 0:
                lo = mid
            else:
                hi = mid
        # Keep the root on the moving side of the equilibrium even when
        # machine spacing cannot represent the remaining displacement.
        y = lo if forward else hi
        moving = dt

    dx = y-x
    if dx == 0:
        # The true displacement is less than one representable increment.
        # A plateau in recorded x is not evidence of physical pinning.
        return Step(x, "sub_ulp")
    if not 0 < moving <= dt*(1+1e-14):
        raise ArithmeticError("unresolved duration")
    s.pressure(y, applied)
    dv = s.area*dx
    viscous = dv*impulse(y)/moving
    if s.atmosphere + s.source(y, applied) - s.a*max(x, y)*max(dx/moving, 0.) <= 0:
        raise ValueError("nonpositive pressure bound in the moving step")
    # Isothermal work relative to gas at ambient pressure. Keep the
    # backward-in-time pressure approximation's spurious damping visible.
    gas = numerical_gas = 0.
    if s.closed:
        scale = s.area*s.atmosphere*s.u0
        gas = s.gas(x)*dv + scale*_log_loss(-dx/s.u(x))
        numerical_gas = scale*_log_loss(dx/s.u(y))
    young = s.suction("young")
    result = Step(y, s.mode(y, applied), moving, applied*dv,
                  -s.k*(s.limit-(x+y)/2)*dv, gas, -young*dv,
                  (young-cap)*dv, viscous, s.k*dx*dv/2+numerical_gas)
    for f in fields(result):
        if f.name != "mode" and not _finite(getattr(result, f.name)):
            raise ArithmeticError("non-finite result")
    if not math.isfinite(result.residual_J):
        raise ArithmeticError("non-finite balance")
    if min(result.drag_J, result.hysteresis_J, result.numerical_J) < 0:
        raise ArithmeticError("negative loss")
    return result
