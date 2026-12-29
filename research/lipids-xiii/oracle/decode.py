"""Independently inspect MEM-1 recordings and their paired CSV tables.

Python 3.9+, standard library. See decode.md for conventions and tolerances.
Read-only. No Java classes, executable project content or input corrections.
"""
import argparse
import csv
from functools import lru_cache
import gzip
import hashlib
import io
import math
from pathlib import Path
import re
import struct

EXAMPLES = ("AtRest", "Cooling", "Cycles", "Memory", "Outflow", "Sealed", "Unload")
FIELDS = (
    "arm t_s steps height_mm volume_ml footprint_mm2 cm_z_mm min_C max_C mean_C "
    "peak_stress_Pa mean_p peak_p mean_mu_Pa retained_g crystal_g mobile_g receiver_g "
    "lower_origin_g upper_origin_g max_depth_mm mean_travel_mm heat_solid_J heat_tray_J "
    "thermal_J elastic_J stored_gravity_change_J plastic_heating_J load_work_J bath_loss_J "
    "pipe_loss_J tray_loss_J total_error_J mass_error_kg heat_removed_J film_J "
    "solid_steps_dt_max_s film_steps record_bytes checkpoint_sha256").split()
G = 9.81
DROP = .006


def check(ok, reason):
    if not ok:
        raise ValueError(reason)


def digest(block):
    return hashlib.sha256(block).digest()


def exact(source, count):
    data = source.read(count)
    check(len(data) == count, "truncated data")
    return data


def verified(block):
    check(len(block) >= 32 and digest(block[:-32]) == block[-32:], "checkpoint digest")
    return io.BytesIO(block[:-32])


def take(source, fmt):
    layout = struct.Struct(">"+fmt)
    return layout.unpack(exact(source, layout.size))


def text(source):
    # The plan and version identifiers are ASCII in the Java UTF records.
    return exact(source, take(source, "H")[0]).decode("ascii")


def plan_fields(line):
    tag, study, nodes, records, span, split, a, b = line.split()
    check(tag == "MEM-1" and study in ("COOL", "SEALED", "PRESS", "CYCLES", "MEMORY", "VALVE"),
          "unknown study")
    n, steps, seconds, fork = int(nodes), int(records), float(span), int(split)
    check(n >= 2 and steps >= 2 and 0 <= fork < steps and 1e-5 <= seconds/steps <= 60,
          "invalid resolution or time")
    check(study != "CYCLES" or fork > 0, "empty half-cycle")
    low, high = (0, 80) if study == "PRESS" else (10, 55)
    check(all(low <= float(k) <= high for k in (a, b)), "invalid controls")
    return study, n, steps, seconds, fork, float(a), float(b)


