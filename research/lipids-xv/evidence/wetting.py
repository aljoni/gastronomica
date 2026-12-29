"""Independent static wetting checks. SI internally. No solver or graphics imports."""
import argparse
import csv
import math
import sys
from dataclasses import dataclass
from itertools import product
from math import asin, cos, degrees, isfinite, pi, radians, sin, sqrt, tan

G = 9.81
UL = 1e-9


def check(ok, message):
    if not ok:
        raise ArithmeticError(message)


def require(ok):
    if not ok:
        raise ValueError("outside the documented verification domain")


@dataclass(frozen=True)
class Drop:
    radius: float       # footprint, m
    height: float       # apex, m
    angle: float        # through liquid, rad
    volume: float       # m^3
    pressure: float     # base pressure jump / tension, 1/m

    def force_error(self, beta):
        # Subtract weight and the vertical contact-line force from pressure force.
        return (pi*self.radius**2*self.pressure - beta*self.volume) / (
            2*pi*self.radius*sin(self.angle)) - 1


def cap(volume, theta):
    """Spherical cap, zero gravity, expressed via the half angle."""
    t = tan(theta/2)
    a = (6*volume/(pi*t*(3+t*t)))**(1/3)
    return Drop(a, a*t, theta, volume, 2*sin(theta)/a)


def step(f, x, y, h):
    """Classical Runge-Kutta for a triple."""
    def add(d, s):
        return (y[0]+d[0]*s, y[1]+d[1]*s, y[2]+d[2]*s)

    k1 = f(x, y)
    k2 = f(x+h/2, add(k1, h/2))
    k3 = f(x+h/2, add(k2, h/2))
    k4 = f(x+h, add(k3, h))
    return tuple(y[i] + h/6*(k1[i] + 2*(k2[i]+k3[i]) + k4[i]) for i in range(3))


def free(volume, theta, beta, n):
    """Shoot for apex curvature radius at given through-liquid angle."""
    require(0 < volume <= 20*UL and radians(2) <= theta <= radians(80)
            and 0 <= beta <= 5e5 and isinstance(n, int) and n >= 8)
    def trial(R):
        bond = beta*R*R

        def rhs(phi, state):
            r, y, _ = state
            s = sin(phi)
            d = 2 + bond*y - s/r if phi else 1.
            check(d > 0, "nonconvex surface")
            return cos(phi)/d, s/d, pi*r*r*s/d

        state = (0., 0., 0.)
        h = theta/n
        for j in range(n):
            state = step(rhs, j*h, state, h)
        a, height, v = state
        return Drop(a*R, height*R, theta, v*R**3, 2/R + beta*height*R)

    lo, hi = 0., cap(volume, theta).radius/sin(theta)
    while trial(hi).volume < volume:
        hi *= 2
        check(beta*hi*hi < 4096, "curvature bracket exhausted")
    for _ in range(44):
        d = trial((lo+hi)/2)
        if d.volume < volume:
            lo = (lo+hi)/2
        else:
            hi = (lo+hi)/2
    check(abs(d.volume/volume - 1) < 1e-10, "volume solve failed")
    return d


class VerticalTangent(Exception):
    """Out-of-bracket trial, never a returned solution."""


def pinned(volume, a, beta, n):
    """Independent radial coordinate solve with specified footprint."""
    require(0 < volume <= 20*UL and 0 < a <= .01 and 0 <= beta <= 5e5
            and isinstance(n, int) and n >= 8)
    bond = beta*a*a
    lo, hi = 0., 1.
    result = None
    for _ in range(44):
        k = (lo+hi)/2

        def rhs(x, state):
            u, y, _ = state
            q = u/x if x else 0.
            if abs(q) >= 1:
                raise VerticalTangent
            dy = q/sqrt(1-q*q)
            return x*(2*k + bond*y), dy, pi*x*x*dy

        state = (0., 0., 0.)
        try:
            for j in range(n):
                state = step(rhs, j/n, state, 1/n)
        except VerticalTangent:
            hi = k
            continue
        u, height, v = state
        if u >= 1:
            hi = k
            continue
        result = Drop(a, height*a, asin(u), v*a**3, 2*k/a + beta*height*a)
        if result.volume < volume:
            lo = k
        else:
            hi = k
    check(result and abs(result.volume/volume - 1) < 1e-10,
          "unbracketed pinned line, possibly vertical or overhanging")
    return result


