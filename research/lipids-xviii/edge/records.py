"""Reproduce all synthetic edge comparisons. Edit settings here in a separate copy."""
import csv
from itertools import product
from math import fsum, pi
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parent))
from capillary import shape, fixed_volume, root, change_gap
from first import reach, ridge, coarsen, front
from hydrostatic import bridge

V, H, G, BODY = 39e-9, 200e-6, .030, 900*9.81
ANGLES = (85., 90., 95.)
STROKES = [199.98, 150., 150.03, 200., 250., 249.98, 200., 150.]


def shape_record(state):
    return dict(a_m=state.a, h_m=state.h, theta_deg=state.theta, gamma_N_m=state.gamma,
                volume_m3=state.volume, free_m2=state.free_area, middle_m=state.mid_radius,
                pressure_Pa=state.pressure, pressure_N=state.pressure_force,
                line_N=state.line_force, force_N=state.force, energy_J=state.energy(ANGLES[1]))


def shapes():
    for theta in (60, 75, 85, 89, 90, 90.8, 91, 94, 95, 96, 105, 115, 120):
        yield dict(case="static", **shape_record(fixed_volume(V, H, theta, G)))
    for theta in [85, 95]:
        yield dict(case="isolated_pair", **shape_record(fixed_volume(V/2, H, theta, G)))
    for gap in (200e-6, 400e-6):
        yield dict(case="scale_probe", **shape_record(fixed_volume(20e-9, gap, 80, .072)))


def gravities():
    for v, h, t, g in ([(V, H, angle, G) for angle in (85, 90, 90.8, 91, 95, 96)] +
                       list(product((38e-9, 40e-9), (199e-6, 201e-6), (94., 96.), (.029, .031)))):
        b = bridge(v, h, t, g, BODY)
        yield dict(dose_m3=v, h_m=h, theta_deg=t, gamma_N_m=g, weight_N_m3=BODY,
                   a_top_m=b.top_radius, a_bottom_m=b.bottom_radius, top_Pa=b.top_pressure,
                   upper_N=b.top_force, lower_reaction_N=b.bottom_reaction,
                   imbalance_N=b.imbalance)


def history():
    s = fixed_volume(V, H, ANGLES[1], G)
    yield dict(step=0, mode="start", dissipation_J=0., **shape_record(s))
    for i, h in enumerate(STROKES):
        s, mode, loss = change_gap(s, h*1e-6, V, *ANGLES)
        yield dict(step=i+1, mode=mode, dissipation_J=loss, **shape_record(s))


def loop(n):
    """Integrate external work by force quadrature, splitting at incipient slip."""
    if n % 2 or n < 2:
        raise ValueError("even panel count required")
    start = fixed_volume(V, 150e-6, ANGLES[2], G)
    loss = 0.
    old = start
    work = []
    for h in [250e-6, 150e-6]:
        new, mode, dissipated = change_gap(old, h, V, *ANGLES)
        if mode == "pin":
            raise ValueError("benchmark expects slip on each leg")
        event = root(lambda y: shape(old.a, y, new.theta, G).volume/V-1, old.h, h)
        for u, v, pin in [(old.h, event, True), (event, h, False)]:
            for i in range(n+1):
                y = u + (v-u)*(i/n)
                if pin:
                    angle = root(lambda t: shape(old.a, y, t, G).volume/V-1, 80., 100.)
                    s = shape(old.a, y, angle, G)
                else:
                    s = fixed_volume(V, y, new.theta, G)
                w = 1 if i in (0, n) else (4 if i % 2 else 2)
                work.append(-w*s.force*(v-u)/(3*n))
        loss += dissipated
        old = new
    if old != start:
        raise ArithmeticError("open cycle")
    return fsum(work), loss


def apertures():
    g = ridge()
    for case, grid, pitch, port in [
            ("sealed", g, 1e-4, None), ("internal", g, 1e-4, (7, 7)),
            ("blocked_port", g, 1e-4, (7, 4)), ("rotated", list(zip(*g)), 1e-4, None),
            ("coarse_false_path", coarsen(g), 2e-4, None),
            ("gate_100nm", ridge(1e-7), 1e-4, None), ("no_ridge", ridge(1e-6), 1e-4, None)]:
        a = reach(grid, pitch, port)
        yield dict(case=case, pitch_m=pitch, capacity_m3=a.volume, accessible_m3=a.accessible,
                   outlet=a.outlet)


def entrances():
    for closed, extra in [(False, 0.), (True, 0.), (True, 1e-12)]:
        for angle in [85., 89., 90., 91.]:
            s = front(1e-6, .5e-3, 1e-3, .1e-12, 100., angle, G, closed, dead=extra)
            yield dict(closed=closed, extra_m3=extra, angle_deg=angle,
                       threshold_Pa=s.threshold, drive_Pa=s.drive,
                       travel_m=s.travel, gas_gauge_Pa=s.gas_pressure, admitted_m3=s.admitted,
                       stop=s.stop)


def refinements():
    for n in (8, 16, 32, 64, 128):
        s = shape(.005, .0008, 60., G, n)
        mid = pi*s.mid_radius**2*s.pressure - 2*pi*s.mid_radius*G
        independent = bridge(V, H, 60., G, 0., n)
        ref = fixed_volume(V, H, 60., G, 64)
        weighed = bridge(V, H, 65., G, BODY, n)
        yield dict(n=n, rk_volume_m3=s.volume, rk_axial_error_N=abs(s.force-mid),
                   implicit_vs_rk_N=abs(ref.force-independent.top_force),
                   weighted_balance_error_N=abs(weighed.imbalance))


def checksums():
    for n in (4, 8, 16, 32):
        work, loss = loop(n)
        yield dict(panels=n, work_J=work, loss_J=loss, residual_J=work-loss)


SERIES = {'Angles': shapes, 'Gravity': gravities, 'Cycle': history, 'Paths': apertures,
          'Front': entrances, 'Mesh': refinements, 'Work': checksums}


def strings(data):
    return [{k: format(v, ".12g") if isinstance(v, float) else str(v)
             for k, v in row.items()} for row in data]


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit("Supply one new directory for results")
    out = Path(sys.argv[1])
    out.mkdir(exist_ok=False)
    for name, f in SERIES.items():
        rows = strings(f())
        with (out/(name + ".csv")).open("x", newline="", encoding="utf-8") as handle:
            writer = csv.DictWriter(handle, rows[0].keys(), lineterminator="\n")
            writer.writeheader()
            writer.writerows(rows)
