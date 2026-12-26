#!/usr/bin/env python3
"""Reproduce dry and butter station trials with the Java worker. JDK 21 and Python 3.9+."""
import argparse
import csv
import hashlib
import json
import math
import os
import subprocess
import tempfile
from contextlib import contextmanager
from pathlib import Path
from statistics import mean

ROOT = Path(__file__).resolve().parents[1]
INPUTS = ROOT / "research/medium"
LOCK = "92a81c9d87a709a716fa845a7ec101b6c816c871610deed39c246b8334eac0b8"
FOOD = ("seconds onPan turned panC ambientC h initialG massG condensedG evaporatedG dripG "
        "initialJ heatJ conversionJ vaporJ dripJ gasJ storedJ residualJ residualG").split()
MEDIUM = ("seconds initialKg initialTemperatureC massKg solidFatKg liquidFatKg fatKg waterKg "
          "solidsKg temperatureC enthalpyJ initialJ areaM2 vaporKgPerS evaporatedKg vaporJ "
          "panJ airJ toFoodJ dripKg dripJ browning degradation foam residualKg residualJ "
          "coverage blockVolumeM3 filmVolumeM3 filmAreaM2 filmFatKg proteinKg lactoseKg maillardKg "
          "filmLiquidFatKg boilingKgPerS").split()


def check(ok, message):
    if not ok:
        raise ValueError(message)


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def jdk(tool):
    return str(Path(os.environ["JAVA_HOME"]) / "bin" / tool) if "JAVA_HOME" in os.environ else tool


def compile_worker(dest, jar):
    files = sorted((ROOT / "research" / "mechanics" / "legacy").glob("*.java")) + [INPUTS / "ButterProbe.java"]
    subprocess.run([jdk("javac"), "--release", "21", "-encoding", "UTF-8", "-cp", str(jar),
                    "-d", dest, *map(str, files)], check=True)
    return [jdk("java"), "-Xmx160m", "-cp", os.pathsep.join((dest, str(jar)))]


@contextmanager
def station(java):
    with subprocess.Popen([*java, "LabEngine"], stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                          encoding="utf8") as proc:
        def send(command):
            print(command, file=proc.stdin, flush=True)
            line = proc.stdout.readline()
            check(line, "No worker response")
            result = json.loads(line)
            check("error" not in result, f"{command[:45]} — {result.get('error')}")
            return result

        try:
            yield send
        finally:
            if proc.poll() is None:
                print("quit", file=proc.stdin, flush=True)
            check(proc.wait(timeout=10) == 0, "Worker failed")


def compare(java, source):
    """Two distinct assays, reported separately. See docs/MediumStudy.md."""
    with source.open(encoding="utf-8") as src:
        rows = list(csv.DictReader(src))
    temperatures = [float(r["temperatureC"]) for r in rows]
    check(temperatures and len(temperatures) == len(set(temperatures)),
          "Supply one row per assay temperature")
    check(all(0 <= t <= 40 for t in temperatures), "Temperature outside 0 to 40 °C")
    check(all(0 <= float(r["solidFatPercent"]) <= 100 for r in rows),
          "Solid fat outside 0 to 100 percent")
    command = [*java, "ButterProbe", *map(str, temperatures)]
    output = subprocess.check_output(command, text=True).splitlines()
    check(len(output) == len(rows), "Missing API observations")
    for row, line in zip(rows, output):
        t, generic, medium, w = map(float, line.split(","))
        actual = float(row["solidFatPercent"])
        check(t == float(row["temperatureC"]), "Probe temperature mismatch")
        for y, span in [(generic, 12), (medium, 52)]:
            frozen = 100 * min(1, max(0, (36 - t) / span))
            check(abs(y-frozen) < 1e-9, "Implementation differs from frozen curve")
        row.update(genericPct=generic, mediumPct=medium, genericErrorPP=generic-actual,
                   mediumErrorPP=medium-actual, initialWaterFraction=w)
    return rows


