#!/usr/bin/env python3
"""Reproduce controlled station histories on isolated old and current class paths.

Use Python 3.9+ and a JDK 21. No app, Swift, native graphics or network required.
All temperatures are Celsius. See docs/Study.md for the meaning of each table.
"""

import argparse
import csv
import hashlib
import json
import math
import os
import subprocess
import tempfile
from bisect import bisect_left
from contextlib import contextmanager
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RESEARCH = ROOT / "research"
BASELINE = ROOT / "lib/gastronomica-0.4.0.jar"
REVISED = ROOT / "lib/gastronomica-0.5.0.jar"
PROTOCOLS = json.loads((RESEARCH / "protocols.json").read_text())
GRIDS = (16, 24, 32, 40, 48, 64, 80, 96)
SAMPLE_FIELDS = ("seconds", "onPan", "turned", "initialG", "massG", "evaporatedG", "condensedG",
                 "dripG", "evaporationGPS", "dripGPS", "heatJ", "vaporJ", "dripJ", "storedJ",
                 "conversionJ", "gasJ", "initialJ", "residualJ", "residualG", "liquidFatG")
CELL_FIELDS = ("temperatureC", "moisture", "activity", "coagulated", "denatured", "browning",
               "degradation", "porosity", "gel", "stiffness", "mobility", "crust", "decomposition")
DETAIL_FIELDS = ("massG", "waterG", "associatedG", "mobileG", "proteinG", "fatG", "liquidFatG",
                 "volumeMm3", "densityKgM3", "conductivityWPerMK", "maillardG", "caramelG")


def check(condition, message):
    if not condition:
        raise ValueError(message)


def jdk(tool):
    if "JAVA_HOME" in os.environ:
        return str(Path(os.environ["JAVA_HOME"]) / "bin" / tool)
    return tool


def compile_java(temp, legacy):
    folder = RESEARCH / "legacy" if legacy else RESEARCH / "mechanics" / "legacy"
    jar = BASELINE if legacy else REVISED
    check(jar.is_file(), "Missing " + str(jar))
    dest = Path(temp) / folder.name
    dest.mkdir()
    sources = sorted(folder.glob("*.java"))
    if legacy:
        sources += [RESEARCH / "ColumnStudy.java", RESEARCH / "LegacyContact.java"]
    subprocess.run([jdk("javac"), "--release", "21", "-encoding", "UTF-8", "-cp", str(jar),
                    "-d", str(dest), *map(str, sources)], check=True)
    print("JAR", jar.name, "SHA256", hashlib.sha256(jar.read_bytes()).hexdigest(), flush=True)
    return [jdk("java"), "-Xmx128m", "-cp", os.pathsep.join((str(dest), str(jar)))]


@contextmanager
def worker(cmd):
    with subprocess.Popen(cmd + ["LabEngine"], stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                          text=True, encoding="utf-8") as proc:
        def send(action):
            print(action, file=proc.stdin, flush=True)
            line = proc.stdout.readline()
            check(line, "Worker stopped on " + action)
            state = json.loads(line)
            check("error" not in state, action + " — " + state.get("error", ""))
            check(abs(state["residualJ"]) < 1e-5, "Excessive energy residual")
            check(abs(state["residualG"]) < 1e-8, "Excessive mass residual")
            return state

        try:
            yield send
        finally:
            if proc.poll() is None:
                print("quit", file=proc.stdin, flush=True)
            check(proc.wait(timeout=10) == 0, "Java worker error")


