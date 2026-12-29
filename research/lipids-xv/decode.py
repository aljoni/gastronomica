"""Independently inspect ISLE-1 recordings and their paired CSV tables.

Python 3.9+, standard library. See Verification.md for conventions and tolerances.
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
from typing import NamedTuple
import struct

EXAMPLES = ("Again", "Barrier", "Branch", "Cold", "Contact", "Freeze", "Gradient", "Island", "Press",
            "Gate", "Tilt", "Turn")
FIELDS = (
    "arm t_s steps height_mm volume_ml footprint_mm2 cm_z_mm min_C max_C mean_C "
    "peak_stress_Pa mean_p peak_p mean_mu_Pa retained_g crystal_g mobile_g receiver_g "
    "lower_origin_g upper_origin_g max_depth_mm cm_x_mm body_in_J film_in_J "
    "body_thermal_J elastic_J gravity_change_J plastic_heating_J load_work_J drag_loss_J "
    "link_loss_J film_loss_J total_error_J mass_error_kg heat_removed_J film_J "
    "dt_limit_s film_steps record_bytes plate_C plate_J heater_J air_J compensation_J "
    "tilt_work_J ax_m_s2 ay_m_s2 film_mobile_g film_frozen_g cm_y_mm lower_x_mm upper_x_mm "
    "area1_mm2 area10_mm2 extent1_mm extent10_mm mean_density_kg_m3 lower_error_kg upper_error_kg "
    "underflows east_mg north_mg west_mg south_mg first_s perimeter_mm wall_work_J swept_mg locked_s min_plate_C max_plate_C ring1 ring10 checkpoint_sha256").split()
G = 9.81
SHARED = ("TURN", "REVERSE", "COOL")


class Previous(NamedTuple):
    potential: tuple
    body_moment: tuple
    film_moment: tuple
    body_tilt: float
    film_tilt: float
    elapsed: float
    heater: float
    air: float
    removed: tuple
    plastic: float
    dissipation: float
    link: float
    film_steps: int
    underflows: int
    first: float
    locked: float
    swept: float
    sides: tuple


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
    tag, study, nodes, records, span, split, a, b, side, rate, mu = line.split()
    check(0<=float(rate)<=4 and .5<=float(mu)<=2,"transfer inputs")
    check(tag == "ISLE-1" and study in ("FIRST", "TURN", "REVERSE", "COOL", "REHEAT",
                                       "FREEZE", "CONTACT", "PORT", "OBSTACLE", "COLD", "HEAT", "LOAD"),
          "unknown study")
    n, steps, seconds, fork, m = int(nodes), int(records), float(span), int(split), int(side)
    check(n >= 2 and m >= 12 and m % 6 == 0 and steps >= 2 and 0 <= fork < steps
          and 1e-5 <= seconds/steps <= 60, "invalid resolution or time")
    check(study != "REHEAT" or 0 < 2*fork < steps, "reheat timing")
    low, high = (-5, 5) if study in ("TURN", "REVERSE") else (10, 55)
    check(10 <= float(a) <= 55 and low <= float(b) <= high, "invalid controls")
    return study, n, steps, seconds, fork, float(a), float(b), m


def actuation(plan, arm, k):
    study, n, steps, seconds, fork, first, second, m = plan
    bath = first
    if study == "COLD" and arm == 0:
        bath = 15
    elif study not in ("TURN", "REVERSE") and k > fork:
        if not (study == "COOL" and arm == 0 or study == "REHEAT" and arm == 1 and k > 2*fork):
            bath = second
    angle = 3 if study in ("REVERSE", "OBSTACLE") else 0
    if study in ("TURN", "REVERSE") and k > fork and arm == 1:
        angle = second
    return bath, G*math.sin(math.radians(angle)) if k else 0.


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
    for i, (x, y, z) in enumerate(zip(*coords)):
        check(-.020 <= x*d and -.010 <= y*d <= .030 and z >= 0, "outside support")
        for j, a in enumerate((x,y)):
            check(abs(a*d-(disp[0]+(.02-2*disp[0])*(i//(m**j)%m)/n))<1e-14,"square dilation")
    vertices, basis = mesh(n)
    area = volume = elastic = 0.
    moment = [0., 0., 0.]
    peak = -math.inf
    temperatures = []
    for k, ids in enumerate(vertices):
        x, y, z = [[axis[i] for i in ids] for axis in coords]
        if k < n*n:
            a = math.fsum(x[i]*y[j]-y[i]*x[j] for i, j in ((0, 1), (1, 3), (3, 2), (2, 0)))
            check(a > 0, "base orientation")
            area += .5*a*d*d
        # Positive symmetric part of the total gradient at all eight corners.
        for v in range(8):
            xx, yx, zx = (r[v | 1]-r[v & 6] for r in (x, y, z))
            xy, yy, zy = (r[v | 2]-r[v & 5] for r in (x, y, z))
            xz, yz, zz = (r[v | 4]-r[v & 3] for r in (x, y, z))
            a, b, c = .5*(xy+yx), .5*(xz+zx), .5*(yz+zy)
            check(xx > 0 and xx*yy > a*a and
                  xx*yy*zz + 2*a*b*c > xx*c*c + yy*b*b + zz*a*a, "non-monotone corner")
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
        weight = 900*d**3*(1-.2*out)*d/8
        for axis, r in enumerate((x, y, z)):
            moment[axis] += weight*sum(r)
        temp = 15 + (thermal[k]-13.5e6*(f-out))/(9e5*(1-.2*out))
        b = 1-1550*psi/(8*13.5e6)
        err = temp+273.15 - b*(293.15+10*f)
        check(b > 0 and temp > -273.15 and (f == out or err >= -1e-9)
              and (f == 1 or err <= 1e-9), "phase interval")
        temperatures.append(temp)
    return max(coords[2][-m*m:])*d, volume, area, moment, elastic, peak, temperatures


def product(left, right):
    return math.fsum(a*b for a, b in zip(left, right))


def centroid(moment, kg):
    return moment*1000/kg if kg > 0 else math.nan


def sizes(n, m):
    nb = 2+len("island-Q1/1")+4+130+8*(3*(n+1)**3+4*n**3)+32
    nf = 108+40*m*m+32
    return nb, nf, 128+nb+nf+16*m*m


def decode(block, plan, arm, clock, expected_steps, k, previous):
    study, n, _, _, _, _, _, m = plan
    bath, expected_ax = actuation(plan, arm, k)
    rig = verified(block)
    tag, compensate, nb, nf, heater, air, other, link, first, locked = take(rig, "4i6d")
    sides=take(rig,"4d")
    check(tag == 0x49535201 and compensate == 0 and (nb, nf, len(block)) == sizes(n, m),
          "rig header")
    check(min(sides)>=0 and other == 0 and link >= 0 and
          math.isfinite(heater+air+link), "plate ledger")
    body = verified(exact(rig, nb))
    film = verified(exact(rig, nf))
    surface=take(rig,f"{2*m*m}d")
    plates=surface[::2]
    check(min(plates)>=10 and max(plates)<=55 and all(math.isfinite(x) and x>=0 for x in surface) and max(plates)<=55,"surface")
    plate=math.fsum(plates)/(m*m)
    plate_heat=12*(plate-15)
    check(not rig.read(1) and text(body) == "island-Q1/1", "specimen version")
    (nn, gravity, step, drag, contact, memory, ax, ay, body_tilt, plastic, exported, fall,
     count, elapsed, supplied, magnitude, work, loss, estimate) = take(body, "i3dBB6dq6d")
    check((nn, gravity, step, drag, contact, memory) ==
          (n, G, 1., 1.6e7, int(study != "CONTACT" or arm == 1), 1), "body controls")
    check(abs(ax-expected_ax) < 1e-14 and ay == 0 and ax*ax <= 1, "unexpected tilt")
    potential = (-ax, -ay, math.sqrt(G*G-ax*ax-ay*ay))
    check(count == expected_steps and elapsed == clock and magnitude >= abs(supplied)
          and (work==0 or study=="LOAD" and arm) and min(plastic, exported, estimate) >= 0 and
          math.isfinite(magnitude+loss+plastic+exported+fall+estimate+body_tilt), "body ledger")
    cells = n**3
    disp = take(body, f"{3*(n+1)**3}d")
    energy, phase, strain, removed = [take(body, f"{cells}d") for _ in range(4)]
    check(not body.read(1), "extra body state")
    check(all(math.isfinite(a) for field in (disp, energy, phase, strain, removed)
              for a in field), "nonfinite state")
    if study=="LOAD" and arm:
        # Integrate z displacement over the loaded half in material coordinates.
        expected_work=0.
        for i in range(n//2,n):
            start=max(0,n*.5-i)
            for j in range(n):
                for b in (0,1):
                    a=n*(n+1)**2+(j+b)*(n+1)+i
                    uz,vz=disp[3*a+2],disp[3*(a+1)+2]
                    expected_work-=15*(.02/n)**2*((1-start)*uz+.5*(1-start**2)*(vz-uz))
        check(abs(work-expected_work)<1e-12,"half-load work")
    for i, out in enumerate(removed):
        if out == 0:
            continue
        row = i//n % n
        check(min(row,n-1-row,i%n,n-1-i%n)*4 < n and not (study == "FIRST" and not arm), "inaccessible source")
        if study == "PORT" and arm == 0:
            check((1+i % n)*4 > 3*n, "not east")
    ht, vol, area, body_moment, elastic, peak, temps = solid_geometry(
        n, disp, phase, strain, removed, energy)

    (marker, nx, flags, fx, fy, at, heat, lift, film_tilt, diss, film_steps,
     underflows) = take(film, "3i7d2q")
    freeze = study != "FREEZE" or arm == 1
    obstacle = study == "OBSTACLE" and arm == 1
    check((marker, nx, flags, fx, fy) == (0x49534601, m, freeze+2*obstacle, ax, ay),
          "film controls")
    check(at == elapsed and min(diss, film_steps, underflows) >= 0
          and math.isfinite(diss+heat+lift+film_tilt), "film clock or ledger")
    lower = upper = enthalpy = depth = xlo = xhi = liquid = solid = 0.
    film_moment = [0., 0., 0.]
    h1 = h10 = front1 = front10 = 0
    dx = .060/m
    left,wall,swept=take(film,"3d")
    check(left==disp[0] and 0<=locked<=clock+1e-8 and swept>=0 and abs(area-(.020-2*left)**2)<1e-14,"wall")
    heights=[0.]*(m*m)
    def segment(i):
        start=-.020+i*dx
        a,b=max(start,left),min(start+dx,.02-left)
        return start+dx/2, max(0,b-a)/dx,(a+b)/2
    def ring(limit):
        todo=[m*m//2+m//2]
        seen=set(todo)
        for j in todo:
            if j%m in (0,m-1) or j//m in (0,m-1):
                return 0
            for r in (j-m,j,j+m):
                for i in (r-1,r,r+1):
                    if heights[i]<limit and i not in seen:
                        seen.add(i)
                        todo.append(i)
        return 1
    for i in range(m*m):
        l, r, u, v, e = take(film, "5d")
        mass = (l+r)+(u+v)
        check(min(l, r, u, v) >= 0 and math.isfinite(e+mass), "negative or nonfinite film")
        if mass == 0:
            check(e == 0, "empty film with heat")
            continue
        ix, iy = i % m, i//m
        check(not (obstacle and ix>=5*m//6 and m//2<=iy<2*m//3), "blocked cell")
        x0,sx,xc=segment(ix)
        y0,sy,yc=segment(iy)
        access=1-sx*sy
        check(access>0,"overlap")
        height = mass/(900*dx*dx*access)
        heights[i]=height
        extent=max(abs(ix+.5-m/2),abs(iy+.5-m/2))+.5
        check(height <= .010*(1+1e-14), "deep film")
        # Recover T from the two recorded phase weights, then test the film law.
        temp = 15+(e/mass-75000*((l+r)/mass))/1000
        check(temp > -273.15 and math.isfinite(temp), "film temperature")
        if freeze:
            h = e/mass
            share = 0. if h <= 5000 else 1. if h >= 80000 else (h-5000)/75000
            check(abs((l+r)/mass-share) < 2e-12, "film phase mismatch")
        else:
            check(u+v == 0, "solid inventory under liquid-only law")
        x,y=(x0-sx*sy*xc)/access,(y0-sx*sy*yc)/access
        lower += l+u
        upper += r+v
        xlo += x*(l+u)
        xhi += x*(r+v)
        liquid += l+r
        solid += u+v
        enthalpy += e
        film_moment[0] += mass*x
        film_moment[1] += mass*y
        film_moment[2] += mass*.5*height
        depth = max(depth, height)
        if height >= 1e-6:
            h1 += access
            front1 = max(front1, extent)
        if height >= 1e-5:
            h10 += access
            front10 = max(front10, extent)
    check(not film.read(1), "extra film state")
    received = lower+upper
    if study=="PORT" and arm==0:
        check(not any(sides[1:]),"non-east source")
    if previous:
        check((previous.first<0 or first==previous.first) and locked>=previous.locked and
              swept>=previous.swept and all(x>=y for x,y in zip(sides,previous.sides)),"contact history")
    prior = Previous(potential, tuple(body_moment), tuple(film_moment), body_tilt, film_tilt,
                     elapsed, heater, air, removed, plastic, diss, link, film_steps, underflows, first, locked, swept, sides)
    if k == 0:
        check(not any(disp+energy+phase+strain+removed) and not any(
            (heater, air, plate_heat, received, film_tilt, body_tilt, plastic, exported, fall,
             film_steps, underflows, link, loss, estimate, magnitude, diss, heat, lift)),
             "initial conditions")
        source_error = tilt_error = 0.
    else:
        # The orientation changes before mass moves. Evaluate both pieces on the prior state.
        change = tuple(q-p for q, p in zip(potential, previous.potential))
        tilt_error = max(abs(body_tilt-previous.body_tilt-product(change, previous.body_moment)),
                         abs(film_tilt-previous.film_tilt-product(change, previous.film_moment)))
        # Both exchanges see the same old plate. Eliminate the unknown temperature sum.
        # No corresponding identity for spatially graded heating.
        source_error = 0 if study=="HEAT" and arm else abs((heater-previous.heater)-30*(air-previous.air)
                           -.6*(bath-15)*(elapsed-previous.elapsed))
        check(all(x >= y for x, y in zip(removed, previous.removed))
              and plastic >= previous.plastic and diss >= previous.dissipation
              and link >= previous.link and film_steps > previous.film_steps
              and underflows >= previous.underflows, "irreversible ledger decreased")
    per_cell = .0072*.2/cells
    withdrawn = per_cell*math.fsum(removed)
    retained = .0072-withdrawn
    crystal = per_cell*math.fsum(1-q for q in phase)
    mobile = per_cell*math.fsum(q-z for q, z in zip(phase, removed))
    expected_lower = per_cell*math.fsum(
        z*min(1, max(0, n*.5-i//(n*n))) for i, z in enumerate(removed))
    mass_error = received-withdrawn
    low_error, high_error = lower-expected_lower, upper-(withdrawn-expected_lower)
    check(first==-1 if received==0 else 0<first<=clock,"onset")
    material = max(abs(sum(sides)-received),abs(mass_error), abs(low_error), abs(high_error), abs(solid+liquid-received),
                   abs(received+crystal+mobile-.0072*.2))
    thermal = max(abs(exported+heat-enthalpy), abs(plate_heat+supplied+heat-heater-air-other))
    pot = product(potential, film_moment)
    mechanical = max(abs(wall+lift+film_tilt-pot-diss), abs(link+lift-fall))
    body_gravity = product(potential, body_moment)-G*.0072*.010
    stored = body_gravity+pot
    body_heat = math.fsum(energy)*(.02/n)**3
    body_error = body_heat+elastic+body_gravity+fall+exported+loss-work-body_tilt-supplied
    balance = (body_heat+elastic+stored+loss+diss+link+enthalpy+plate_heat
               -work-heater-air-other-body_tilt-film_tilt-wall)
    check(material < 1e-12 and thermal < 1e-8 and source_error < 1e-8 and mechanical < 1e-10
          and tilt_error < 1e-10 and abs(body_error) < 1e-8 and abs(balance) < 1e-8,
          "conservation")
    maximum_dt = min(.21*drag*(.02/n)**2/8000, .8*9e5*(.02/n)**2/14)
    row = [elapsed, count, ht*1e3, vol*1e6, area*1e6, body_moment[2]/retained*1e3,
           min(temps), max(temps), math.fsum(temps)/cells, peak, math.fsum(strain)/cells,
           max(strain), 1600-1550*math.fsum(phase)/cells, retained*1e3, crystal*1e3, mobile*1e3,
           received*1e3, lower*1e3, upper*1e3, depth*1e3, centroid(film_moment[0], received),
           supplied, heat, body_heat, elastic, stored, plastic, work, loss, link, diss, balance,
           mass_error, exported, enthalpy, maximum_dt, film_steps, len(block), plate, plate_heat,
           heater, air, other, body_tilt+film_tilt, ax, ay, liquid*1e3, solid*1e3,
           centroid(film_moment[1], received), centroid(xlo, lower), centroid(xhi, upper),
           dx**2*h1*1e6, dx**2*h10*1e6, front1*dx*1e3, front10*dx*1e3,
           retained/vol, low_error, high_error, underflows, *(x*1e6 for x in sides),first,
           (.02-2*left)*4000,wall,swept*1e6,locked,min(plates),max(plates),ring(1e-6),ring(1e-5)]
    return row, (material, thermal, mechanical, tilt_error, source_error, abs(body_error),
                 abs(balance)), prior


def compare(row, arm, block, expected):
    check(len(row) == len(FIELDS) == len(expected)+2, "column count")
    check(row[0] == "AB"[arm] and row[-1] == digest(block).hex(), "arm or state digest")
    for name, value, raw in zip(FIELDS[1:-1], expected, row[1:-1]):
        observed = float(raw)
        if name in ("cm_x_mm", "cm_y_mm", "lower_x_mm", "upper_x_mm") and math.isnan(value):
            check(raw == "NaN", "missing film centroid")
        elif name in ("t_s", "steps", "film_steps", "record_bytes", "underflows"):
            check(value == observed, name)
        else:
            limit = (1e-12 if name.endswith("_error_kg") else 1e-10 if name.endswith("_J")
                     else 1e-7 if name == "peak_stress_Pa" else 1e-9)
            check(math.isfinite(observed) and abs(observed-value) <= limit,
                  f"{name} expected {value} found {observed}")


def inspect(examples, tables, name):
    check(re.fullmatch("[a-zA-Z0-9_-]+", name), "use a filename stem")
    with gzip.open(examples/(name+".gisland"), "rb") as source, \
            (tables/(name+".csv")).open(encoding="utf-8", newline="") as stream:
        rows = csv.reader(stream, strict=True)
        check(next(rows, None) == FIELDS, "table header")
        check(text(source) == "ISLAND-1", "unknown archive")
        line = text(source)
        plan = plan_fields(line)
        project = examples/(name+".gisle")
        if project.is_file():
            check(plan_fields(project.read_text(encoding="ascii")) == plan and list(map(float,line.split()[-2:]))==list(map(float,project.read_text().split()[-2:])), "plan disagreement")
        study, n, steps, seconds, fork = plan[:5]
        length = sizes(n, plan[-1])[2]
        check(length < 2**31, "unrepresentable Java block length")
        dt_max = min(.21*1.6e7*((.02/n)*(.02/n))/8000, .8*9e5*((.02/n)*(.02/n))/14)
        chain = digest(line.encode("ascii"))
        maxima = (0.,)*7
        previous = [None, None]
        clock, solver_steps = 0., 0
        for i in range(steps+1):
            if i:
                span = i*seconds/steps-(i-1)*seconds/steps
                parts = math.ceil(span/.25)
                for _ in range(parts):
                    clock += span/parts
                    solver_steps += math.ceil(span/parts/dt_max)
            shared = (study in SHARED and i <= fork) or (study == "REHEAT" and i <= 2*fork)
            pair = []
            for side in (0, 1):
                if side and shared:
                    block = pair[0]
                else:
                    check(take(source, "i")[0] == length, "unexpected checkpoint length")
                    block = exact(source, length)
                pair.append(block)
                try:
                    expected, residuals, previous[side] = decode(
                        block, plan, side, clock, solver_steps, i, previous[side])
                    if float(line.split()[-2])==0:
                        check(expected[FIELDS.index("receiver_g")-1]==0,"rate-zero loss")
                    compare(next(rows, []), side, block, expected)
                except ValueError as error:
                    raise ValueError(f"{name} {i} arm {'AB'[side]}: {error}") from error
                maxima = tuple(map(max, maxima, residuals))
            chain = digest(chain+digest(pair[0])+digest(pair[1]))
            check(chain == exact(source, 32), "history fingerprint")
        check(not source.read(1) and next(rows, None) is None, "extra data")
        print(name, 2*(steps+1), *(f"{x:.7g}" for x in maxima), chain.hex(), flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("examples", type=Path)
    parser.add_argument("tables", type=Path)
    parser.add_argument("names", nargs="*", help="optional paired filename stems")
    args = parser.parse_args()
    print("Uniform bath identity excludes HEAT B. Its total heat is checked independently.")
    print("example records max_material_kg max_transfer_J max_gravity_J max_tilt_J max_bath_J "
          "max_body_J max_total_J final_sha256")
    for name in args.names or EXAMPLES:
        inspect(args.examples, args.tables, name)
