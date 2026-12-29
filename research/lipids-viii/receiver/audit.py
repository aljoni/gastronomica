"""Reconstruct blank by superposition, check coupled ledgers at saved frames.
No access to private source or external data. Python >=3.9, standard library."""
import csv
import json
from math import expm1, isfinite, ulp
from pathlib import Path
import sys


def need(test, why):
    if not test:
        raise ValueError(why)


def close(a, b, tol=1e-9):
    need(abs(a-b) <= tol, f"{a} disagrees with {b} within {tol}")


def rows(root, name):
    with (root / (name + ".csv")).open(encoding="utf-8") as f:
        for r in csv.DictReader(f):
            for k in list(r):
                if k not in ("design", "case", "rig", "channel", "unit"):
                    r[k] = float(r[k])
                    need(isfinite(r[k]), f"{name} nonfinite {k}")
            yield r


def verify_blank(root):
    # Input steps superpose. Work is the rectangular input times exact
    # input volume on each interval. No recurrence for pressure here.
    jumps = [(0, 3), (6, -3.75), (12, 2), (20, -1.25)]
    rigs = {"truth": (1, 2, .1), "alias": (5.5, 80/121, 2/11), "pairFit": (1, 2, .1)}
    prev = dict.fromkeys(rigs, (0, 0, 0, 0))
    for a in rows(root, "blank"):
        key, t = a["rig"], a["time_s"]
        r, c, g = rigs[key]
        s, tau = r + 1/g, c/(1/r+g)
        old, v0, work, drag = prev[key]
        close(t-old, .25)
        u, y, b = 0., 0., 0.
        for t0, jump in jumps:
            if t > t0:
                d = t-t0
                u += jump
                rise = -expm1(-d/tau)
                y += jump * rise/s
                b += jump * (d - tau*rise)/s
        p = y/g
        v = b+c*p
        work += u*(v-v0)
        close(a["input_kPa"], u)
        close(a["P_kPa"], p)
        close(a["stored_change_uL"], c*p)
        close(a["out_uL_s"], y)
        close(a["in_uL_s"], (u-p)/r)
        close(a["source_uL"], v)
        close(a["bath_uL"], b)
        close(a["work_uJ"], work)
        close(a["drag_uJ"] + .5*c*p*p, work)
        need(a["drag_uJ"] >= drag, "nonpassive")
        prev[key] = (t, v, work, a["drag_uJ"])
    need(all(last[0] == 30 for last in prev.values()), "missing blank frame")
    fit = {a["design"]: a for a in rows(root, "calibration")}
    for key, (r, c, g) in zip(("reference", "second", "changed", "identified", "alias"),
                               ((1, 2, .1), (1, 2, .4), (1, 2.1, .4), rigs["truth"], rigs["alias"])):
        for k, v in zip(("R_kPas_uL", "C_uL_kPa", "G_uL_kPas"), (r, c, g)):
            close(fit[key][k], v)
    # Even the wrong common-C fit reproduces both pulse curves.
    bad = fit["wrongSharedC"]
    for case in ("reference", "changed"):
        r, c, s = bad["R_kPas_uL"], bad["C_uL_kPa"], fit[case]["S_kPas_uL"]
        close(r*c*(1-r/s), fit[case]["tau_s"])
    need(bad["R_kPas_uL"] < .84 and bad["C_uL_kPa"] > 2.35, "drift confound disappeared")
    uncertainty = {a["design"]: a for a in rows(root, "uncertainty")}
    for key, failures in [("tap", 0), ("open", 0), ("near", 1209), ("restricted", 931),
                           ("changedCompliance", 0)]:
        a = uncertainty[key]
        need(a["trials"] == 4000 and a["rejected"] == failures, key)
        need(abs(a["corr_R_C"]) <= 1, "invalid correlation")
        for k in "RCG":
            need(0 < a[k+"_low"] < a[k+"_median"] < a[k+"_high"], "invalid interval")
    drift = {a["channel"]: a for a in rows(root, "drift")}
    for key, drift_over in [("firstTap", 1226), ("secondTap", 3797), ("valve2x", 1332),
                            ("valve10x", 3996)]:
        a = drift[key]
        need(a["train_valid"] == a["null_valid"] == a["drift_valid"] == a["trials"] == 4000
             and 180 <= a["null_over"] <= 220 and a["drift_over"] == drift_over, key)
    return fit


def check_plug(a, last, fit):
    case = a["case"]
    rid = {"aliasFit": "alias", "wrongSharedCFit": "wrongSharedC",
           "sealed": "reference", "immediate": "reference", "mixed": "reference",
           "refine": "reference"}.get(case, case)
    z = fit[rid]
    r, c, g = z["R_kPas_uL"], z["C_uL_kPa"], z["G_uL_kPas"]
    if case == "sealed":
        g = 0.
    if case == "immediate":
        r = c = 0.
        close(a["chamber_kPa"], 0)
        close(a["bathQ_uL_s"], a["pistonQ_uL_s"])
    else:
        close(a["bathQ_uL_s"], g*a["chamber_kPa"])
    close(a["surface_kPa"], a["chamber_kPa"] + r*a["pistonQ_uL_s"])
    close(a["storedChange_uL"], c*a["chamber_kPa"])
    need(30 + a["storedChange_uL"] > 0 and a["water_uL"] > 0, "depleted")
    q = a["pistonOut_uL"] - a["pistonBack_uL"]
    close(a["bathNet_uL"], a["bathOut_uL"] - a["bathBack_uL"], 1e-8)
    close(q, a["short_um"]*.1, 1e-8)
    close(q, a["storedChange_uL"] + a["bathNet_uL"], 1e-8)
    close(q + a["water_uL"], 376.4, 1e-8)
    close(a["work_uJ"], a["storedEnergy_uJ"]+a["drag_uJ"]+a["stepLoss_uJ"])
    need(a["maxErr_uL"] < 1e-8 and a["maxErr_uJ"] < 1e-9, "step ledger")
    need(a["opposed_s"] <= a["t_s"] and a["opposedBack_uL"] <= a["pistonBack_uL"], "sign split")
    # At equilibrium, subtracting nearly equal elastic energies leaves
    # roundoff in the work defect. Track its sign and magnitude explicitly.
    a["defect_decrement_uJ"] = max(0., last.get("stepLoss_uJ", 0.)-a["stepLoss_uJ"])
    need(a["stepLoss_uJ"] >= 0 and a["defect_decrement_uJ"] <= ulp(a["work_uJ"]),
         "negative step defect beyond work roundoff")
    for k in ["drag_uJ", "opposed_s", "opposedBack_uL"] + [
            where + sense + "_uL" for where in ["mid", "bath", "piston"] for sense in ["Out", "Back"]]:
        need(a[k] >= last.get(k, 0), f"cumulative {k}")
    close(a["t_s"]-last.get("t_s", 0), 5)


