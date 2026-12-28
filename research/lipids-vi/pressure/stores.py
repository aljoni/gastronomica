"""Exact piecewise pulse response of two positive, isothermal hydraulic stores (SI)."""

from math import exp, expm1, fsum, isfinite, sqrt
from typing import NamedTuple


class Parameters(NamedTuple):
    cs: float                 # m^3/Pa, primary compliance
    cr: float                 # m^3/Pa, receiver compliance
    g: float                  # m^3/(Pa s), series path
    h: float                  # m^3/(Pa s), baseline outlet

    def rates(self, outlet):
        if not (all(x > 0 and isfinite(x) for x in self)
                and outlet >= 0 and isfinite(outlet)):
            raise ValueError("invalid fixture")
        return self.g / self.cs, self.g / self.cr, outlet / self.cr


# Hypothetical fixture settings. See README, including units and provenance.
BASE = Parameters(48e-6 / 12000, 12e-6 / 2000, 2e-10, 5e-10)
R_ADD = 6e9                   # Pa s/m^3
PULSES = {0: 3e-6, 60: 1.5e-6}
END = 180


def require(ok, detail):
    if not ok:
        raise ArithmeticError(detail)


def outlet(par, design, start, resistance=R_ADD):
    if design == "open":
        return par.h
    if design == "relative":
        return .25 * par.h
    if design == "series" and 0 <= resistance < float("inf"):
        return 1 / (1 / par.h + resistance)
    if design == "hold":
        return 0 if 30 <= start < 60 else par.h
    if design == "sealed":
        return 0
    raise ValueError("unknown boundary or invalid resistance")


class Balance(NamedTuple):
    x: float = 0               # primary excess volume
    y: float = 0               # receiver excess volume
    z: float = 0               # cumulative volume delivered
    heat: float = 0            # dissipation, exported to thermostat


def energy(par, state):
    return .5 * (state.x ** 2 / par.cs + state.y ** 2 / par.cr)


def interval(par, state, h, t):
    """Integrate volumes and actual dissipation quadratures over a constant outlet."""
    if not t > 0 or not isfinite(t) or not all(v >= 0 and isfinite(v) for v in state):
        raise ValueError("invalid duration or stock")
    a, c, b = par.rates(h)
    split = sqrt((a - c - b) ** 2 + 4 * a * c)
    f = (a + c + b + split) / 2
    w = a * b / f
    x, y, z, heat = state
    dx = -a * x + c * y
    slow_x = (dx + f * x) / split
    slow_y = (-dx - b * y + f * y) / split
    fast_x, fast_y = x - slow_x, y - slow_y
    e, r = exp(-w * t), exp(-f * t)

    def integral(rate):
        return -expm1(-rate * t) / rate if rate else t

    def norm2(left, right):
        return fsum((left ** 2 * integral(2 * w),
                     right ** 2 * integral(2 * f),
                     2 * left * right * integral(w + f)))

    slow_q, fast_q = slow_y / par.cr, fast_y / par.cr
    d = par.g * norm2(slow_x / par.cs - slow_q, fast_x / par.cs - fast_q)
    d += h * norm2(slow_q, fast_q)
    dz = b * fsum((slow_y * integral(w), fast_y * integral(f)))
    res = Balance(slow_x * e + fast_x * r, slow_y * e + fast_y * r,
                  z + dz, heat + d)
    require(min(res) >= 0 and isfinite(sum(res)) and d >= 0 and dz >= 0,
            "nonphysical exact step")
    return res


def rk4(par, state, h, duration, step):
    """Independent direct pressure-law integration to verify the modal solution."""
    n = round(duration / step)
    require(n * step == duration and step > 0, "misaligned step")

    def rhs(stock):
        x, y, _, _ = stock
        p, q = x / par.cs, y / par.cr
        link, out = par.g * (p - q), h * q
        return -link, link - out, out, link * (p - q) + out * q

    def stage(k, t):
        return [v + t * slope for v, slope in zip(state, k)]

    for _ in range(n):
        k1 = rhs(state)
        k2 = rhs(stage(k1, step / 2))
        k3 = rhs(stage(k2, step / 2))
        k4 = rhs(stage(k3, step))
        state = Balance(*(v + step * (i + 2 * j + 2 * k + l) / 6
                          for v, i, j, k, l in zip(state, k1, k2, k3, k4)))
        require(min(state) >= 0 and isfinite(sum(state)), "invalid RK step")
    return state