def balance(s):
    # Steak contains no fermentative gas. Food fields use grams, medium fields use kg.
    m = s.get("medium") or {}
    uncollected = s["dripG"] / 1000 - m.get("dripKg", 0)
    out_j = s["dripJ"] - m.get("dripJ", 0)
    check(uncollected > -1e-11 and out_j > -1e-5, "Double-counted drip")
    # Internal heat and collected drip cross the food boundary but stay inside this system.
    external_j = s["heatJ"] - m.get("toFoodJ", 0) + m.get("panJ", 0) + m.get("airJ", 0)
    mass_error = ((s["initialG"] + s["condensedG"] - s["evaporatedG"] - s["massG"]) / 1000
                  + m.get("initialKg", 0) - m.get("massKg", 0) - m.get("evaporatedKg", 0)
                  - uncollected)
    energy_error = (s["initialJ"] + m.get("initialJ", 0) + external_j + s["conversionJ"]
                    - s["vaporJ"] - m.get("vaporJ", 0) - s["gasJ"] - out_j
                    - s["storedJ"] - m.get("enthalpyJ", 0))
    check(abs(mass_error) < 1e-11 and abs(s["residualG"]) < 1e-8, "Mass balance failed")
    check(abs(energy_error) < 1e-5 and abs(s["residualJ"]) < 1e-5, "Heat balance failed")
    if m:
        check(abs(m["residualKg"]) < 1e-11 and abs(m["residualJ"]) < 1e-5, "Medium balance failed")
        check(abs(m["solidFatKg"] + m["liquidFatKg"] - m["fatKg"]) < 1e-12, "Lipid partition")
        check(abs(m["massKg"] - m["fatKg"] - m["waterKg"] - m["solidsKg"]) < 1e-12, "Composition")
        check(abs(m["fatKg"] - .811 * m["initialKg"]) < 1e-12, "Lipid inventory changed")
        check(abs(m["waterKg"] + m["evaporatedKg"] - .179*m["initialKg"] - m["dripKg"]) < 1e-11,
              "Unexplained medium water")
        check(all(m[k] >= 0 for k in ("waterKg", "solidFatKg", "liquidFatKg", "filmVolumeM3",
                                      "blockVolumeM3", "filmAreaM2")), "Negative phase")
        if "filmLiquidFatKg" in m:
            check(0 <= m["filmLiquidFatKg"] <= m["liquidFatKg"] + 1e-12, "Unphysical fluid film")
        if "lactoseKg" in m:
            check(abs(m["lactoseKg"] + m["maillardKg"] - .001*m["initialKg"]) < 1e-12,
                  "Lactose pool failed to close")
        check(all(0 <= m[k] <= 1 for k in ("coverage", "browning", "degradation", "foam")), "Bounds")
    return {"uncollectedDripKg": uncollected, "uncollectedDripJ": out_j,
            "externalHeatJ": external_j, "combinedResidualKg": mass_error, "combinedResidualJ": energy_error}


def row(name, action, s):
    m = s.get("medium") or {}
    part = s["regions"][0]
    a, b = part["cells"][0], part["cells"][-1]
    record = {"case": name, "command": action, **{k: s[k] for k in FOOD},
              "centreC": part["midC"], "firstCellC": a["temperatureC"], "lastCellC": b["temperatureC"],
              "firstBrowning": a["browning"], "lastBrowning": b["browning"],
              "waterG": sum(c["waterG"] for r in s["regions"] for c in r["cells"]),
              "rimCentreC": s["regions"][-1]["midC"] if len(s["regions"]) == 2 else None}
    record.update({"medium_" + key: m[key] if m else None for key in MEDIUM})
    record.update(balance(s))
    check(all(math.isfinite(x) for x in record.values() if isinstance(x, float)), "Non-finite result")
    return record


