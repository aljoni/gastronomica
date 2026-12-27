"""Check the Phase IV resolution study and compare synchronised observations.

Distances are maximum absolute differences over the 1,501 shared seconds.
The reference mesh is a comparator with its own uncertainty. The joint
comparison uses 64 cells and 8 Hz within each arm. Space and time columns
hold the other parameter fixed. Challenge rows have no paired comparator.
Door differences are signed opened minus closed. Every-step extrema and
aperture counts come from steps.csv, including subsecond observations.
"""
import csv
import math
import re
import sys
from pathlib import Path

AREA = math.pi * .032**2
ARMS = ("closed", "opened", "popover_240", "instant_rewet")
SIZES, RATES = (8, 16, 32, 64), (2, 4, 8)
CASES = [(a, n, h) for a in ARMS for n in SIZES for h in RATES]
CASES += [(a, n, 4) for a in ("fixed_channels", "free_diffusion") for n in SIZES]
# The independent five-second exports include seven of the resolution trials.
MATCH = {("closed", 8, 4): "coarse_space", ("closed", 32, 4): "fine_space",
         ("closed", 16, 2): "coarse_time", ("closed", 16, 8): "fine_time",
         **{(arm, 16, 4): arm for arm in ARMS[:3]}}
FIELDS = ("depth_m", "centre_C", "mass_kg", "gap_m3", "contact_m2",
          "broken_bands", "detached_bands", "interface_J", "peak_dispersed")


def check(test, key, message):
    if not test:
        raise ValueError(f"{key} {message}")


def read(root, name):
    with (root / name).open(encoding="utf-8", newline="") as fp:
        source = csv.DictReader(fp, strict=True)
        keys = source.fieldnames
        check(keys and len(set(keys)) == len(keys), name, "header")
        for row in source:
            check(None not in row and all(row.values()), name, f"row {source.line_num}")
            for field in row.keys() - {"arm", "status"}:
                row[field] = float(row[field])
                check(math.isfinite(row[field]), name, f"nonfinite {field} row {source.line_num}")
            yield row


def row_for(source, key):
    row = next(source, None)
    check(row and (row["arm"], row["cells"], row["hz"]) == key, key, "missing or reordered row")
    return row


def validate_steps(key, r):
    arm, n, hz = key
    duration = r["accepted_s"]
    check(0 < duration <= 1500 and (duration*hz).is_integer(), key, "acceptance time")
    # These failures are part of this reference experiment. Changes in the
    # solver or the failure mode call for review before revising this list.
    if arm == "fixed_channels":
        found = re.fullmatch(r"Incompatible pore state at (\S+) C", r["status"])
        check(found and .01 <= float(found[1]) <= 275 and duration < 1500, key, "pore guard")
    elif arm == "free_diffusion" and n >= 32:
        found = re.fullmatch(r"Void dilation outside domain: (\S+)", r["status"])
        check(found and 100 <= float(found[1]) < math.inf and duration < 1500, key, "dilation guard")
    else:
        check(r["status"] == "complete" and duration == 1500, key, "unexpected stop")
    check(0 <= r["max_error_J"] < 1e-5 and 0 <= r["max_error_kg"] < 1e-10, key, "ledger")
    check(0 <= r["peak_combined_gap_m"] < r["peak_depth_m"] and r["peak_gauge_Pa"] >= 0
          and 0 < r["peak_dispersed"] < 1, key, "peak bounds")
    check(0 <= r["reversal_ms"] <= r["peak_speed_ms"] and
          r["peak_speed_ms"]/hz <= r["variation_m"] + 1e-14, key, "motion bounds")
    for field in ("first_split_s", "first_debond_s", "first_high_void_s"):
        t = r[field]
        check(t == -1 or (0 < t <= duration and (t*hz).is_integer()), key, field)
    check((r["first_high_void_s"] > 0) == (r["peak_dispersed"] >= .74), key, "dispersion warning")
    for field in ("openings", "closures"):
        check(r[field].is_integer() and 0 <= r[field] <= 4*hz*duration, key, field)
    check(0 <= r["openings"] - r["closures"] <= 4, key, "outstanding apertures")
    check((r["openings"] > 0) == (r["peak_combined_gap_m"] > 0) and
          (r["openings"] == 0 or r["first_split_s"] > 0), key, "opening without separation")