class Reading(NamedTuple):
    time_s: int
    injected_m3: float
    primary_m3: float
    receiver_m3: float
    caught_m3: float
    primary_Pa: float
    receiver_Pa: float
    work_J: float
    stored_J: float
    dissipated_J: float
    residual_m3: float
    residual_J: float


def record(par, design, sample=2, resistance=R_ADD, step=None):
    """Report after each scheduled impulse. Never infer sink volume by balance."""
    if not (isinstance(sample, int) and sample > 0 and 30 % sample == 0):
        raise ValueError("sample must align with gate")
    state = Balance()
    par.rates(par.h)
    supplied = work = 0
    for t in range(0, END + 1, sample):
        if t:
            h = outlet(par, design, t - sample, resistance)
            if step is None:
                state = interval(par, state, h, sample)
            else:
                state = rk4(par, state, h, sample, step)
        dv = PULSES.get(t, 0)
        work += dv * (state.x + dv / 2) / par.cs
        supplied += dv
        state = state._replace(x=state.x + dv)
        stored = energy(par, state)
        vr = fsum(state[:3]) - supplied
        er = stored + state.heat - work
        require(abs(vr) < 1e-16 and (step is not None or abs(er) < 1e-13),
                "balance failure")
        yield Reading(t, supplied, *state[:3], state.x / par.cs, state.y / par.cr,
                      work, stored, state.heat, vr, er)


def coefficients(par, h):
    a, c, b = par.rates(h)
    return a + c + b, a * b


def recover(open_pair, series_pair, resistance):
    """Structural inverse for noise-free transfer coefficients."""
    s0, d0 = open_pair
    s1, d1 = series_pair
    if not (s0 > s1 > 0 and d0 > d1 > 0 and resistance > 0):
        raise ValueError("independent calibrated series resistance required")
    r = d1 / d0
    h = (1 / r - 1) / resistance
    b = (s0 - s1) / (1 - r)
    a = d0 / b
    c = s0 - a - b
    if c <= 0:
        raise ValueError("no physical path")
    cr = h / b
    return Parameters(c * cr / a, cr, c * cr, h)


def twins(par):
    """Scale and shape alternatives with identical collection under open flow."""
    a, c, b = par.rates(par.h)
    cr = par.h / a
    return {"reference": par, "scale": Parameters(*(v / 2 for v in par)),
            "shape": Parameters(c * cr / b, cr, c * cr, par.h)}


def drive_partition():
    """Same excess-volume forcing, distinct material and boundary work ledgers.

    The two sources are simultaneous within each pulse. Each supplies a
    constant fraction of the increment at each pressure during that pulse.
    """
    initial = 10e-6
    for row in record(BASE, "hold"):
        for fraction in (0., .5, 1.):
            supplied = row.injected_m3 * fraction
            relaxed = initial - (row.injected_m3 - supplied)
            liquid = fsum((initial, supplied, -row.receiver_m3, -row.caught_m3))
            pressure = (liquid-relaxed)/BASE.cs
            fluid_work = row.work_J * fraction
            actuator_work = row.work_J * (1-fraction)
            require(min(liquid, relaxed) > 0 and abs(pressure-row.primary_Pa) < 1e-9,
                    "volume drive")
            stored = .5*((liquid-relaxed)*pressure + row.receiver_m3*row.receiver_Pa)
            require(abs(stored + row.dissipated_J - fluid_work - actuator_work) < 1e-13,
                    "work partition")
            if row.time_s in (0, 30, 60, 90, 180):
                yield (row.time_s, fraction, supplied, liquid, relaxed, pressure,
                       row.caught_m3, row.receiver_m3, fluid_work, actuator_work)