@lru_cache(maxsize=1)
def mesh(n):
    """Corner IDs of each 3D cell and basis gradients on the unit cube."""
    m = n+1
    offsets = tuple(x+y*m+z*m*m for z in range(2) for y in range(2) for x in range(2))
    vertices = []
    for k in range(n**3):
        root = k % n + (k//n % n)*m + (k//(n*n))*m*m
        vertices.append(tuple(root+offset for offset in offsets))
    gp = [(1-1/math.sqrt(3))/2, (1+1/math.sqrt(3))/2]
    basis = []
    for z in gp:
        for y in gp:
            for x in gp:
                rows = []
                for axis in range(3):
                    weights = []
                    for vertex in range(8):
                        value = 1.
                        for j, u in enumerate((x, y, z)):
                            upper = vertex & (1 << j)
                            if j == axis:
                                value *= 1 if upper else -1
                            else:
                                value *= u if upper else 1-u
                        weights.append(value)
                    rows.append(tuple(weights))
                basis.append(rows)
    return vertices, basis


def dot(a, b):
    return (a[0]*b[0]+a[1]*b[1]+a[2]*b[2]+a[3]*b[3]+a[4]*b[4]+a[5]*b[5]+a[6]*b[6]+a[7]*b[7])


def solid_geometry(n, disp, phase, strain, removed, thermal):
    """Use absolute coordinates and F_e. Check current volume, pressure and phase."""
    m, d = n+1, .020/n
    coords = [[u/d + (i//(m**axis) % m) for i, u in enumerate(disp[axis::3])]
              for axis in range(3)]
    check(all(z == 0 for z in coords[2][:m*m]), "base dislocation")
    vertices, basis = mesh(n)
    area = volume = elastic = moment = 0.
    peak = -math.inf
    temperatures = []
    for k, ids in enumerate(vertices):
        x, y, z = [[axis[i] for i in ids] for axis in coords]
        if k < n*n:
            a = math.fsum(x[i]*y[j]-y[i]*x[j] for i, j in ((0, 1), (1, 3), (3, 2), (2, 0)))
            check(a > 0, "base orientation")
            area += .5*a*d*d
        q = strain[k]
        lateral, axial = math.exp(-.5*q), math.exp(q)
        jac = psi = stress = 0.
        for r, s, t in basis:
            a, b, c = lateral*dot(x, r), lateral*dot(x, s), axial*dot(x, t)
            e, f, g = lateral*dot(y, r), lateral*dot(y, s), axial*dot(y, t)
            h, i, j = lateral*dot(z, r), lateral*dot(z, s), axial*dot(z, t)
            det = a*(f*j-g*i)-b*(e*j-g*h)+c*(e*i-f*h)
            check(det > 0, "nonpositive determinant")
            logj = math.log(det)
            zz = h*h+i*i+j*j
            jac += det
            psi += .5*(a*a+b*b+c*c+e*e+f*f+g*g+zz-3) - logj + 1.5*logj**2
            stress -= zz+3*logj-1
        f, out = phase[k], removed[k]
        check(0 <= out <= f <= 1 and jac/8 >= .3+.2*(1-out)-1e-12, "inventory or volume")
        mu = 1600-1550*f
        elastic += mu*psi*d**3/8
        volume += jac*d**3/8
        peak = max(peak, mu*stress/jac)
        moment += 900*d**3*(1-.2*out)*sum(z)*d/8
        temp = 15 + (thermal[k]-13.5e6*(f-out))/(9e5*(1-.2*out))
        b = 1-1550*psi/(8*13.5e6)
        err = temp+273.15 - b*(293.15+10*f)
        check(b > 0 and temp > -273.15 and (f == out or err >= -1e-9)
              and (f == 1 or err <= 1e-9), "phase interval")
        temperatures.append(temp)
    return max(coords[2])*d, volume, area, moment, elastic, peak, temperatures


def decode(block, plan, arm, clock, expected_steps):
    study, n = plan[:2]
    rig = verified(block)
    tag, pipe, nb, nf = take(rig, "idii")
    check(tag == 0x4d523101 and pipe >= 0 and nb > 0 and nf > 0 and 52+nb+nf == len(block),
          "rig header")
    body = verified(exact(rig, nb))
    tray = verified(exact(rig, nf))
    check(text(body) == "memory-Q1/1", "specimen version")
    (nn, gravity, step, drag, contact, memory, plastic, exported, fall,
     count, elapsed, supplied, magnitude, work, loss, estimate) = take(body, "i3dBB3dq6d")
    check((nn, gravity, step, drag, contact, memory) ==
          (n, G, 1., 1.6e7, 1, int(study != "MEMORY" or arm == 1)), "body controls")
    check(count == expected_steps and elapsed == clock and magnitude >= abs(supplied)
          and min(plastic, exported, fall, estimate) >= 0, "body time or ledger")
    cells = n**3
    disp = take(body, f"{3*(n+1)**3}d")
    energy, phase, strain, removed = [take(body, f"{cells}d") for _ in range(4)]
    check(not body.read(1), "extra body state")
    check(memory or (plastic == 0 and not any(strain)), "unexplained plasticity")
    ht, vol, area, moment, elastic, peak, temps = solid_geometry(
        n, disp, phase, strain, removed, energy)

    (marker, nx, ny, dx, rho, cp, offset, mu, conductance, at, heat, lift, diss,
     integral, abs_heat, film_steps, underflows) = take(tray, "iii12dqq")
    check((marker, nx, ny, dx, rho, cp, offset, mu, conductance) ==
          (0x47463101, 16, 16, .002, 900., 1000., 60000., 1., 100.), "tray controls")
    check(at == elapsed and min(lift, diss, integral, abs_heat, film_steps, underflows) >= 0,
          "film clock or ledger")
    lower = upper = enthalpy = pot = depth = xmoment = 0.
    for i in range(nx*ny):
        wall, l, r, e = take(tray, "B3d")
        mass = l+r
        check(wall == 0 and min(l, r) >= 0 and math.isfinite(e+mass) and
              (e == 0 if mass == 0 else (e/mass-offset)/cp > -273.15), "tray column")
        height = mass/(rho*dx*dx)
        lower += l
        upper += r
        enthalpy += e
        pot += .5*G*mass*height
        depth = max(depth, height)
        xmoment += mass*dx*(.5+i % nx)
    check(not tray.read(1), "extra film state")
    received = lower+upper
    if study != "COOL" and not (study == "VALVE" and arm):
        check(received == 0, "unexpected drainage")
    per_cell = .0072*.2/cells
    retained = .0072-per_cell*math.fsum(removed)
    crystal = per_cell*math.fsum(1-q for q in phase)
    mobile = per_cell*math.fsum(q-z for q, z in zip(phase, removed))
    expected_lower = per_cell*math.fsum(
        z*min(1, max(0, n*.5-i//(n*n))) for i, z in enumerate(removed))
    mass_error = received-per_cell*math.fsum(removed)
    material = max(abs(mass_error), abs(lower-expected_lower),
                   abs(upper-(per_cell*math.fsum(removed)-expected_lower)),
                   abs(received+crystal+mobile-.0072*.2))
    thermal = abs(exported+heat-enthalpy)
    mechanical = max(abs(lift-pot-diss), abs(pipe+lift-received*G*DROP-fall))
    stored = G*(moment-.0072*.010-received*DROP)+pot
    body_heat = math.fsum(energy)*(.02/n)**3
    balance = body_heat+elastic+stored+loss+diss+pipe+enthalpy-work-supplied-heat
    check(material < 1e-12 and thermal < 1e-8 and mechanical < 1e-10 and abs(balance) < 1e-8,
          "conservation")
    maximum_dt = min(.21*drag*(.02/n)**2/8000, .8*9e5*(.02/n)**2/14)
    row = [elapsed, count, ht*1e3, vol*1e6, area*1e6, moment/retained*1e3, min(temps), max(temps),
           math.fsum(temps)/cells, peak, math.fsum(strain)/cells, max(strain),
           1600-1550*math.fsum(phase)/cells, retained*1e3, crystal*1e3, mobile*1e3,
           received*1e3, lower*1e3, upper*1e3, depth*1e3,
           xmoment/received*1e3 if received else math.nan, supplied, heat, body_heat, elastic,
           stored, plastic, work, loss, pipe, diss, balance, mass_error, exported, enthalpy,
           maximum_dt, film_steps, len(block)]
    return row, (material, thermal, mechanical, abs(balance))


def compare(row, arm, block, expected):
    check(len(row) == len(FIELDS) == len(expected)+2, "column count")
    check(row[0] == "AB"[arm] and row[-1] == digest(block).hex(), "arm or state digest")
    for name, value, raw in zip(FIELDS[1:-1], expected, row[1:-1]):
        observed = float(raw)
        if name == "mean_travel_mm" and math.isnan(value):
            check(raw == "NaN", "empty tray centroid")
        elif name in ("t_s", "steps", "film_steps", "record_bytes"):
            check(value == observed, name)
        else:
            limit = (1e-12 if name == "mass_error_kg" else 1e-10 if name.endswith("_J")
                     else 1e-7 if name == "peak_stress_Pa" else 1e-9)
            check(math.isfinite(observed) and abs(observed-value) <= limit,
                  f"{name} expected {value} found {observed}")


def inspect(examples, tables, name):
    check(re.fullmatch("[a-zA-Z0-9_-]+", name), "use a filename stem")
    with gzip.open(examples/(name+".gmem"), "rb") as source, \
            (tables/(name+".csv")).open(encoding="utf-8", newline="") as stream:
        rows = csv.reader(stream, strict=True)
        check(next(rows, None) == FIELDS, "table header")
        check(text(source) == "MEMORY-1", "unknown archive")
        line = text(source)
        plan = plan_fields(line)
        project = examples/(name+".gexp")
        if project.is_file():
            check(plan_fields(project.read_text(encoding="ascii")) == plan, "plan disagreement")
        study, n, steps, seconds, fork = plan[:5]
        length = 52+6556+13+4+106+8*(3*(n+1)**3+4*n**3)+32
        check(length < 2**31, "unrepresentable Java block length")
        dt_max = min(.21*1.6e7*((.02/n)*(.02/n))/8000, .8*9e5*((.02/n)*(.02/n))/14)
        chain = digest(line.encode("ascii"))
        maxima = (0.,)*4
        clock, solver_steps = 0., 0
        for i in range(steps+1):
            if i:
                span = i*seconds/steps-(i-1)*seconds/steps
                parts = math.ceil(span/.25)
                for _ in range(parts):
                    clock += span/parts
                    solver_steps += math.ceil(span/parts/dt_max)
            shared = study in ("PRESS", "CYCLES", "SEALED", "COOL") and i <= fork
            pair = []
            for side in (0, 1):
                if side and shared:
                    block = pair[0]
                else:
                    check(take(source, "i")[0] == length, "unexpected checkpoint length")
                    block = exact(source, length)
                pair.append(block)
                try:
                    expected, residuals = decode(block, plan, side, clock, solver_steps)
                    compare(next(rows, []), side, block, expected)
                except ValueError as error:
                    raise ValueError(f"{name} {i} arm {'AB'[side]}: {error}") from error
                maxima = tuple(map(max, maxima, residuals))
            chain = digest(chain+digest(pair[0])+digest(pair[1]))
            check(chain == exact(source, 32), "history fingerprint")
        check(not source.read(1) and next(rows, None) is None, "extra data")
        print(name, 2*(steps+1), *(f"{x:.7g}" for x in maxima))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("examples", type=Path)
    parser.add_argument("tables", type=Path)
    parser.add_argument("names", nargs="*", help="optional paired filename stems")
    args = parser.parse_args()
    print("example records max_material_kg max_transfer_J max_gravity_J max_total_J")
    for name in args.names or EXAMPLES:
        inspect(args.examples, args.tables, name)