def protocols():
    steak = json.loads((ROOT / "research/protocols.json").read_text())["steak232"]
    for model in ("moving", "fixed", "rim"):
        for addition in ("dry", "butter"):
            events = {int(t): c for t, c in steak["after"].items()}
            if addition == "butter":
                events[0] = "butter 15 4"
            yield model + "_" + addition, steak["command"] + " " + model, events, max(steak["times"])
    yield "warm", steak["command"] + " moving", {0: "butter 15 25", 260: "turn", 400: "rest"}, 868
    yield "delayed", steak["command"] + " moving", {180: "butter 15 4", 260: "turn", 400: "rest"}, 868
    yield "staged", "new steak 38452 28 8 40 20 22 410 moving", {
        0: "butter 15 4", 60: "heat 60 22 410", 120: "heat 110 22 410",
        180: "heat 232 22 410", 260: "turn", 400: "rest"}, 500
    for h in (0, 1200):
        yield f"contact{h}", f"new steak 38452 28 8 40 232 22 {h} moving", {
            0: "butter 15 4", 60: "turn", 120: "rest"}, 180


def run(send, name, command, events, end):
    state = send(command)
    yield row(name, command, state)
    times = set(range(0, end, 10)) | {end} | set(events)
    for start in ({0, 180} if name == "delayed" else {0}):
        times.update(range(start, start + 41))
    for start in events:
        times.update(start + delta for delta in (1, 2, 3, 5, 8, 15, 25) if start + delta < end)
    for t in sorted(times):
        if t:
            cmd = f"step {int(t-state['seconds'])}"
            state = send(cmd)
            check(state["seconds"] == t, "Time mismatch")
            yield row(name, cmd, state)
        if t in events:
            state = send(events[t])
            yield row(name, events[t], state)
            if events[t] == "turn" and state.get("medium"):
                saved = send("save")["checkpoint"]
                first = send("step 1")
                check(send("load " + saved) == state, "Checkpoint observations changed")
                check(send("step 1") == first, "Replay diverged")
                send("load " + saved)


def baseline(rows):
    by_key = {(r["case"], r["seconds"]): r for r in rows if r["command"].startswith("step")}
    count = 0
    with (ROOT / "research/results/observations.csv").open() as src:
        for r in csv.DictReader(src):
            if r["experiment"] != "steak232" or r["model"] == "legacy" or r["region"] == "Rim":
                continue
            item = by_key.get((r["model"] + "_dry", float(r["seconds"])))
            if item:
                for k in ("massG", "centreC", "evaporatedG", "dripG", "storedJ", "heatJ"):
                    check(math.isclose(float(r[k]), item[k], rel_tol=1e-8, abs_tol=1e-8), f"Dry run changed {k}")
                count += 1
    check(count > 0, "No baseline comparisons")
    for (name, t), item in by_key.items():
        if name == "delayed" and t <= 180 and ("moving_dry", t) in by_key:
            ref = by_key["moving_dry", t]
            check(all(item[k] == ref[k] for k in ("massG", "heatJ", "centreC")), "Effect before addition")
        if name == "contact0":
            check(item["medium_toFoodJ"] == 0, "Heat crossed a zero-conductance interface")
        if not item["onPan"] and item["medium_massKg"] is not None:
            before = by_key[name, 120 if name.startswith("contact") else 400]
            for key in ("medium_toFoodJ", "medium_dripKg", "medium_dripJ"):
                check(item[key] == before[key], f"Transfer continued during rest at {name} {t}")
            check(item["medium_coverage"] == 0, "Coverage while off pan")
    return count


def write_csv(path, rows):
    with path.open("w", newline="") as file:
        writer = csv.DictWriter(file, fieldnames=rows[0].keys(), lineterminator="\n")
        writer.writeheader()
        writer.writerows({k: format(x, ".12g") if isinstance(x, float) else x for k, x in r.items()} for r in rows)


