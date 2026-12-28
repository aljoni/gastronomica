"""Independent checks of the exported balances, surface states and archived VI controls."""
import csv
from collections import defaultdict
import hashlib
import json
import math
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parent
OUT = Path(sys.argv[1])
FINE = sys.argv[2] == "fine"
CONTROLS = "moving ramp fixed fixedRamp axial cap tight locked sealed".split()
peak = defaultdict(float)


def check(ok, msg):
    if not ok:
        raise ValueError(msg)


def bound(name, x, limit):
    check(abs(x) < limit, f"{name} out of range: {x}")
    peak[name] = max(peak[name], abs(x))


def records(name):
    with (OUT / name).open(encoding="utf-8", newline="") as f:
        for raw in csv.DictReader(f):
            case = raw.pop("case", "")
            row = {k: float(v) for k, v in raw.items()}
            check(all(map(math.isfinite, row.values())), f"{case} nonfinite {name}")
            yield case, row


def water():
    # Independent property anchors from NIST IR 5078, Table 1, not fit parameters.
    refs = {55: (15762, 2369800), 70: (31201, 2333000), 90: (70182, 2282500)}
    for _, row in records("properties.csv"):
        p, latent = refs.pop(row["T_C"])
        bound("saturation_relative_error", row["p_Pa"]/p - 1, .0005)
        bound("latent_relative_error", row["latent_Jkg"]/latent - 1, .0015)
    check(not refs, "missing properties")


def balances(row):
    for c in ("W", "L"):
        stocks = [row[c+"_"+s] for s in ("retained", "mobile", "wells", "cups")]
        check(min(stocks) >= 0, "negative inventory")
        lost = row["vapour_kg"] if c == "W" else 0
        label = row["marked_kg"] if c == "W" else 0
        bound(c+"_error_kg", math.fsum(stocks+[lost, -row[c+"_initial"]]), 1e-11)
        bound(c+"_tag_error_kg", row[c+"_mark_now"]+label-row[c+"_mark_initial"], 1e-11)
    bound("heat_error_J", math.fsum([row["E_J"], row["latent_J"], row["sensible_J"],
                                      -row["E0_J"], -row["heat_J"], -row["extra_J"]]), 1e-6)
    bound("work_error_J", math.fsum([row["loss_J"], row["elastic_J"], row["pore_loss_J"],
                                      -row["work_J"]]), 1e-9)
    bound("max_step_fraction", row["max_step_fraction"], 1.0)
    bound("max_face_error_Wm2", row["max_face_error_Wm2"], 1.0001e-8)
    check(0 < row["J"] <= 1 and row["void_min"] >= 0 and 55 <= row["central_C"] <= 90,
          "packing or central temperature")
    check(0 <= row["patch_marked_kg"] <= row["patch_kg"] <= row["vapour_kg"]
          and row["patch_marked_kg"] <= row["marked_kg"] <= row["vapour_kg"], "origin")