def cycle(n):
    """Zero-g quasistatic cycle. Work against pressure uses midpoint quadrature."""
    gamma = .030
    lower, higher = .5*UL, 3*UL
    rec, young, adv = map(radians, (25, 40, 55))
    a0, a1 = cap(lower, rec).radius, cap(higher, adv).radius
    check(a1 > a0, "volume stroke too small to reverse pinning")

    def move(a, v):
        # Project the last radius onto the history-dependent admissible interval.
        return max(cap(v, adv).radius, min(a, cap(v, rec).radius))

    def tangent(a, v):
        # Invert t^3 + 3t = 6V/(pi*a^3).
        return 2*math.sinh(math.asinh(3*v/(pi*a**3))/3)

    def state(a, v):
        t = tangent(a, v)
        p = 4*gamma*t/((1+t*t)*a)
        f = gamma*pi*a*a*(1+t*t-cos(young))
        return p, f

    a, v = a0, lower
    initial = state(a, v)[1]
    work = diss = max_error = 0.
    high = low = None
    for direction, limit in ((1, adv), (-1, rec)):
        for j in range(n):
            v_next = (lower+(higher-lower)*(j+1)/n if direction > 0
                      else higher-(higher-lower)*(j+1)/n)
            vm = .5*(v+v_next)
            p = state(move(a, vm), vm)[0]
            work += p*(v_next-v)
            a_next = move(a, v_next)
            theta = 2*math.atan(tangent(a_next, v_next))
            check(rec-1e-12 <= theta <= adv+1e-12,
                  "angle left hysteresis interval")
            da = pi*(a_next*a_next-a*a)
            check(da*direction >= -1e-20, "reversed contact line")
            diss += gamma*(cos(young)-cos(limit))*da
            a, v = a_next, v_next
            error = work - diss - (state(a, v)[1]-initial)
            max_error = max(max_error, abs(error))
            if j+1 == n//2:
                if direction > 0:
                    high = a
                else:
                    low = a
    exact = gamma*pi*(a1*a1-a0*a0)*(cos(rec)-cos(adv))
    check(abs(diss/exact - 1) < 1e-11 and abs(a/a0-1) < 1e-11 and high < low,
          "inconsistent cycle")
    return high, low, work, exact, max_error/exact


def linear(wavelength, n):
    """Pressure and conservative flux on a periodic film. No dry front."""
    gamma, rho, depth, mu = .030, 900., 25e-6, 1.
    k = 2*pi/wavelength
    dx = wavelength/n
    b = depth**3/(3*mu)
    ratio = gamma*k*k/(rho*G)
    rate = b*k*k*(rho*G + gamma*k*k)
    height = [depth*.01*cos(2*pi*i/n) for i in range(n)]
    pressure = [rho*G*v-gamma*(height[i-1]-2*v+height[(i+1)%n])/dx**2
                for i, v in enumerate(height)]
    flux = [-b*(pressure[(i+1)%n]-p)/dx for i, p in enumerate(pressure)]
    dh = [(flux[i-1]-f)/dx for i, f in enumerate(flux)]
    projection = -math.fsum(x*y for x, y in zip(height, dh))/math.fsum(x*x for x in height)
    check(abs(math.fsum(dh)) < 1e-12*max(map(abs, dh)), "periodic volume leak")
    check(projection > 0, "growing film mode")
    return k*depth, ratio, 1/rate, projection/rate - 1


def emit(label, n, name, value, unit):
    check(isfinite(value), name)
    print(f"{label},{n},{name},{value:.10g},{unit}")