def history(send, mode, spec):
    suffix = "" if mode == "legacy" else " " + mode
    state = send(spec["command"] + suffix)
    initial = state["regions"]
    check(state.get("moving", False) == (mode in {"moving", "rim"}), "Geometry mode mismatch")
    check(state.get("rim", False) == (mode == "rim"), "Rim mode mismatch")
    times = set(spec["times"])
    if "interval" in spec:
        times.update(range(0, max(times) + 1, spec["interval"]))
    for target in sorted(times):
        while state["seconds"] < target:
            step = min(60, target - int(state["seconds"]))
            state = send("step " + str(step))
        check(state["seconds"] == target, "Clock mismatch")
        # 0.5 moving presets use 50% water-volume closure and isotropic face scaling.
        # Verify from independent initial and current observables, down to the material cell.
        for start, now in zip(initial, state["regions"]):
            v0 = start["depthMm"] * start["faceMm2"]
            total = 0
            for old, new in zip(start["cells"], now["cells"]):
                v = old["volumeMm3"]
                if mode in {"moving", "rim"}:
                    v += 500 * (new["waterG"] - old["waterG"])
                total += v
                check(abs(v - new["volumeMm3"]) < 1e-7, "Volume change inconsistent with local water")
                check(abs(new["mobileG"] + new["associatedG"] - new["waterG"]) < 1e-9, "Partition failure")
                if mode != "legacy":
                    rho = 1e6 * new["massG"] / v
                    check(abs(rho - new["densityKgM3"]) < 1e-6, "Density mismatch")
            check(abs(now["faceMm2"] - start["faceMm2"] * (total/v0)**(2/3)) < 1e-6, "Area mismatch")
        yield state
        event = spec.get("after", {}).get(str(target))
        if event:
            state = send(event)


def emit(output, rows):
    def compact(value):
        return format(value, ".10g") if isinstance(value, float) else value

    with output.open("w", newline="") as file:
        writer = csv.writer(file, lineterminator="\n")
        writer.writerow(rows[0])
        for row in rows:
            check(rows[0].keys() == row.keys(), "Mismatched CSV keys")
            writer.writerow(compact(row[k]) for k in rows[0])


def centres(region):
    """Original A-face coordinate, derived independently from cell volumes."""
    result, x = [], 0.
    for cell in region["cells"]:
        width = cell["volumeMm3"] / region["faceMm2"]
        check(width > 0, "Expected positive cell volume")
        result.append(x + width / 2)
        if "centerMm" in cell:
            check(abs(result[-1] - cell["centerMm"]) <= 1e-7, "Cell centre disagrees with volume")
        x += width
    check(abs(x - region["depthMm"]) <= 1e-7, "Integrated depth mismatch")
    return result


def interpolate(x, points, cells, field="temperatureC"):
    """Between adjacent centres only. Never extrapolate outside the grid."""
    n = bisect_left(points, x)
    if n < len(points) and abs(points[n] - x) < 1e-12:
        return cells[n][field]
    check(0 < n < len(points), "Sample outside centre interval")
    f = (x - points[n-1]) / (points[n] - points[n-1])
    return (1-f) * cells[n-1][field] + f * cells[n][field]


def reduce_state(key, mode, state, observations, profiles):
    all_cells = [c for r in state["regions"] for c in r["cells"]]
    check(abs(sum(c["massG"] for c in all_cells) - state["massG"]) < 1e-8, "Cell mass mismatch")
    sample = {"experiment": key, "model": mode, **{k: state[k] for k in SAMPLE_FIELDS}}
    sample["edgeJ"] = state.get("edgeJ")
    # No gaseous products in these histories. The total boundary heat includes edge convection.
    m = state["initialG"] + state["condensedG"] - state["evaporatedG"] - state["dripG"]
    h = (state["initialJ"] + state["heatJ"] + state["conversionJ"] -
         state["vaporJ"] - state["dripJ"] - state["gasJ"])
    check(abs(m-state["massG"]) < 1e-8, "Independent sample mass balance failed")
    check(abs(h-state["storedJ"]) < 1e-5, "Independent sample energy balance failed")
    sample["waterG"] = sum(c["waterG"] for c in all_cells)
    sample["fatG"] = sum(c["fatG"] for c in all_cells)
    sample["volumeMm3"] = sum(c["volumeMm3"] for c in all_cells)
    sample["planAreaMm2"] = sum(r["faceMm2"] for r in state["regions"])
    if mode != "legacy":
        check(abs(sum(x["linkJ"] for x in state["regions"])) < 1e-7, "Inter-region heat imbalance")
        for region_key, total_key in (("localVaporGPS","evaporationGPS"), ("localDripGPS","dripGPS")):
            check(abs(sum(x[region_key] for x in state["regions"]) - state[total_key]) < 1e-10,
                  "Local loss rates disagree with total")
    for r in state["regions"]:
        cells = r["cells"]
        points = centres(r)
        middle = interpolate(r["depthMm"]/2, points, cells)
        if "midC" in r:
            check(abs(middle - r["midC"]) < 1e-7, "Midplane temperature differs")
        row = dict(sample, region=r["name"], depthMm=r["depthMm"], faceMm2=r["faceMm2"],
                   surfaceAC=r.get("surfaceAC"), surfaceBC=r.get("surfaceBC"),
                   linkJ=r.get("linkJ"),
                   localVaporGPS=r.get("localVaporGPS"), localDripGPS=r.get("localDripGPS"),
                   regionWaterG=sum(c["waterG"] for c in cells), regionMassG=sum(c["massG"] for c in cells),
                   centreC=middle, bottomC=cells[-1 if state["turned"] else 0]["temperatureC"],
                   topC=cells[0 if state["turned"] else -1]["temperatureC"])
        for field in CELL_FIELDS:
            present = field in cells[0]
            row["A_" + field] = cells[0].get(field)
            row["B_" + field] = cells[-1].get(field)
            row["mid_" + field] = interpolate(r["depthMm"]/2, points, cells, field) if present else None
            if field != "temperatureC":
                row["avgV_" + field] = (sum(c["volumeMm3"] * c[field] for c in cells) /
                                        sum(c["volumeMm3"] for c in cells)) if present else None
        for field in ("maillardG", "caramelG"):
            row["region_" + field] = sum(c[field] for c in cells) if field in cells[0] else None
        observations.append(row)
        if state["seconds"] in PROTOCOLS[key].get("saveProfiles", []):
            for i, (x, c) in enumerate(zip(points, cells)):
                profiles.append(dict(experiment=key, model=mode, seconds=state["seconds"],
                                     region=r["name"], indexA=i, centreMm=x,
                                     **{name: c.get(name) for name in CELL_FIELDS + DETAIL_FIELDS}))