def series(source, key, r):
    samples = []
    for t in range(int(r["accepted_s"]) + 1):
        x = row_for(source, key)
        check(x["s"] == t, key, f"time {t}")
        check(0 < x["depth_m"] <= r["peak_depth_m"] and 0 < x["mass_kg"] and
              .01 <= x["centre_C"] <= 275, key, f"inventory at {t}")
        check(0 <= x["gap_m3"] <= AREA*r["peak_combined_gap_m"] + 1e-16 and
              x["gap_m3"] < AREA*x["depth_m"] and
              0 <= x["contact_m2"] <= math.pi*.064*.030 + 1e-15, key, f"geometry at {t}")
        check(0 < x["peak_dispersed"] <= r["peak_dispersed"] and
              (x["peak_dispersed"] < .74 or 0 < r["first_high_void_s"] <= t), key, f"void at {t}")
        for count, first in (("broken_bands", "first_split_s"), ("detached_bands", "first_debond_s")):
            check(x[count].is_integer() and 0 <= x[count] <= 4 and
                  (x[count] > 0) == (0 < r[first] <= t), key, f"{count} at {t}")
        check((x["interface_J"] > 0) == bool(x["broken_bands"] + x["detached_bands"]) and
              x["interface_J"] >= 0 and (x["gap_m3"] == 0 or x["broken_bands"] > 0),
              key, f"interface history at {t}")
        if samples:
            old = samples[-1]
            for k in ("broken_bands", "detached_bands", "interface_J"):
                check(x[k] >= old[k], key, f"{k} decreased at {t}")
            check(abs(x["depth_m"] - old["depth_m"]) <= r["peak_speed_ms"] + 1e-14,
                  key, f"speed at {t}")
        samples.append(x)
    variation = math.fsum(abs(b["depth_m"] - a["depth_m"]) for a, b in zip(samples, samples[1:]))
    check(variation <= r["variation_m"] + 1e-12, key, "motion omitted from total variation")
    if r["accepted_s"] == samples[-1]["s"]:
        active = r["openings"] - r["closures"]
        check(active <= samples[-1]["broken_bands"] and bool(active) == bool(samples[-1]["gap_m3"]),
              key, "terminal apertures")
    return samples


def match_traces(root, histories):
    expected = {arm: key for key, arm in MATCH.items()}
    next_s = dict.fromkeys(expected, 0)
    for x in read(root, "traces.csv"):
        arm = x["arm"]
        if arm not in expected:
            continue
        t = next_s[arm]
        key = expected[arm]
        check(t <= 1500 and x["s"] == t, key, f"trace time {t}")
        y = histories[key][t]
        for k in FIELDS[:-1]:
            # Separate exports multiply the sum of widths by area or
            # distribute the area factor before summation.
            tol = 1e-16 if k == "gap_m3" else 0
            check(abs(x[k] - y[k]) <= tol, key, f"trace mismatch {k} at {t}")
        next_s[arm] += 5
    check(set(next_s.values()) == {1505}, "traces.csv", "missing study")


def comparison(key, r, histories):
    arm, n, hz = key
    run = histories[key]
    row = dict(arm=arm, cells=n, hz=hz, accepted_s=r["accepted_s"], status=r["status"],
               peak_gain_mm=(r["peak_depth_m"] - run[0]["depth_m"])*1000,
               peak_combined_gap_mm=1000*r["peak_combined_gap_m"],
               peak_dispersed=r["peak_dispersed"], openings=int(r["openings"]),
               closures=int(r["closures"]), variation_mm=1000*r["variation_m"],
               max_error_J=r["max_error_J"], max_error_kg=r["max_error_kg"])
    for tag, size, rate in (("joint", 64, 8), ("space", 64, hz), ("time", n, 8)):
        for k, mult, unit in (("depth_m", 1000, "depth_mm"), ("gap_m3", 1e6, "gap_mL"),
                              ("centre_C", 1, "centre_K"), ("mass_kg", 1000, "mass_g"),
                              ("contact_m2", 1e4, "contact_cm2")):
            value = ""
            if arm in ARMS:
                other = histories[arm, size, rate]
                value = mult*max(abs(x[k] - y[k]) for x, y in zip(run, other))
            row[f"{tag}_max_abs_{unit}"] = value
    return row


def door(histories):
    for n in SIZES:
        for hz in RATES:
            a = histories["opened", n, hz]
            b = histories["closed", n, hz]
            for t in range(481):
                check(all(a[t][k] == b[t][k] for k in FIELDS), (n, hz), f"pre-door mismatch at {t}")
            for t in (600, 1200, 1500):
                diff = {k: a[t][k] - b[t][k] for k in FIELDS}
                yield dict(cells=n, hz=hz, s=t, opened_minus_closed_mm=1000*diff["depth_m"],
                           centre_delta_K=diff["centre_C"], mass_delta_g=1000*diff["mass_kg"],
                           gap_delta_mL=1e6*diff["gap_m3"], contact_delta_cm2=1e4*diff["contact_m2"],
                           broken_delta=int(diff["broken_bands"]), detached_delta=int(diff["detached_bands"]),
                           interface_delta_J=diff["interface_J"])


def write(path, rows):
    check(not path.is_symlink(), path, "unexpected symbolic link")
    with path.open("w", encoding="ascii", newline="") as fp:
        out = csv.DictWriter(fp, fieldnames=list(rows[0]), lineterminator="\n")
        out.writeheader()
        out.writerows(rows)


def main(root):
    runs = read(root, "steps.csv")
    grid = read(root, "grid.csv")
    steps, histories = {}, {}
    for key in CASES:
        r = row_for(runs, key)
        validate_steps(key, r)
        steps[key] = r
        histories[key] = series(grid, key, r)
    check(next(runs, None) is None and next(grid, None) is None, root, "extra trials")
    match_traces(root, histories)
    differences = list(door(histories))
    distances = [comparison(k, steps[k], histories) for k in CASES]
    write(root / "refinement.csv", distances)
    write(root / "door-grid.csv", differences)
    print(f"PASS {len(steps)} grids, {sum(map(len, histories.values()))} observations, "
          f"{len(MATCH)} shared traces and {len(differences)} matched door contrasts")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
