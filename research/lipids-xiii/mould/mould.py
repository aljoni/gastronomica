"""Guided-cylinder preparation test. Python 3.9+, no third-party imports.

See Plan.md for the question and README.md for equations and limits.
The cylinder uses the closed-port energy and evolution law of MemoryBody
in one homogeneous deformation mode. No data are imported or fitted.
"""
import csv
from dataclasses import dataclass, replace
from math import copysign, exp, expm1, isfinite, log, log1p, pi
from pathlib import Path
import sys

R, H = .010, .020
A = pi*R*R
V, RHO = A*H, 900.
CV, L = RHO*1000, RHO*15000
ETA, GAMMA, HC = 30000., 1.6e7, 100.
T0, TS, WIDTH, SOFTEN = 288.15, 293.15, 10., 1550.
PREP = (("A", 0, False), ("B", 100, False), ("C", 20, False), ("D", 200, False),
        ("B+", 100, True), ("C+", 20, True), ("D+", 200, True))
GRIDS = (4, 8, 16, 32, 64)
CHECK = (0, 30, 210, 450)


def require(test, message):
    if not test:
        raise ArithmeticError(message)


def phi(x):
    return expm1(x) + .5*expm1(-2*x)


def drive(x, mu):
    return mu*(expm1(x) - expm1(-2*x))


def drag(q):
    return GAMMA*(H**2*exp(-2*q)/3 + R**2*exp(q)/8)


def transition(w):
    b = 1-SOFTEN*w/L
    require(b > 0, "Nonpositive phase slope")
    return b


@dataclass
class State:
    q: float = 0.      # positive log compression
    p: float = 0.      # signed internal log compression
    t: float = 15.     # degrees Celsius
    f: float = 0.      # liquid fraction of the active component
    work: float = 0.   # accumulated work per reference volume
    heat: float = 0.   # net thermostat heat per reference volume
    loss: float = 0.   # external drag per reference volume
    plastic: float = 0.  # stored-to-thermal conversion per reference volume
    peak: float = 0.   # maximum absolute first-law imbalance, J

    def internal(self):
        return CV*(self.t-15) + L*self.f + (1600-SOFTEN*self.f)*phi(self.q-self.p)

    def check(self):
        residual = V*(self.internal()+self.loss-self.work-self.heat)
        require(isfinite(residual) and abs(residual) < 1e-8, "First-law imbalance")
        require(0 <= self.f <= 1 and self.t > -273.15, "Phase or temperature")
        self.peak = max(self.peak, abs(residual))

    def step(self, dt, memory, fixed=None, free=None, fixed_area=False):
        require(dt > 0 and (fixed is None) != (free is None), "Specify one control")
        q, p, f = self.q, self.p, self.f
        mu = 1600-SOFTEN*f
        if fixed is None:
            pressure, bath = free
            speed = (pressure*exp(-q)-drive(q-p, mu))/drag(q)
            new_q = q+dt*speed
            work = pressure*(exp(-q)-exp(-new_q))
            drag_out = work-mu*(phi(new_q-p)-phi(q-p))
            require(drag_out >= .05*drag(q)*dt*speed**2-1e-10, "Refine time step")
            self.loss += drag_out
        else:
            new_q, new_t = fixed
            work = mu*(phi(new_q-p)-phi(q-p))
        self.work += work
        self.q = new_q
        y = drive(new_q-p, mu)
        threshold = 200*(1-f)+20*f
        if memory and abs(y) > threshold:
            self.p = p + dt*(y-copysign(threshold, y))/ETA
        w = phi(new_q-self.p)
        converted = mu*(phi(new_q-p)-w)
        require(converted >= threshold*abs(self.p-p)-1e-10, "Plastic increment")
        self.plastic += converted
        b = transition(w)
        if fixed is not None:
            # A prescribed temperature is a thermostat, with signed heat.
            absolute = new_t+273.15
            self.f = (0. if absolute <= b*TS else 1. if absolute >= b*(TS+WIDTH)
                      else (absolute/b-TS)/WIDTH)
            self.heat += CV*(new_t-self.t)+(L-SOFTEN*w)*(self.f-f)-converted
            self.t = new_t
        else:
            # Mixed node, new projected basal area, frozen phase before flux.
            thermal = self.t+converted/CV
            heat = dt*HC/H*(1. if fixed_area else exp(new_q))*(bath-thermal)
            self.heat += heat
            available = CV*(thermal-15)+L*f*b+heat
            lo, width = CV*(b*TS-T0), b*(CV*WIDTH+L)
            self.f = (0. if available <= lo else 1. if available >= lo+width
                      else (available-lo)/width)
            self.t = 15+(available-self.f*b*L)/CV
        self.check()

    def physics(self):
        return self.q, self.p, self.t, self.f

    def summary(self):
        return (1e3*H*exp(-self.q), 1e6*A*exp(self.q), self.t, self.f, self.p,
                (1600-SOFTEN*self.f)*phi(self.q-self.p)*V,
                drive(self.q-self.p, 1600-SOFTEN*self.f)*exp(self.q),
                self.work*V, self.heat*V, self.loss*V, self.plastic*V, self.peak)