def convergence(send, mode, supplements):
    cases = []
    for n in GRIDS:
        protocol = {"command": f"new steak 38452 28 8 {n} 210 22 250", "times": [180]}
        s = next(history(send, mode, protocol))
        r = s["regions"][0]
        points, cells = centres(r), r["cells"]
        t = cells[0]["temperatureC"]
        if mode == "legacy":
            reported, k = supplements[n]
            check(reported == t, "Baseline contact probe/worker disagreement")
        else:
            k = cells[0]["conductivityWPerMK"]
        # Reconstruct through the half-cell and the contact film in series.
        w = s["h"] * (points[0] / 1000) / k
        surface = (w * s["panC"] + t) / (1 + w)
        if mode != "legacy":
            check(abs(r["surfaceAC"] - surface) < 1e-6, "Unexpected contact reconstruction")
        row = dict(model=mode, cells=n, depthMm=r["depthMm"], faceMm2=r["faceMm2"],
                   massG=s["massG"], centreC=interpolate(r["depthMm"]/2, points, cells),
                   surfaceC=surface, firstDepthMm=points[0], firstC=t, firstK_W_mK=k,
                   firstMoisture=cells[0]["moisture"], firstBrowning=cells[0]["browning"])
        for depth in (1, 2, 5, 10):
            row["C_at_" + str(depth) + "mm"] = interpolate(depth, points, cells)
        cases.append(row)
    return cases


def diagnostic(cmd, dest):
    rows = subprocess.check_output(cmd + ["LegacyContact", *map(str, GRIDS)], text=True)
    extra = {}
    for line in rows.splitlines():
        n, first, k = line.split(",")
        extra[int(n)] = float(first), float(k)
    with (dest / "ablations.csv").open("w") as file:
        subprocess.run(cmd + ["ColumnStudy"], stdout=file, check=True)
    return extra


