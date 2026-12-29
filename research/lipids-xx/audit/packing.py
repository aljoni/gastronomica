"""Independent reconstruction for four sealed Lipids XIX histories. Python 3.9+.

Read only. No Java runtime, saved summary table or graphics pipeline needed.
The fixtures are the named HOB1 FLOOR files in XIX/Examples, not arbitrary
journal files. Output is a set of necessary tests on fixed historical states.
"""
import argparse
import csv
from hashlib import sha256
from math import fsum, isfinite
from pathlib import Path
from struct import iter_unpack, unpack_from

# Original release audit handover SHA256SUMS, Examples/*.pan.
HASH = {
    "Direct":   "207223b936e7eee38b278c537b83bb7e0aa15103363cdf9a103da0e80288d642",
    "Closed":   "0e3e54448ead7f7bbdffbb8d6f59dabb4ed3741a5aa49f2ea47555917b9411ad",
    "Early":    "405780199d244ddf8cbd4f8311c496779bad0fcfa4ac286ead541f214a51c86e",
    "Continue": "166c74e92592dc78f0b897ae5079526aef082bb63b9fbe4128a7a335c82cecd2",
}
# Frozen checks from an initial separate read of the displacement/withdrawal arrays.
# Global maximum (time, value), cell maximum (time, value), first matrix-only failure.
REFERENCE = {
    "Direct":   (219, .126575227, 141, .355428680, 122),
    "Closed":   (222, .147765294, 142, .356725860, 122),
    "Early":    (256, .069538082, 259, .345603359, 211),
    "Continue": (212, .129118011, 141, .355428680, 122),
}
V0, M0, A0 = .125, .1125, .0225  # mL, g, g per cell
EPS = 1e-12  # dimensionless reporting threshold for first failure and cell counts only


def check(ok, message):
    if not ok:
        raise ValueError(message)


def records(folder, name):
    buf = (folder / (name + ".pan")).read_bytes()
    check(sha256(buf).hexdigest() == HASH[name], "Wrong or damaged journal: " + name)
    length, = unpack_from(">H", buf)
    plan = buf[2:2+length]
    end, = unpack_from(">i", buf, 2+length)
    check(plan.startswith(b"HOB1 FLOOR 64 4 4 ") and end == 360, "Different format")
    payload = memoryview(buf)[6+length:-32]
    digest = sha256(plan)
    digest.update(payload)
    check(digest.digest() == buf[-32:], "Journal record digest")
    stride, extra = divmod(len(payload), end+1)
    check(not extra, "Record extent")
    for t in range(end+1):
        state = payload[stride*t:stride*(t+1)]
        check(unpack_from(">i", state)[0] == t, "Clock")
        debit, = unpack_from(">d", state, 4+8*(64+3))
        rig = state[4+8*(64+7):]
        tag, flags, nb, nf = unpack_from(">4i", rig)
        check((tag, flags) == (0x49535201, 0) and len(rig) == 96+nb+nf+900*16+32,
              "Rig format")
        body, film = rig[96:96+nb], rig[96+nb:96+nb+nf]
        for block in (rig, body, film):
            check(sha256(block[:-32]).digest() == block[-32:], "Nested record digest")
        check(body[:13] == b"\x00\x0bisland-Q1/1" and unpack_from(">i", body, 13) == (4,)
              and nb == 147+8*(375+4*64)+32, "Body format")
        check(unpack_from(">3i", film) == (0x49534601, 30, 1) and nf == 108+40*900+32,
              "Film format")
        yield t, body, film, debit