def chart(path, data):
    """Small offline figure. Join recorded samples only, without smoothing."""
    svg = ['<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 980 552">',
           '<title>Simulated 28 mm steak, 232 °C reservoir</title>',
           '<rect width="980" height="552" fill="#f8f7f4"/>',
           '<g font-family="Helvetica,Arial,sans-serif" fill="#1e353d" font-size="13">']
    def text(x, y, title, size=13, anchor="start", fill="#1e353d"):
        svg.append(f'<text x="{x}" y="{y}" text-anchor="{anchor}" fill="{fill}" font-size="{size}">{title}</text>')
    text(26, 34, "Simulated steak · 28 mm · moving geometry", 23)
    text(26, 56, "Prescribed pan at 232 °C   /   Turn at 260 s   /   Rest after 400 s")
    series = [("moving_dry", "Dry pan", "#176c75"), ("moving_butter", "15 g butter at 4 °C", "#b44d20")]
    for i, (_, label, color) in enumerate(series):
        x = 655 + 123*i
        svg.append(f'<path d="M{x} 39 h20" stroke="{color}" stroke-width="3"/>')
        text(x+28, 44, label, fill=color)
    panels = [("A · Initial contact cell (°C)", "firstCellC", 40, 0, 120),
              ("B · Butter water remaining (g)", "medium_waterKg", 40, 0, 3),
              ("C · Steak centre (°C)", "centreC", 868, 0, 50),
              ("D · Steak mass (g)", "massG", 868, 260, 300)]
    for index, (name, key, duration, low, high) in enumerate(panels):
        x0, y0 = 65 + index % 2*474, 106 + index // 2*225
        x = lambda t: x0 + 393*t/duration
        y = lambda v: y0 + 147*(high-v)/(high-low)
        text(x0, y0-15, name, 16)
        for v in (low, (low+high)/2, high):
            text(x0-10, y(v)+4, f"{v:g}", anchor="end")
            svg.append(f'<path d="M{x0} {y(v)} h393" stroke="#c8d3d5"/>')
        for t in ([0,10,20,30,40] if duration==40 else [0,260,400,600,868]):
            text(x(t), y0+168, f"{t} s", anchor="middle")
            if t in (260,400):
                svg.append(f'<path d="M{x(t)} {y0} v147" stroke="#809ca4" stroke-dasharray="4 4"/>')
        for label, _, color in series:
            points = []
            for r in data:
                if r["case"] != label or r["seconds"] > duration or r[key] is None:
                    continue
                v = r[key] * (1000 if key.endswith("Kg") else 1)
                check(low <= v <= high, f"Figure clipping {key}")
                points.append(f'{x(r["seconds"]):.2f},{y(v):.2f}')
            if points:
                coords = " ".join(points)
                svg.append(f'<polyline points="{coords}" stroke="{color}" stroke-width="2.6" fill="none"/>')
    text(26, 538, "Lab worker observations · A and B show the first 40 s · C and D show 868 s · Simulation only")
    path.write_text("\n".join(svg + ["</g></svg>"]) + "\n", encoding="utf8")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", type=Path, default=ROOT / "build/medium")
    parser.add_argument("--jar", type=Path, default=ROOT / "lib/gastronomica-0.5.0.jar")
    parser.add_argument("--reference", type=Path, help="Private NMR control CSV")
    parser.add_argument("--market", type=Path, help="Private calorimetric means CSV")
    args = parser.parse_args()
    check(sha(INPUTS / "butter-protocol.md") == LOCK, "Comparison plan changed")
    with tempfile.TemporaryDirectory() as temp:
        java = compile_worker(temp, args.jar)
        assays = {name: compare(java, path) for name, path in
                  (("reference", args.reference), ("market", args.market)) if path}
        with station(java) as send:
            data = [r for plan in protocols() for r in run(send, *plan)]
    report = dict(coreSha256=sha(args.jar), planSha256=LOCK,
                  dryMatches=baseline(data), observations=len(data),
                  maxAbsKg=max(abs(r["combinedResidualKg"]) for r in data),
                  maxAbsJ=max(abs(r["combinedResidualJ"]) for r in data))
    for name, rows in assays.items():
        report[name] = dict(genericMAEpp=mean(abs(r["genericErrorPP"]) for r in rows),
                            mediumMAEpp=mean(abs(r["mediumErrorPP"]) for r in rows))
    args.out.mkdir(parents=True, exist_ok=True)
    chart(args.out / "profiles.svg", data)
    write_csv(args.out / "runs.csv", data)
    (args.out / "summary.json").write_text(json.dumps(report, indent=2) + "\n")
    print(json.dumps(report, indent=2))


if __name__ == "__main__":
    main()
