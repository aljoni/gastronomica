"""Independent XIX volume audit, read-only, standard Python 3.9+.

    python3 -IB Checks/Independent.py Examples/Direct.pan

Reads HOB1 FLOOR with a 4^3 body and 30^2 physical film. All reported
extrema refer to recorded whole seconds. No Java or saved CSV is used.
SHA checks detect changed bytes, not authorship or physical correctness.
The renderer check integrates the unsectioned HobView triangles before
camera projection and occlusion. It is not inferred from coloured pixels.
"""
from argparse import ArgumentParser
from hashlib import sha256
import json
from math import fsum, isfinite
from pathlib import Path
from struct import unpack_from


def check(test, why):
    if not test:
        raise ValueError(why)


def read(data, offset, layout):
    return unpack_from(">" + layout, data, offset)


def verify(block, name):
    check(sha256(block[:-32]).digest() == block[-32:], name + " digest")


def solid_values(block):
    check(block[:13] == b"\x00\x0bisland-Q1/1" and read(block, 13, "i")[0] == 4,
          "island-Q1/1, four body cells per axis required")
    # IslandBody.checkpoint, metadata after version and n occupies 130 bytes.
    pos = 17 + 130
    check(len(block) == pos + 8*(375 + 4*64) + 32, "body length")
    u = read(block, pos, "375d")
    phase = read(block, pos + 8*(375 + 64), "64d")
    taken = read(block, pos + 8*(375 + 192), "64d")
    check(all(0 <= w <= f <= 1 for f, w in zip(phase, taken)), "phase ordering")
    # x and y use one planar dilation, axial displacements are nodal.
    width = 20 - 2000*u[0]
    d = width / 4
    check(width > 0, "positive width")
    z = []
    for k in range(125):
        for axis, i in enumerate((k % 5, k // 5 % 5)):
            check(abs(1000*u[3*k + axis] + (5-d)*i - 1000*u[0]) < 1e-10,
                  "unsupported dilation")
        z.append(1000*u[3*k + 2] + 5*(k//25))
    check(all(v == 0 for v in z[:25]), "base contact")

    def panel(k):
        # Exact bilinear mean and the actual diagonal in HobView.quad.
        heights = [z[k+off] for off in (0, 1, 6, 5)]
        a, b, c, e = heights
        return d*d*fsum(heights)/4000, d*d*(2*a+b+2*c+e)/6000

    cells = [k % 4 + (k//4 % 4)*5 + (k//16)*25 for k in range(64)]
    volumes = [panel(k+25)[0]-panel(k)[0] for k in cells]
    geom = fsum(volumes)
    drawn = fsum(panel(k+25)[1] for k in cells[-16:])
    # Initial 7.2 g = 5.76 g matrix + 1.44 g phase-active constituent.
    # IslandBody.geometry uses 2400 kg/m^3 as a minimum occupied-volume
    # convention. Spare capacity does not measure air, pressure or gas escape.
    matrix = 5.76/2.4
    mobile = [1.44/64*(f-w) for f, w in zip(phase, taken)]
    spare = [v-matrix/64-1.6/64*(1-w) for v, w in zip(volumes, taken)]
    check(min(spare) >= -1e-12, "cell capacity")
    sent = 1.44/64*fsum(taken)
    mass = 7.2-sent
    # IslandRig.release depth*4<n selects exactly one layer on each
    # horizontal margin here. Count corner cells once, not once per side.
    inner = fsum(v for k, v in enumerate(mobile)
                 if k % 4 in (1, 2) and k//4 % 4 in (1, 2))
    return dict(width_mm=width, footprint_mm2=width**2, height_mean_mm=1000*geom/width**2,
                height_peak_mm=max(z[-25:]), height_min_mm=min(z[-25:]),
                body_mL=geom, drawn_body_mL=drawn, body_triangle_delta_mL=abs(geom-drawn),
                body_g=mass, bulk_kg_m3=mass*1000/geom, matrix_min_mL=matrix,
                spare_mL=fsum(spare), least_cell_spare_mL=min(spare),
                phase_index=fsum(phase)/64, active_nonliquid_g=1.44/64*fsum(1-f for f in phase),
                retained_liquid_g=fsum(mobile), retained_fraction_of_body=fsum(mobile)/mass,
                inner_liquid_g=inner, margin_liquid_g=fsum(mobile)-inner, released_g=sent)


def film_values(block, width):
    check(len(block) == 108 + 40*900 + 32 and read(block, 0, "3i") == (0x49534601, 30, 1),
          "expected 30 by 30 with immobilisation enabled and no obstacle")
    r = 10 - read(block, 84, "d")[0]*1000
    check(abs(2*r-width) < 1e-10, "footprint and excluded square differ")
    volumes, drawn, masses, fixed, peaks = [], [], [], [], []
    for k in range(900):
        a, b, c, e, _ = read(block, 108 + 40*k, "5d")
        check(all(isfinite(v) and v >= 0 for v in (a, b, c, e)), "film inventories")
        kg = (a+b)+(c+e)
        if not kg:
            continue
        masses.append(1000*kg)
        fixed.append(1000*(c+e))
        x, y = k % 30*2-30, k//30*2-30
        # Rebuild the physical solver's partial column height from the
        # reflection-symmetric cover fractions before the independent mesh sum.
        def cover(j):
            return max(0, min(1, r/2-max(j-15, 14-j)))
        accessible = 1 - cover(k % 30)*cover(k//30)
        check(accessible > 0, "occupied excluded cell")
        depth_m = kg/(900*.002*.002*accessible)
        depth = depth_m*1000
        peaks.append(depth)
        # Integral over the same disjoint rectangles as HobView.tile.
        # Each horizontal rectangle contributes two flat triangles.
        l, h = max(x, -r), min(x+2, r)
        lo, hi = max(y, -r), min(y+2, r)
        if h <= l or hi <= lo:
            areas = [4]
        else:
            areas = [(l-x)*2, (x+2-h)*2, (h-l)*(lo-y), (h-l)*(y+2-hi)]
        v = fsum(areas)*depth/1000
        volumes.append(v)
        if depth_m >= .000010:
            drawn.append(v)
    return dict(film_g=fsum(masses), immobilised_film_g=fsum(fixed),
                film_mL=fsum(masses)/.9, all_rectangles_mL=fsum(volumes),
                drawn_film_mL=fsum(drawn), omitted_uL=1000*(fsum(volumes)-fsum(drawn)),
                drawn_cells=len(drawn), peak_depth_mm=max(peaks, default=0))


def analyse(path):
    data = path.read_bytes()
    n, = read(data, 0, "H")
    plan = data[2:2+n]
    header = plan.decode("ascii").split()
    check(header[:2] == ["HOB1", "FLOOR"] and int(header[3]) == 4, "FLOOR, 4^3 only")
    last, = read(data, 2+n, "i")
    check(last >= 0, "observation count")
    records = data[6+n:-32]
    check(sha256(plan + records).digest() == data[-32:], "journal digest")
    length, extra = divmod(len(records), last+1)
    check(not extra, "unequal states")
    rows = []
    for second in range(last+1):
        state = records[second*length:(second+1)*length]
        check(read(state, 0, "i")[0] == second, "clock")
        rig = state[4 + 8*(int(header[2])+7):]
        magic, flag, nb, nf = read(rig, 0, "4i")
        check((magic, flag) == (0x49535201, 0) and len(rig) == 96+nb+nf+900*16+32,
              "rig version or length")
        body, film = rig[96:96+nb], rig[96+nb:96+nb+nf]
        for block, name in ((rig, "rig"), (body, "body"), (film, "film")):
            verify(block, name)
        row = solid_values(body)
        row.update(film_values(film, row["width_mm"]))
        row["film_mass_delta_g"] = abs(row["released_g"]-row["film_g"])
        row["film_geometry_delta_mL"] = abs(row["film_mL"]-row["all_rectangles_mL"])
        check(row["film_mass_delta_g"] < 1e-10, "mass transfer")
        check(row["film_geometry_delta_mL"] < 1e-10, "film geometry")
        rows.append(row)

    def first(key, threshold):
        return next((i for i, row in enumerate(rows) if row[key] >= threshold), None)

    def extreme(keys, fun):
        result = {}
        for key in keys:
            i = fun(range(len(rows)), key=lambda t: rows[t][key])
            result[key] = dict(s=i, value=rows[i][key])
        return result

    report = dict(sha256=sha256(data).hexdigest(), whole_second_records=len(rows),
                  first_positive_film_s=next((i for i,r in enumerate(rows) if r["film_g"] > 0), None),
                  first_drawn_s=first("drawn_cells", 1),
                  first_full_index_s=first("phase_index", 1),
                  last_second_increase_uL=(1000*(rows[-1]["film_mL"]-rows[-2]["film_mL"])
                                           if last else None),
                  maxima=extreme(("bulk_kg_m3", "omitted_uL", "immobilised_film_g",
                                   "film_mass_delta_g", "film_geometry_delta_mL",
                                   "body_triangle_delta_mL"), max),
                  minima=extreme(("body_mL", "least_cell_spare_mL"), min),
                  snapshots={i: rows[i] for i in sorted({0, min(180,last), last})})
    print(json.dumps(report, indent=2, allow_nan=False))


if __name__ == "__main__":
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("journal", type=Path)
    analyse(parser.parse_args().journal)
