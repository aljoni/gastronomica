"""Independent acceptance checks, Python >=3.9. Use exceptions even with -O."""
import csv
import math
import sys
from pathlib import Path
import runpy
mean = runpy.run_path(str(Path(__file__).with_name("oracle.py")))["mean"]

out = Path(sys.argv[1])


def need(ok, message):
    if not ok:
        raise ValueError(message)


def rows(p):
    with p.open(encoding="utf-8") as stream:
        return list(csv.DictReader(stream))


def error(a, b, key):
    e = abs(float(a[key]) - float(b[key]))
    need(math.isfinite(e), key)
    return e


def diffs(a, b, keys):
    return [error(a, b, k) for k in keys]


def numbers(values):
    return " ".join("%.8g" % x for x in values)


observed = {(r["case"], int(r["s"]), int(r["i"])): r for r in rows(out/"cells.csv")}
tests = rows(out/"oracle.csv")
need(len(tests) == 48, "independent coverage")
bounds = dict(T_C=1e-8, f=1e-10, w=1e-10, H_J=1e-8, dx_m=3e-17/.0004, Qbath_J=1e-8, Qout_J=1e-8)
for k, tol in bounds.items():
    worst = max(error(r, observed["metered", int(r["s"]), int(r["i"])], k) for r in tests)
    print("oracle", k, "%.7g" % worst)
    need(worst <= tol, "independent " + k)
slab = rows(out/"slab.csv")
errors = [abs(float(r["mean_C"])-mean(float(r["s"]))) for r in slab]
print("slab errors K", numbers(errors))
need(len(slab) == 6 and .01 > errors[-1] < errors[-2] < errors[-3], "heat slab")
ledger = rows(out/"ledger.csv")
for k, tolerance in zip(("max_mass_kg", "max_heat_J", "max_volume_m3"), (1e-12, 1e-8, 3e-17)):
    values = [float(r[k]) for r in ledger]
    print(len(ledger), k, "%.7g" % max(values))
    need(all(0 <= e <= tolerance for e in values), k)

end = {(r["case"], int(r["s"])): r for r in rows(out/"endpoints.csv")}
hist = rows(out/"history.csv")
for r in hist:
    case = r["case"]
    if case in ("equalSealed", "subThreshold", "inert"):
        need(abs(float(r["height_mm"])-20) < 1e-10, case)
    if case in ("retained", "equalSealed", "denserLiquid", "inert", "allConvertible", "subThreshold"):
        need(float(r["collected_g"]) == 0, case)
    if case in ("inert", "subThreshold"):
        need(float(r["liquid_g"]) == 0, case)
    if case == "standard" and int(r["s"]) <= 180:
        for alt in ("noReturn", "continued"):
            if (alt, int(r["s"])) in end:
                need(dict(r, case=alt) == end[alt, int(r["s"])], "prefix")
    need(abs(float(r["height_mm"])-float(r["phase_mm"])+float(r["loss_mm"])
             - float(end[case, 0]["height_mm"])+float(end[case, 0]["phase_mm"])) < 1e-9, "volume identity")
for case in ("retained", "standard", "denserLiquid", "equalOpen"):
    series = [r for r in hist if r["case"] == case]
    hi = max(series, key=lambda r: float(r["height_mm"]))
    print(case, "maximum sampled mm", hi["height_mm"], "at", hi["s"], "s")
need(float(end["standard", 540]["liquid_g"]) == 0 and float(end["standard", 540]["collected_g"]) > 0,
     "absolute cooling and withdrawal check")
print("pair, endpoint changes [mm g K share], max across six sampled times [same],"
      " max profile differences [K w f] against nested pair averages in material coordinates")
keys = ("height_mm", "collected_g", "mean_C", "liquid_per_original_active")
for label, levels in (("space", [4,8,16,32,64,128]), ("time", [2,4,8,16,32,64,128])):
    for coarse, fine in zip(levels, levels[1:]):
        a, b = label+str(coarse), label+str(fine)
        final = diffs(end[a,720], end[b,720], keys)
        multi, local = [], []
        for sec in [30,64,180,360,540,720]:
            multi.append(diffs(end[a,sec], end[b,sec], keys))
            size = int(end[a,sec]["n"])
            stride = int(end[b,sec]["n"])//size
            for j in range(size):
                vals = [observed[b,sec,stride*j+l] for l in range(stride)]
                avg = {k: sum(float(r[k]) for r in vals)/stride for k in ("T_C", "w", "f")}
                local.append(diffs(observed[a,sec,j], avg, avg.keys()))
        print(a,b, numbers(final), "|", numbers(map(max, zip(*multi))), "|", numbers(map(max, zip(*local))))
        if fine in levels[-2:]:
            need(all(x < tol for x, tol in zip(final, (.01,.01,.05,.01))), label+" endpoint accuracy")
print("PASS nominal independent checks. No calibration.")