def prepare(rate, memory, cooldown, actuated):
    s = State()
    compression = -log(.75) if actuated else 0.
    if cooldown:
        stages = ((200-cooldown, 0., 15.), (40, 0., 40.), (20, compression, 40.),
                  (60, compression, 40.), (cooldown, compression, 15.),
                  (20, 0., 15.), (20, 0., 15.))
    else:
        stages = ((360, 0., 15.),)
    require(sum(d for d, _, _ in stages) == 360, "Preparation duration")
    for duration, end_q, end_t in stages:
        begin, start = s.q, s.t
        for i in range(1, duration*rate+1):
            a = i/(duration*rate)
            target = begin+(end_q-begin)*a, start+(end_t-start)*a
            s.step(1/rate, memory, fixed=target)
    require((s.q, s.t, s.f) == (0., 15., 0.), "External match")
    if not actuated or not memory:
        require(s.p == 0., "Null preparation")
    return s


def test_history(s, rate, memory, fixed_area=False):
    result = {0: replace(s)}
    elapsed = 0
    for duration, pressure, bath in ((30, 0., 15.), (180, 40., 55.), (240, 0., 15.)):
        for _ in range(duration*rate):
            s.step(1/rate, memory, free=(pressure, bath), fixed_area=fixed_area)
        elapsed += duration
        result[elapsed] = replace(s)
    return result


def limits():
    # Cold, subyield dead load. Equilibrium under 40 Pa, with u = exp(q).
    lo, hi = 1., 2.
    for _ in range(60):
        u = (lo+hi)/2
        if u*u-1/u < 40./1600:
            lo = u
        else:
            hi = u
    s = State()
    for _ in range(60*16):
        s.step(1/16, True, free=(40., 15.))
    require(abs(s.q-log(lo)) < 1e-12 and s.p == 0, "Steady dead load")
    print(f"Steady dead-load q {s.q:.12g}, reference {log(lo):.12g}")

    # Uniform single-phase temperature below onset.
    exact = 19-4*exp(-100*HC/(H*CV))
    last = None
    errors = []
    for rate in GRIDS:
        s = State()
        for _ in range(100*rate):
            s.step(1/rate, True, free=(0., 19.))
        err = abs(s.t-exact)
        require(s.q == s.p == s.f == 0 and
                (last is None or 1.9 < last/err < 2.1), "Thermal limit")
        errors.append(err)
        last = err
    print("Uniform heating errors K", *(f"{x:.6g}" for x in errors))
    for cool in (20, 100, 200):
        s = prepare(16, True, cool, False)
        require(abs(s.heat*V) < 1e-10 and s.plastic == s.work == 0., "Closed thermal cycle")


def run(folder):
    limits()
    rows, refinement = [], []
    previous = None
    for rate in GRIDS:
        states = {}
        for memory in (False, True):
            for label, cool, actuated in PREP:
                s = prepare(rate, memory, cool, actuated)
                results = test_history(s, rate, memory)
                for sec, sample in results.items():
                    key = (memory, label, sec)
                    if not actuated or not memory:
                        reference = states.get((memory, "A", sec), sample)
                        require(reference.physics() == sample.physics(), "Null response")
                    states[key] = sample
                    rows.append((rate, int(memory), label, sec, *sample.summary()))
        peak = max(sample.peak for sample in states.values())
        print(f"{rate:2d} steps/s, max residual {peak:.8g} J")
        if previous:
            for sec in CHECK:
                selected = [key for key in states if key[-1] == sec]
                diff = [max(abs(states[k].summary()[i]-previous[k].summary()[i])
                            for k in selected) for i in (0, 1, 2, 3, 4, 8, 10)]
                refinement.append((rate//2, rate, sec, *diff))
        previous = states

    # Secondary, post hoc contact comparison. Preserve primary results.
    secondary = []
    for rate in GRIDS+(128,):
        for fixed_area in (False, True):
            histories = {}
            for label, cool, actuated in PREP:
                if actuated or label == "A":
                    s = prepare(rate, True, cool, actuated)
                    histories[label] = test_history(s, rate, True, fixed_area)
            for arm, control in (("B+", "A"), ("C+", "D+"), ("B+", "D+")):
                for t in CHECK:
                    left, right = histories[arm][t].summary(), histories[control][t].summary()
                    diff = [left[i]-right[i] for i in (0, 1, 2, 3, 4, 10)]
                    secondary.append((rate, int(fixed_area), arm, control, t, *diff))

    def save(name, headings, records):
        with (folder/name).open("w", encoding="utf-8", newline="") as stream:
            out = csv.writer(stream, lineterminator="\n")
            out.writerow(headings.split())
            out.writerows(records)

    save("mould.csv", "steps_s memory arm elapsed_s height_mm area_mm2 temperature_C phase "
         "p elastic_J holding_nominal_Pa work_J heat_J drag_J plastic_J max_abs_residual_J", rows)
    save("contrast.csv", "steps_s reference_area arm control elapsed_s height_mm area_mm2 "
         "temperature_K phase p plastic_J", secondary)
    save("refinement.csv", "coarse_steps_s fine_steps_s elapsed_s height_mm area_mm2 "
         "temperature_K phase p heat_J plastic_J", refinement)


if __name__ == "__main__":
    require(len(sys.argv) == 2, "Usage: python3 -IB mould.py new-directory")
    output = Path(sys.argv[1])
    output.mkdir()
    run(output)
