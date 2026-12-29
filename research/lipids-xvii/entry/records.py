"""Independent Lipids XVII entry controls, all hypothetical SI inputs."""
import csv
import math
import sys
from dataclasses import fields, replace
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from entry import Slit, Step, Surface, advance

ENERGY = [f.name for f in fields(Step) if f.name.endswith("_J")]
LABELS = ["case", "s", "dt_s", "applied_Pa", "x_m", "dose_left_m3", "gas_Pa",
          "inlet_Pa", "front_Pa", "liquid_N", "state", "moving_s", "sub_ulp_s",
          "max_volume_error_m3"] + ENERGY + ["residual_J"]
S = Slit()
BARRIER = Surface(95, 105, 115)


def stage(s, x, pressure, duration, dt):
    n = round(duration/dt)
    if n <= 0 or not math.isclose(dt*n, duration, rel_tol=1e-13):
        raise ValueError("require steps aligned with intervention")
    dose = s.total_m3-s.area*x
    max_error = 0.
    energy = [0.]*len(ENERGY)
    moved, unresolved = 0., 0.
    for _ in range(n):
        r = advance(s, x, pressure, dt)
        moved += r.moving_s
        if r.mode == "sub_ulp":
            unresolved += dt
        dose -= s.area*(r.x-x)
        x = r.x
        if not 0 <= x <= s.limit:
            raise ArithmeticError("invalid state")
        max_error = max(max_error, abs(dose+s.area*x-s.total_m3))
        if max_error > 2e-13*s.total_m3:
            raise ArithmeticError("volume residual")
        if abs(r.residual_J) > 1e-18:
            raise ArithmeticError("step work residual")
        for i, field in enumerate(ENERGY):
            energy[i] += getattr(r, field)
    work_error = energy[0] - math.fsum(energy[1:])
    pr = s.pressure(x, pressure)
    return [duration, dt, pressure, x, s.area*(s.limit-x), s.gas(x),
            *(pr if pr is not None else ["", "", ""]), r.mode, moved, unresolved,
            max_error, *energy, work_error]


def records():
    tests = [
        ("vented", S, 100),
        ("closed", replace(S, closed=True), 100),
        ("closed_extra", replace(S, closed=True, dead_m3=1e-6), 100),
        ("no_seed", replace(S, seed=0), 100),
        ("no_charge", replace(S, seed=0, total_m3=0), 100),
        ("twice_mu", replace(S, mu=.2), 100),
        ("half_gap", replace(S, gap=50e-6, seed=.002), 100),
        ("double_gap", replace(S, gap=200e-6, seed=.0005), 100),
        ("passive", replace(S, stiffness=0), 0),
        ("barrier", replace(S, top=BARRIER, bottom=BARRIER), 0),
        ("barrier_bias", replace(S, top=BARRIER, bottom=BARRIER), 10),
        ("one_wall", replace(S, top=BARRIER), 0),
        ("small_charge", replace(S, total_m3=2e-9), 100),
        ("passive_no_drag", replace(S, stiffness=0, line_drag=0), 0)]
    for label, slit, pressure in tests:
        for t in (.25, 2., 15.):
            yield [label, *stage(slit, slit.seed, pressure, t, .005)]
    x = S.seed
    for i, (p, t) in enumerate(((100, 15), (-175, 5), (-450, 20), (100, 15))):
        row = stage(S, x, p, t, .005)
        yield ["sequence_"+str(i), *row]
        x = row[3]
    for i in range(6):
        dt = .1/2**i
        yield ["refine", *stage(S, S.seed, 100, 15, dt)]
        sealed = replace(S, closed=True)
        yield ["refine_closed", *stage(sealed, S.seed, 100, .1, dt/16)]


if __name__ == "__main__":
    writer = csv.writer(sys.stdout, lineterminator="\n")
    writer.writerow(LABELS)
    for row in records():
        writer.writerow([format(v, ".13g") if isinstance(v, float) else v
                         for v in row])
