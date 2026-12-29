"""Assay-level memory contrasts. See README.md for sources, terms and conditions."""
import csv
import itertools
import json
import math
from pathlib import Path
import statistics
import sys


def read(source, header):
    reader = csv.reader(source)
    if next(reader, None) != header.split(","):
        raise ValueError(f"expected {header}")
    entries = []
    for row in reader:
        if len(row) != len(header.split(",")):
            raise ValueError("wrong number of columns")
        vals = tuple(map(float, row))
        if not all(map(math.isfinite, vals)):
            raise ValueError("nonfinite observation")
        entries.append(vals)
    return entries


def score(errors):
    return {"signed_errors": errors, "RMSE": math.sqrt(statistics.mean(x*x for x in errors))}


def temper(source):
    """Cumulative DSC area comparisons, percent of each scan. Errors in points."""
    rows = read(source, "T_C,B_pct,B_sd,C_pct,C_sd")
    if [t for t, *_ in rows] != [5, 10, 15, 20, 25]:
        raise ValueError("temperature grid changed")
    if any(min(sb, sc) < 0 for t, b, sb, c, sc in rows):
        raise ValueError("negative dispersion")
    shift = {t: c-b for t, b, sb, c, sc in rows}
    se = {t: [abs(sb-sc)/math.sqrt(40), (sb+sc)/math.sqrt(40)] for t, b, sb, c, sc in rows}
    return {"C_minus_B_pp": shift, "SE_limits_pp": se,
            "unchanged": score([-shift[t] for t in shift if t != 15]),
            "offset": score([shift[15]-shift[t] for t in shift if t != 15])}


def penetration(source):
    rows = read(source, "cycle,y_px")
    if len(rows) not in (5, 6) or [n for n, y in rows] != list(range(len(rows))):
        raise ValueError("expect uninterrupted cycles from zero")
    marks = [v for _, v in rows]
    top, base = 91, 982
    if not all(top <= v <= base for v in marks):
        raise ValueError("outside plotted scale")

    def force(y):
        return 200*10**(-2*(y-top)/(base-top))

    def trial(y):
        f = list(map(force, y))
        return {"delta_N": f[-1]-f[0], "relative": [x/f[0] for x in f],
                "unchanged": score([f[0]-v for v in f[2:]]),
                "increment": score([f[0]+n*(f[1]-f[0])-f[n] for n in range(2, len(f))])}

    out = trial(marks)
    trials = [trial([x+s for x, s in zip(marks, signs)])
              for signs in itertools.product((-1, 1), repeat=len(marks))]
    out["delta_N_corners"] = [f(t["delta_N"] for t in trials) for f in (min, max)]
    for name in ("unchanged", "increment"):
        out[name]["RMSE_corners"] = [f(t[name]["RMSE"] for t in trials) for f in (min, max)]
    return out


def recovery(source):
    rows = read(source, "duration_h,creep,unload")
    if [t for t, a, b in rows] != [8, 15, 25, 5, 8, 19] or any(min(a, b) <= 0 for t, a, b in rows):
        raise ValueError("expect all positive estimates in published order")
    ratios = [b/a for _, a, b in rows]
    errors = [-math.log10(r) for r in ratios]
    return {"ratios": ratios, "median_ratio": statistics.median(ratios),
            "equality_decades": score(errors), "worst_factor": 10**max(map(abs, errors))}


if __name__ == "__main__":
    if len(sys.argv) != 2 or sys.argv[1] not in ("temper", "penetration", "recovery"):
        raise SystemExit("Give one argument from temper, penetration, recovery")
    if sys.argv[1] == "temper":
        with Path(__file__).with_name("temper.csv").open(encoding="utf-8", newline="") as stream:
            result = temper(stream)
    else:
        result = {"penetration": penetration, "recovery": recovery}[sys.argv[1]](sys.stdin)
    print(json.dumps(result, allow_nan=False, indent=2))