def diff(a, b, keys, start=0):
    return [max(abs(x[k]-y[k]) for x, y in zip(a, b) if y["t_s"] > start) for k in keys]


def plug_analysis(root, fit):
    all_runs = {}
    grid = {}
    for name, records in [("plug", all_runs), ("grid", grid)]:
        for r in rows(root, name):
            key = r["case"] if name == "plug" else (int(r["n"]), r["dt_s"])
            a = records.setdefault(key, [])
            check_plug(r, a[-1] if a else {}, fit)
            a.append(r)
        need(len(records) == 8 and all(len(a) == 144 for a in records.values()), name)
    ref = all_runs["reference"]
    train = ref[31]
    close(train["bathNet_uL"], 34.608732247263704)
    close(train["short_um"], 363.3458623617433)
    close(all_runs["sealed"][31]["bathNet_uL"], 0)
    close(all_runs["sealed"][31]["storedChange_uL"], 12.157376302701552)
    need(ref[32]["pistonQ_uL_s"] < 0 < ref[32]["bathQ_uL_s"], "return at 165 s")
    need(ref[72]["pistonQ_uL_s"] > 0 > ref[72]["bathQ_uL_s"], "reload at 365 s")
    keys = ["bathNet_uL", "short_um", "chamber_kPa", "baseCell_kPa"]
    for run in (all_runs["identified"], grid[32, .25]):
        need(max(diff(run, ref, [k for k in train if k != "case"])) < 1e-8, "solver or transfer")
    out = {}
    for a in rows(root, "recovery"):
        trial = a["case"]
        close(a["bath160_uL"], train["bathNet_uL"])
        close(a["bath160_uL"], all_runs[trial][31]["bathNet_uL"])
        out[trial] = dict(zip(keys, diff(all_runs[trial], ref, keys, start=160)))
        out[trial]["fitted_mobility_ratio"] = a["mobility_ratio"]
    close(out["aliasFit"]["fitted_mobility_ratio"], .6586849517)
    close(out["wrongSharedCFit"]["fitted_mobility_ratio"], 1.1747826024)
    need(out["aliasFit"]["bathNet_uL"] > 1 and out["wrongSharedCFit"]["bathNet_uL"] > .1, "held-out")
    # A coarsely sampled volume balance is exact for signed net exchange,
    # while absolute reversal is no longer recoverable within the interval.
    sampled = {}
    for seconds in (5, 10, 20, 60, 120):
        z = [x for x in ref if x["t_s"] % seconds == 0]
        p0, b0, back = 0., 0., 0.
        for x in z:
            p, b = x["chamber_kPa"], x["bathNet_uL"]
            v = b-b0 + 2*(p-p0)
            back += max(0, -v)
            p0, b0 = p, b
        close(b0 + 2*p0, ref[-1]["short_um"]*.1, 1e-8)
        need(back <= ref[-1]["pistonBack_uL"] + 1e-8, "coarsening")
        sampled[str(seconds)] = back
    conv = {}
    for axis, meshes in [("space", [(n, .0625) for n in (16,32,64,128)]),
                         ("time", [(64, dt) for dt in (.5,.25,.125,.0625)])]:
        for metric in ("bathNet_uL", "short_um", "pistonBack_uL", "opposedBack_uL"):
            changes = [diff(grid[a], grid[b], [metric])[0] for a,b in zip(meshes,meshes[1:])]
            need(changes[0] > changes[1] > changes[2] > 0, f"{axis} {metric}")
            conv[axis+"_"+metric] = changes
    summary = dict(held_max_abs_and_fit=out, gross_back_lower_bound_uL_by_sampling_s=sampled,
                   reference_end=ref[-1], refinement_changes=conv)
    for key in ("maxErr_uL", "maxErr_uJ"):
        summary[key] = max(a[-1][key] for a in [*grid.values(), *all_runs.values()])
    decreases = [r["defect_decrement_uJ"] for a in [*grid.values(), *all_runs.values()]
                 for r in a if r["defect_decrement_uJ"] > 0]
    summary["decreasing_defect_frames"] = len(decreases)
    summary["max_defect_decrement_uJ"] = max(decreases, default=0.)
    return summary


def main(root):
    summary = plug_analysis(root, verify_blank(root))
    with (root/"audit.json").open("x", encoding="utf-8") as f:
        print(json.dumps(summary, indent=2, sort_keys=True, allow_nan=False), file=f)
    print("Verified 360 blank and 2304 plug records, inverse, holds, limits, signs and grid checks.")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