def histories():
    rows = defaultdict(dict)
    for case, row in records("history.csv"):
        balances(row)
        t = row["t_s"]
        check(t not in rows[case] and t % row["dt_s"] == 0, f"{case} timestep")
        rows[case][t] = row
    experiments = {f"{name}_2_1.0_open" for name in ("moving", "ramp")}
    if FINE:
        experiments = {f"{name}_{r}_0.5_open" for name in ("moving", "ramp") for r in (2, 3)}
    else:
        experiments.update(f"{name}_1_4.0_{s}" for name in CONTROLS for s in ("open", "closed"))
        experiments.update(f"moving_1_4.0_{s}" for s in ("lessArea", "lessRate", "masked", "humid"))
        experiments.update(f"{name}_1_{dt}_open" for name in ("moving", "ramp") for dt in (2., 1., .5))
    check(rows.keys() == experiments, "unexpected case list")
    for case, series in rows.items():
        hit, = [t for t, row in series.items() if row["hit70"] == 1]
        check(hit == min(t for t in series if series[t]["central_C"] >= 70), "crossing")
        check(list(series) == sorted(set(range(0, 10801, 60)) | {hit}), "history incomplete")
        prev = series[0]
        for t, row in series.items():
            check(all(row[k] >= prev[k] for k in ("vapour_kg", "marked_kg", "W_cups",
                                                    "L_cups", "latent_J", "pore_loss_J")), "one-way transfer")
            if t > 9000:
                check(row["vapour_kg"] == series[9000]["vapour_kg"], "post-lift evaporation")
            prev = row
        check((series[10800]["vapour_kg"] == 0) == case.endswith("_closed"), "vapour boundary")
    if not FINE:
        a, b = [rows["moving_1_4.0_"+s] for s in ("lessArea", "lessRate")]
        check(a.keys() == b.keys(), "confounded sampling")
        for t in a:
            check(a[t]["kp"] == 2*b[t]["kp"] and a[t]["exposure"]*2 == b[t]["exposure"]
                  and all(a[t][k] == b[t][k] for k in a[t] if k not in ("kp", "exposure")),
                  "area-rate degeneracy")
        for name in ("locked", "sealed"):
            check(rows[f"{name}_1_4.0_open"][10800]["W_cups"] == 0, "impermeable boundary")
        locked = rows["locked_1_4.0_open"][10800]
        check(locked["W_wells"] == locked["patch_marked_kg"] == 0, "no internal edges")
        check(rows["sealed_1_4.0_open"][10800]["W_wells"] > 0, "well retention")
    return rows


def saturation(t):
    return 611.21*math.exp((18.678-t/234.5)*t/(257.14+t))


def face_checks(history):
    seen = defaultdict(set)
    for case, y in records("faces.csv"):
        t = y["t_s"]
        check(t not in seen[case], "duplicate face sample")
        seen[case].add(t)
        h = history[case][t]
        air, cell, g = y["air_C"], y["cell_C"], y["g_Wm2K"]
        ambient = h["rh"]*saturation(air)
        bound("area_error_m2", y["area_m2"]-h["J"]*(.01/h["r"])**2, 1e-18)
        # Independent bisection using direct conductive and convective heat fluxes.
        lo, hi = 0., 100.
        for _ in range(60):
            x = .5*(lo+hi)
            flux = h["kp"]*y["wet"]*(saturation(x)-ambient)
            vap = 2500900+1735*x
            if g*(cell-x)+14*(air-x) > flux*(vap-4180*cell):
                lo = x
            else:
                hi = x
        bound("bisection_C", x-y["face_C"], 2e-10)
        bound("flux_kg_m2_s", flux-y["flux_kgm2s"], 1e-13)
        area_time = y["area_m2"]*h["dt_s"]
        heat = 14*area_time*((air-x) - g*(air-cell)/(g+14))
        capacity = y["capacity_JK"]
        after = (capacity*cell+heat-area_time*flux*vap)/(capacity-4180*area_time*flux)
        bound("split_C", after-y["split_C"], 2e-10)
    check(seen.keys() == {k for k in history if not k.endswith("_closed")}, "face cases")
    check(all(times == set(range(60, 9000, 60)) for times in seen.values()), "face sampling")
    return sum(map(len, seen.values()))


def controls():
    if FINE:
        return []
    manifest = ROOT.parent.parent / "lipids-vi" / "reference.sha256"
    refs = dict(line.split()[::-1] for line in manifest.read_text().splitlines())
    verified = []
    for case in CONTROLS:
        file = OUT / (case+"-1-4.csv")
        digest = hashlib.sha256(file.read_bytes()).hexdigest()
        check(digest == refs["Grid/"+file.name], f"{case} VI byte mismatch, retain for investigation")
        verified.append(case)
    return verified


water()
data = histories()
faces = face_checks(data)
report = dict(cases=len(data), states=sum(map(len, data.values())),
              face_samples=faces, VI_hash_matches=controls(), maxima=dict(peak))
with (OUT / "audit.json").open("x", encoding="utf-8") as out:
    json.dump(report, out, sort_keys=True, indent=2)
    out.write("\n")
print(json.dumps(report, sort_keys=True))
