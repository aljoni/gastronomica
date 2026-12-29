"""Static symmetric parallel-plate meniscus. SI except angles through liquid in degrees."""
from dataclasses import dataclass
from math import cos, isfinite, pi, radians, sin, sqrt


def positive(*values):
    if not all(isfinite(v) and v > 0 for v in values):
        raise ValueError("strictly positive finite quantities required")


def root(f, x, y, tol=2e-14):
    """Bracketed secant with bisection fallback. Residual is dimensionless."""
    u, v = f(x), f(y)
    if u * v > 0:
        raise ValueError("unbracketed state")
    for _ in range(60):
        if not (isfinite(u) and isfinite(v)):
            raise ArithmeticError("nonfinite residual")
        if abs(u) < tol:
            return x
        if abs(v) < tol:
            return y
        z = (x + y) / 2 if _ % 5 == 4 else x + (y - x) * u / (u - v)
        w = f(z)
        if w * u < 0:
            y, v = z, w
        else:
            x, u = z, w
    raise ArithmeticError("root did not converge")


@dataclass(frozen=True)
class Shape:
    a: float
    h: float
    theta: float
    volume: float
    free_area: float
    mid_radius: float
    gamma: float
    pressure: float
    slope_residual: float

    @property
    def pressure_force(self):
        return pi * self.a**2 * self.pressure

    @property
    def line_force(self):
        return -2 * pi * self.a * self.gamma * sin(radians(self.theta))

    @property
    def force(self):
        """Normal force on upper plate, positive toward increasing gap."""
        return self.pressure_force + self.line_force

    def energy(self, young):
        return self.gamma * (self.free_area - 2 * pi * self.a**2 * cos(radians(young)))


def shape(a, h, theta, gamma, steps=32):
    """Shoot for even symmetry from the contact circle to the mid-plane."""
    positive(a, h, gamma)
    delta = h / (2 * a)
    if not (0.0001 <= delta <= 0.1 and 55 <= theta <= 125):
        raise ValueError("outside tested shallow single-graph search domain")
    if type(steps) is not int or steps < 2:
        raise ValueError("mesh must have at least two whole steps")
    c = cos(radians(theta))
    dx = -1 / steps

    def march(q):
        def rhs(r, b):
            if r <= 0 or abs(b) >= 1:
                raise ArithmeticError("interface no longer a positive, regular graph")
            s = sqrt(1 - b*b)
            return delta * b/s, delta * s/r - q, -r*r, -r/s

        r, b, volume, area = 1., c, 0., 0.
        for _ in range(steps):
            f = rhs(r, b)
            g = rhs(r + f[0]*dx/2, b + f[1]*dx/2)
            k = rhs(r + g[0]*dx/2, b + g[1]*dx/2)
            m = rhs(r + k[0]*dx, b + k[1]*dx)
            r += (f[0] + 2*(g[0] + k[0]) + m[0]) * dx/6
            b += (f[1] + 2*(g[1] + k[1]) + m[1]) * dx/6
            volume += (f[2] + 2*(g[2] + k[2]) + m[2]) * dx/6
            area += (f[3] + 2*(g[3] + k[3]) + m[3]) * dx/6
        return b, r, volume, area

    q = root(lambda q: march(q)[0], -c, 2*delta - c)
    residual, mid, v, s = march(q)
    return Shape(a, h, theta, pi*a*a*h*v, 2*pi*a*h*s, a*mid,
                 gamma, 2*gamma*q/h, residual)


def fixed_volume(volume, h, theta, gamma, steps=32):
    positive(h, volume)
    a = sqrt(volume / (pi*h))
    radius = root(lambda x: shape(x, h, theta, gamma, steps).volume/volume - 1,
                  0.95*a, 1.05*a)
    return shape(radius, h, theta, gamma, steps)


def change_gap(old, h, volume, receding, young, advancing, steps=32):
    """One monotone quasistatic gap stroke. Return new shape, mode and dissipation."""
    if not 55 <= receding <= young <= advancing <= 125:
        raise ValueError("invalid angle interval")
    positive(volume)
    if not receding <= old.theta <= advancing or abs(old.volume/volume - 1) > 1e-12:
        raise ValueError("inconsistent initial state")
    rec = fixed_volume(volume, h, receding, old.gamma, steps)
    adv = fixed_volume(volume, h, advancing, old.gamma, steps)
    if adv.a > rec.a:
        raise ArithmeticError("ambiguous contact interval")
    if old.a < adv.a:
        new, mode = adv, "advance"
    elif old.a > rec.a:
        new, mode = rec, "recede"
    else:
        angle = root(lambda t: shape(old.a, h, t, old.gamma, steps).volume/volume - 1,
                     receding, advancing)
        new, mode = shape(old.a, h, angle, old.gamma, steps), "pin"
    loss = (2*pi*old.gamma * (cos(radians(young)) - cos(radians(new.theta)))
            * (new.a**2 - old.a**2))
    if loss < 0:
        raise ArithmeticError("negative dissipation")
    return new, mode, loss
