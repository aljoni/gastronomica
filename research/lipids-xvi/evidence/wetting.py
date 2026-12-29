"""Independent SI sharp-line tests in Lipids XVI. No coupling to the island."""
from dataclasses import dataclass
from math import acos, asin, asinh, cos, degrees, isfinite, log, pi, radians, sinh, sqrt, tan


def require(ok, why):
    if not ok:
        raise ValueError(why)


def positive(*values):
    require(all(isfinite(v) and v > 0 for v in values), "expected finite positive value")


def c(deg):
    return cos(radians(deg))


@dataclass(frozen=True)
class Surface:
    recede: float
    young: float
    advance: float

    def __post_init__(self):
        require(0 < self.recede <= self.young <= self.advance < 180, "invalid angle ordering")


@dataclass(frozen=True)
class Slit:
    gap: float = 1.e-4
    width: float = .01
    length: float = .015
    change: float = .00437
    gamma: float = .03
    mu: float = .1
    slip: float = 0.
    friction: float = 2.
    near: Surface = Surface(65., 75., 85.)
    far: Surface = Surface(95., 105., 115.)

    def __post_init__(self):
        positive(self.gap, self.width, self.length, self.change, self.gamma, self.mu)
        require(all(isfinite(s) and s >= 0 for s in (self.slip, self.friction)), "negative drag or slip")
        require(self.change < self.length, "boundary outside channel")
        require(self.near.recede <= self.far.advance, "ambiguous depinning at chemical step")

    @property
    def bulk(self):
        return 12 * self.mu / (self.gap**2 * (1 + 6*self.slip/self.gap))

    @property
    def line(self):
        return 2 * self.friction / self.gap

    def head(self, angle):
        return 2 * self.gamma * c(angle) / self.gap

    def front(self, x, pressure):
        """Net driving pressure, active wall, next event coordinate."""
        right = self.near if x < self.change else self.far
        left = self.near if x <= self.change else self.far
        forward = pressure + self.head(right.advance)
        reverse = pressure + self.head(left.recede)
        if forward > 0:
            return forward, right, self.change if x < self.change else self.length
        if reverse < 0:
            return reverse, left, self.change if x > self.change else 0.
        return 0., None, x


@dataclass(frozen=True)
class Step:
    x: float
    volume: float
    work: float
    energy_change: float
    pin_loss: float
    drag_loss: float


def advance(slit, x, pressure, duration):
    """Exact piecewise Stokes advance for constant pressure. Refuse empty/end events."""
    positive(duration)
    require(0 < x < slit.length and isfinite(pressure), "initial meniscus or pressure invalid")
    x0 = x
    surface = pin = drag = 0.
    area = slit.width * slit.gap
    # Only one wall change is possible with a steady pressure.
    for _ in range(2):
        force, wall, event = slit.front(x, pressure)
        if not force:
            break
        time_to_event = (event-x) * (slit.bulk*(x+event)/2 + slit.line) / force
        require(time_to_event > 0, "inconsistent event direction")
        if time_to_event <= duration:
            require(0 < event < slit.length, "empty inlet or overflow needs a new boundary model")
            end = event
            duration -= time_to_event
        else:
            resistance = slit.bulk*x + slit.line
            root = sqrt(resistance**2 + 2*slit.bulk*duration*force)
            end = x + 2*duration*force/(resistance + root)
            duration = 0.
        require(0 < end < slit.length and (end-x)*force > 0, "unresolved advance")
        dv = area*(end-x)
        angle = wall.advance if dv > 0 else wall.recede
        surface -= slit.head(wall.young)*dv
        pin += (slit.head(wall.young)-slit.head(angle))*dv
        drag += force*dv
        x = end
        if not duration:
            break
    else:
        raise ArithmeticError("unprocessed event")
    volume = area*(x-x0)
    work = pressure*volume
    require(pin >= 0 and drag >= 0, "negative loss")
    require(abs(work-surface-pin-drag) <= 3e-14*max(abs(work), abs(surface), pin, drag),
            "slit work balance")
    return Step(x, volume, work, surface, pin, drag)


def radius(volume, angle):
    positive(volume)
    require(0 < angle < 90, "acute drop angle required")
    t = tan(radians(angle)/2)
    return (6*volume/(pi*t*(3+t*t)))**(1/3)


def tangent(volume, a):
    positive(volume, a)
    t = 2*sinh(asinh(3*volume/(pi*a**3))/3)
    require(0 < t < 1, "cap crossed validity limit")
    return t


def cap(volume, a, gamma, surface):
    t = tangent(volume, a)
    area = pi*a*a
    return ((1-t*t)/(1+t*t), gamma*area*(1+t*t-c(surface.young)))


def relax(volume, a, gamma, mu, surface, cutoff, duration, steps):
    """A fixed-volume low-angle, overdamped spherical-cap closure with logarithmic drag."""
    positive(gamma, mu, cutoff, duration)
    require(0 < steps and isinstance(steps, int), "positive step count required")

    def speed(r):
        cos_theta, _ = cap(volume, r, gamma, surface)
        require(cutoff < r, "microscopic length must be smaller than footprint radius")
        drag = 3*mu*log(r/cutoff)/acos(cos_theta)
        if cos_theta < c(surface.advance):
            limit = surface.advance
        elif cos_theta > c(surface.recede):
            limit = surface.recede
        else:
            return 0., 0.
        return gamma*(c(limit)-cos_theta)/drag, drag

    _, start = cap(volume, a, gamma, surface)
    dt = duration/steps
    loss = 0.
    for _ in range(steps):
        mid = a + .5*dt*speed(a)[0]
        velocity, drag = speed(mid)
        end = a + dt*velocity
        require(velocity*speed(a)[0] >= 0 and (velocity != 0 or mid == a), "reduce step")
        before, old = cap(volume, a, gamma, surface)
        after, current = cap(volume, end, gamma, surface)
        limit = surface.advance if velocity > 0 else surface.recede
        require((before-c(limit))*(after-c(limit)) >= 0 and current <= old + 1e-14*start,
                "overshoot or energy increase")
        loss += 2*pi*mid*dt*(drag*velocity**2+gamma*(c(surface.young)-c(limit))*velocity)
        a = end
    return a, loss, abs(current-start+loss)/start


def force_limit(a, gamma, surface, cos_initial):
    """First local saturation of a circular line with harmonic cosine perturbation."""
    positive(a, gamma)
    margin = min(cos_initial-c(surface.advance), c(surface.recede)-cos_initial)
    require(margin >= 0, "already outside pinning interval")
    return pi*a*gamma*margin


def tilt(volume, rho, a, gamma, surface, cos_initial):
    positive(volume, rho)
    ratio = force_limit(a, gamma, surface, cos_initial)/(rho*9.81*volume)
    return degrees(asin(ratio)) if ratio <= 1 else None