def measure(name, t, body, film, debit):
    # Java DataOutputStream, big endian. After the 147-byte header the arrays
    # are displacement xyz, thermal density, transition, set and withdrawal.
    u = unpack_from(">375d", body, 147)
    h = unpack_from(">64d", body, 147+8*375)
    f = unpack_from(">64d", body, 147+8*(375+64))
    w = unpack_from(">64d", body, 147+8*(375+192))
    check(all(0 <= b <= a <= 1 for a, b in zip(f, w)), "Active inventory ordering")
    width = 20-2000*u[0]  # mm, dilation about the original centre
    check(width > 0, "Invalid footprint")
    z = []
    for v in range(125):
        for axis, index in enumerate((v%5, v//5%5)):
            expected = (index-2)*(width-20)/4
            check(abs(u[3*v+axis]*1000-expected) < 1e-10, "Non-affine planar mode")
        z.append(5*(v//25)+1000*u[3*v+2])
    check(all(q == 0 for q in z[:25]), "Raised basal node")

    j, corner_min = [], []
    for i in range(64):
        p = i%4 + 5*(i//4%4) + 25*(i//16)
        # J is bilinear in local X,Y and independent of Z for this mode.
        corners = [(width/20)**2*(z[p+k+25]-z[p+k])/5 for k in (0, 1, 5, 6)]
        check(min(corners) > 0, "Nonpositive corner determinant")
        j.append(fsum(corners)/4)
        corner_min.append(min(corners))
    d = [1-.2*removed-ratio for ratio, removed in zip(j, w)]
    corner = [1-.2*removed-ratio for ratio, removed in zip(corner_min, w)]
    check(max(d) <= .5, "XIX element capacity violated")
    matrix = [.8-ratio for ratio in j]
    envelope = V0*fsum(j)
    area = width**2
    out = A0*fsum(w)
    inside = A0*fsum(a-b for a, b in zip(f, w))
    unconverted = A0*fsum(1-a for a in f)
    body_g = M0*64-out
    check(abs(body_g-(5.76+inside+unconverted)) < 1e-10, "Body ledger (g)")
    origins, enthalpy = [0., 0.], 0.
    for a, b, c, e, energy in iter_unpack(">5d", film[108:-32]):
        check(min(a, b, c, e) >= 0 and isfinite(energy), "Film inventories")
        origins[0] += (a+c)*1000
        origins[1] += (b+e)*1000
        enthalpy += energy
    film_g = fsum(origins)
    check(abs(film_g-out) < 1e-10 and
          all(abs(origins[k]-A0*fsum(w[32*k:32*k+32])) < 1e-10 for k in (0, 1)),
          "Mass or lower/upper origin (g)")
    qparcel, = unpack_from(">d", body, 75)
    qbody, = unpack_from(">d", body, 107)
    qfilm, = unpack_from(">d", film, 36)
    check(abs(qparcel+qfilm-enthalpy) < 1e-8 and abs(qbody+qfilm-debit) < 1e-8,
          "Film enthalpy or pan debit (J)")
    dense = body_g/.9
    check(abs(dense-envelope-V0*fsum(d)) < 1e-12, "Global/cell packing identity")
    # Four neighbouring material columns can differ by a last bit in symmetry.
    worst = max(range(64), key=d.__getitem__)
    row = dict(trial=name, s=t, volume_mL=envelope, area_mm2=area, mass_g=body_g,
               internal_liquid_g=inside, film_mL=film_g/.9, body_thermal_J=fsum(h)*V0*1e-6,
               body_latent_J=75*inside, parcel_J=qparcel, film_heat_J=qfilm,
               mean_h_mm=1000*envelope/area, peak_h_mm=max(z), dense_h_mm=1000*dense/area,
               global_d=fsum(d)/64, cell_d=d[worst], corner_d=max(corner),
               worst_cell=worst, min_J=min(j), overfull_cells=sum(q > EPS for q in d),
               excess_mL=V0*fsum(q for q in d if q > 0),
               spare_mL=-V0*fsum(q for q in d if q < 0),
               matrix_only_cells=sum(q > EPS for q in matrix),
               matrix_only_excess_mL=V0*fsum(q for q in matrix if q > 0))
    layers = []
    for k in range(4):
        q = slice(16*k, 16*k+16)
        layers.append(dict(trial=name, s=t, layer=k, mean_J=fsum(j[q])/16, min_J=min(j[q]),
                           mean_f=fsum(f[q])/16, mean_w=fsum(w[q])/16, cell_d=max(d[q]),
                           matrix_only_cells=sum(a > EPS for a in matrix[q])))
    return row, layers


def summarise(name, rows):
    summary = dict(trial=name, final_film_mL=rows[-1]["film_mL"],
                   final_excess_mL=rows[-1]["excess_mL"], final_spare_mL=rows[-1]["spare_mL"],
                   final_dense_h_mm=rows[-1]["dense_h_mm"])
    for level in ("global", "cell", "corner"):
        k = level+"_d"
        peak = max(rows, key=lambda r: r[k])
        summary[level+"_first_s"] = next((r["s"] for r in rows if r[k] > EPS), None)
        summary[level+"_peak_s"] = peak["s"]
        summary[level+"_peak_d"] = peak[k]
        summary[level+"_rho_min_kg_m3"] = 720/(.8-peak[k])
    summary["matrix_first_s"] = next((r["s"] for r in rows if r["matrix_only_cells"]), None)
    worst = max(rows, key=lambda r: r["matrix_only_excess_mL"])
    summary["matrix_peak_s"] = worst["s"]
    summary["matrix_peak_mL"] = worst["matrix_only_excess_mL"]
    tg, dg, tc, dc, tm = REFERENCE[name]
    check((summary["global_peak_s"], summary["cell_peak_s"], summary["matrix_first_s"]) == (tg, tc, tm)
          and abs(summary["global_peak_d"]-dg) < 1e-9 and abs(summary["cell_peak_d"]-dc) < 1e-9,
          name+" sealed controls")
    if name == "Direct":
        for key, value in (("final_film_mL", .336283016626), ("final_dense_h_mm", 12.496106636),
                           ("final_excess_mL", .726938027), ("final_spare_mL", .222010104),
                           ("corner_peak_d", .355562656), ("matrix_peak_mL", .399472915)):
            check(abs(summary[key]-value) < 1e-9, "Direct "+key)
    if name == "Closed":
        check(all(r["film_mL"] == 0 for r in rows), "Closed boundary")
    return summary


def save(path, rows):
    with path.open("x", encoding="ascii", newline="") as f:
        writer = csv.DictWriter(f, fieldnames=rows[0].keys(), lineterminator="\n")
        writer.writeheader()
        for row in rows:
            writer.writerow({k: format(v, ".12g") if isinstance(v, float) else v for k, v in row.items()})


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("journals", type=Path)
    p.add_argument("output", type=Path, help="new directory, must not exist")
    args = p.parse_args()
    summary, history, layers = [], [], []
    for name in HASH:
        pairs = [measure(name, *record) for record in records(args.journals, name)]
        rows = [row for row, _ in pairs]
        stats = summarise(name, rows)
        summary.append(stats)
        history.extend(rows)
        times = {0, 64, 120, 141, 180, 219, 221, 240, 300, 360}
        times.update(value for key, value in stats.items() if key.endswith("_s"))
        layers.extend(layer for row, group in pairs if row["s"] in times for layer in group)
        print(name, HASH[name], "361 states verified")
    args.output.mkdir(parents=True, exist_ok=False)
    for file, rows in (("summary", summary), ("history", history), ("layers", layers)):
        save(args.output / (file+".csv"), rows)
    print("PASS 1,444 observations. Fixed XIX kinematic compatibility only.")


if __name__ == "__main__":
    main()