def synthetic():
    print("case,subdivisions,quantity,value,unit")
    beta = 900*G/.030
    # Failing closed on invalid input, including infeasible fixed footprints.
    for solver, args in ((free, (0., .2, beta, 16)), (free, (UL, 2., beta, 16)),
                         (free, (UL, .2, float('nan'), 16)),
                         (pinned, (UL, -1., beta, 16)),
                         (pinned, (UL, .0001, beta, 16))):
        try:
            solver(*args)
        except (ValueError, ArithmeticError):
            continue
        raise ArithmeticError("invalid input accepted")
    for n in (16, 32, 64, 128, 256):
        err = angle_error = force_error = 0.
        for deg in (10, 35, 60, 75):
            theta = radians(deg)
            reference = cap(2*UL, theta)
            drop = free(2*UL, theta, 0., n)
            inferred = pinned(2*UL, reference.radius, 0., n)
            err = max(err, abs(drop.radius/reference.radius - 1),
                      abs(drop.height/reference.height - 1),
                      abs(inferred.height/reference.height - 1),
                      abs(inferred.angle/theta - 1))
            drop = free(2*UL, theta, beta, n)
            inferred = pinned(2*UL, drop.radius, beta, n)
            angle_error = max(angle_error, degrees(abs(inferred.angle-theta)))
            force_error = max(force_error, abs(drop.force_error(beta)),
                              abs(inferred.force_error(beta)))
        emit("sphere", n, "max_relative", err, "1")
        emit("gravity", n, "max_cross_angle", angle_error, "deg")
        emit("gravity", n, "max_relative_force", force_error, "1")
    check(err < 1e-6 and force_error < 1e-6 and angle_error < .001, "cap verification")

    for u in (.1, 1., 10., 20.):
        theta = radians(50.)
        d = free(u*UL, theta, beta, 256)
        ref = cap(u*UL, theta)
        tag = f"size_{u:g}uL"
        emit(tag, 256, "bond_by_radius", beta*d.radius**2, "1")
        emit(tag, 256, "radius", d.radius*1e3, "mm")
        emit(tag, 256, "radius_vs_cap", 100*(d.radius/ref.radius-1), "%")
        emit(tag, 256, "height_vs_cap", 100*(d.height/ref.height-1), "%")

    for n in (16, 64, 256, 1024, 4096):
        up, down, work, diss, err = cycle(n)
        emit("cycle", n, "ascending_radius_at_1.75uL", up*1e3, "mm")
        emit("cycle", n, "descending_radius_at_1.75uL", down*1e3, "mm")
        emit("cycle", n, "pressure_work", work*1e9, "nJ")
        emit("cycle", n, "exact_dissipation", diss*1e9, "nJ")
        emit("cycle", n, "max_relative_work_balance", err, "1")
    check(err < 1e-6, "pressure work and line dissipation disagree")

    for mm in (1., 5., 10., 40.):
        for n in (16, 32, 64, 128, 256):
            kh, ratio, tau, diff = linear(mm*1e-3, n)
            tag = f"film_{mm:g}mm"
            if n == 16:
                emit(tag, 0, "k_times_depth", kh, "1")
                emit(tag, 0, "capillary_to_gravity", ratio, "1")
                emit(tag, 0, "decay_time", tau, "s")
            emit(tag, n, "relative_rate_difference", diff, "1")
        check(abs(diff) < .00011, "linear film projection")


def prediction(a_deg, r_deg, beta, end_volume, n):
    theta = radians(a_deg)
    first = free(10*UL, theta, beta, n)
    last = free(end_volume, radians(r_deg), beta, n)
    fixed = pinned(end_volume, first.radius, beta, n)
    # Compare to a zero-gravity cap and its small-angle parabola.
    t = tan(theta/2)
    u = (end_volume/(10*UL))*(t**3+3*t)
    half_angle = 2*math.sinh(math.asinh(u/2)/3)
    spherical = degrees(2*math.atan(half_angle))
    return {
        "fixed_deg": degrees(fixed.angle) - r_deg,
        "spherical_deg": spherical - r_deg,
        "shallow_deg": a_deg*end_volume/(10*UL) - r_deg,
        "unchanged_deg": a_deg - r_deg,
        "inferred_radius_change_pct": 100*(last.radius/first.radius-1),
        "start_radius_mm": first.radius*1e3,
        "end_radius_mm": last.radius*1e3,
        "start_bond": beta*first.radius**2,
    }


def comparison():
    """Read two independently transcribed means from standard input, emit diagnostics only."""
    rows = csv.reader(sys.stdin, strict=True)
    require(next(rows, []) == ["oil", "rho_kg_m3", "gamma_mN_m", "advance_deg", "recede_deg"])
    data = {}
    for row in rows:
        require(len(row) == 5 and row[0] in ("olive", "sunflower") and row[0] not in data)
        rho, tension, a, r = map(float, row[1:])
        require(800 <= rho <= 1000 and 25 <= tension <= 40 and 5 <= r <= a <= 70)
        data[row[0]] = (rho*G/(tension*.001), a, r)
    require(len(data) == 2)

    print("oil,case,quantity,nominal,min_including_corners,max_including_corners")
    records = []
    for oil in sorted(data):
        beta, a, r = data[oil]
        v = 5*UL
        base = prediction(a, r, beta, v, 256)
        previous = prediction(a, r, beta, v, 128)
        delta = abs(base["fixed_deg"] - previous["fixed_deg"])
        check(delta < .001, "angle not resolved")
        print(f"{oil},mesh,abs_deg_128_to_256,{delta:.9g},,")
        records.append(base)
        for test in ("angle", "volume_tension"):
            corners = []
            for i, j in product((-1, 1), repeat=2):
                if test == "angle":
                    other = prediction(a+.5*i, r+.5*j, beta, v, 256)
                else:
                    other = prediction(a, r, beta/(1+.05*i), v*(1+.05*j), 256)
                corners.append(other)
            for k, nominal in base.items():
                values = [nominal] + [c[k] for c in corners]
                print(f"{oil},{test},{k},{nominal:.9g},{min(values):.9g},{max(values):.9g}")
    for k in records[0]:
        if k.endswith("_deg"):
            rms = sqrt(sum(row[k]**2 for row in records)/len(records))
            print(f"both,rms,{k},{rms:.9g},,")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--oils", action="store_true", help="read the two-row CSV from stdin")
    if parser.parse_args().oils:
        comparison()
    else:
        synthetic()
