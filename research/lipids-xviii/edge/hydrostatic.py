"""Independent full-height integration in SI. Equal free contact angles in degrees."""
from dataclasses import dataclass
from math import cos, pi, radians, sin, sqrt
from capillary import root, positive


@dataclass(frozen=True)
class Hydrostatic:
    top_radius: float
    bottom_radius: float
    top_pressure: float
    volume: float
    top_force: float
    bottom_reaction: float
    imbalance: float


def bridge(volume, h, theta, gamma, density_g, n=128):
    """Compute free radii in a prescribed vertical body force density, positive down."""
    positive(volume, h, gamma)
    flat = sqrt(volume/(pi*h))
    if not (55 <= theta <= 125 and 0.0003 <= h/flat <= 0.15
            and abs(density_g)*h*h/gamma <= 0.1 and type(n) is int and n >= 4):
        raise ValueError("outside full-height search domain")
    c = cos(radians(theta))
    line = 2*pi*gamma*sin(radians(theta))
    dz = h/n

    def march(a, p):
        r, b, v = a, c, 0.
        for i in range(n):
            pm = p + ((i + .5)*dz) * density_g
            rm, bm = r, b
            for j in range(20):
                if abs(bm) >= 1 or rm <= 0:
                    raise ArithmeticError("invalid interface")
                s = sqrt(1-bm*bm)
                nr = r - dz/2 * bm/s
                nb = b + dz/2 * (pm/gamma - s/rm)
                if abs(nr - rm) < 1.e-14*a and abs(nb - bm) < 1.e-14:
                    rm, bm = nr, nb
                    break
                rm, bm = nr, nb
            else:
                raise ArithmeticError("midpoint iteration")
            v += pi * dz * rm*rm
            r, b = 2*rm - r, 2*bm - b
        return b+c, v, r

    def solution(a):
        p0 = -2*c*gamma/h - density_g*h/2
        p = root(lambda p: march(a, p)[0], p0, p0 + 2*gamma/a, tol=5.e-14)
        _, v, r = march(a, p)
        f = pi*a*a*p - line*a
        g = pi*r*r*(p+density_g*h) - line*r
        return Hydrostatic(a, r, p, v, f, g, g - f - v*density_g)

    a = root(lambda a: solution(a).volume/volume - 1, .95*flat, 1.05*flat, tol=1.e-13)
    return solution(a)