def verify_reference(dest, rows):
    # Original app run captured before changing either project, at a different batch cadence.
    by_id = {(r["experiment"], r["model"], r["region"], int(r["seconds"])): r for r in rows}
    with (RESEARCH / "legacy-worker.csv").open() as file:
        prior = list(csv.DictReader(file))
    check(len(prior) == 124, "Incomplete original worker trace")
    for old in prior:
        match = by_id[old["experiment"], "legacy", old["region"], int(old["seconds"])]
        for field in ("massG", "evaporatedG", "dripG", "heatJ", "bottomC", "centreC", "topC"):
            check(math.isclose(float(old[field]), match[field], rel_tol=1e-8, abs_tol=1e-8),
                  f"Installed worker mismatch at {old['experiment']} {old['seconds']} {field}")
    if any(r["model"] == "fixed" for r in rows):
        for (exp, model, region, t), a in by_id.items():
            if model != "legacy":
                continue
            b = by_id[exp, "fixed", region, t]
            for field in ("massG", "heatJ", "bottomC", "centreC", "topC", "mid_coagulated", "mid_degradation"):
                check(math.isclose(a[field], b[field], rel_tol=1e-8, abs_tol=1e-8),
                      f"Fixed reference drift at {exp} {t} {field}")

    # The 5 and 15 mm direct projections must reproduce the station columns independently.
    reference = {(a["region"], int(a["seconds"])): a for a in rows
                 if a["model"] == "legacy" and a["experiment"] == "egg260"}
    comparisons = 0
    with (dest / "ablations.csv").open() as file:
        for row in csv.DictReader(file):
            name = {"reference": "Thick white", "dome15": "Yolk"}.get(row["case"])
            s = reference.get((name, int(row["seconds"])))
            if s:
                for key in ("bottomC", "centreC", "topC"):
                    check(math.isclose(float(row[key]), s[key], abs_tol=1e-8), "Projection mismatch")
                comparisons += 1
    check(comparisons >= 2 * len(PROTOCOLS["egg260"]["times"]), "Missing reference pairs")


def dashboard(folder):
    """Bundle just the plotted columns. An empty CSV field remains null."""
    columns = {
        "observations": "experiment region model seconds B_temperatureC A_temperatureC centreC massG waterG "
                        "evaporatedG volumeMm3 faceMm2 depthMm regionWaterG B_moisture avgV_coagulated avgV_gel "
                        "avgV_mobility avgV_stiffness avgV_crust avgV_decomposition localVaporGPS localDripGPS linkJ edgeJ",
        "profiles": "experiment region model seconds centreMm temperatureC moisture densityKgM3 conductivityWPerMK "
                    "porosity coagulated gel mobility stiffness crust decomposition browning degradation",
        "convergence": "model cells surfaceC firstC firstDepthMm C_at_1mm C_at_2mm C_at_5mm C_at_10mm centreC massG",
        "ablations": "case seconds topC centreC bottomC resistance_m2K_W contactW vapourOutW filmNetOutMgS "
                     "ventOutMgS waterG topK_W_mK topPorosity topActivity"
    }
    data = {}
    for name, fields in columns.items():
        keys = fields.split()
        with (folder / (name + ".csv")).open() as source:
            def number(k, value):
                if k in {"experiment", "case", "region", "model"}:
                    return value
                if value == "":
                    return None
                return float(format(float(value), ".8g"))

            values = [[number(k, r[k]) for k in keys] for r in csv.DictReader(source)]
        data[name] = [keys, values]
    html = Path(__file__).with_suffix(".html").read_text(encoding="utf-8")
    encoded = json.dumps(data, separators=(",", ":"), allow_nan=False).replace("<", "\\u003c")
    (folder / "index.html").write_text(html.replace("__DATA__", encoded), encoding="utf-8")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--legacy-only", action="store_true")
    parser.add_argument("--out", type=Path, default=ROOT/"build/study")
    args = parser.parse_args()
    args.out.mkdir(exist_ok=True, parents=True)
    observations, profiles, grids = [], [], []
    with tempfile.TemporaryDirectory() as temp:
        legacy = compile_java(temp, True)
        supplements = diagnostic(legacy, args.out)
        runs = [("legacy", legacy)]
        if not args.legacy_only:
            revised = compile_java(temp, False)
            runs.extend([("fixed", revised), ("moving", revised), ("rim", revised)])
        for mode, cmd in runs:
            with worker(cmd) as send:
                for key, spec in PROTOCOLS.items():
                    if mode == "legacy" and spec.get("needsCurrent"):
                        continue
                    if mode == "rim" and not spec.get("compareRim"):
                        continue
                    print(mode, key, flush=True)
                    for state in history(send, mode, spec):
                        reduce_state(key, mode, state, observations, profiles)
                if mode != "rim":
                    grids.extend(convergence(send, mode, supplements))
    verify_reference(args.out, observations)
    emit(args.out / "observations.csv", observations)
    emit(args.out / "profiles.csv", profiles)
    emit(args.out / "convergence.csv", grids)
    if not args.legacy_only:
        dashboard(args.out)
    print("Checked mass, energy, coordinates, probes and old station equivalence.")
    print(f"{len(observations)} region observations, {len(profiles)} cells, {len(grids)} refinements.")


if __name__ == "__main__":
    main()
