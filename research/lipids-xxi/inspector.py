"""Package paired, recorded 16-layer snapshots into a standalone HTML file."""
import argparse
import csv
import json
from math import fsum, isclose, isfinite
from pathlib import Path


DESCRIPTIONS = {
    "Reference": "Open outlet, cycling temperature and load.",
    "Closed": "Sealed outlet under the reference cycle.",
    "NoForce": "Open outlet, zero imposed load.",
    "NoPath": "Open outlet, zero hydraulic mobility.",
    "Elastic": "Elastic frame without permanent set.",
    "FixedYield": "Fixed 5.5 kPa threshold for permanent set.",
    "FixedMobility": "Constant mobility wherever liquid is present.",
    "LowMobility": "One quarter of the reference mobility.",
    "Stiffer": "Twice the reference frame modulus.",
    "Cold": "Bath held at 15 °C under cycling load.",
    "DryStart": "No carrier. Band A starts at 40% of volume.",
    "SteadyLoad": "Constant 4 kPa under the temperature cycle.",
    "NoReheat": "Cooling and reduced load continue to 720 s.",
    "Continuous": "Constant 46 °C bath and 4 kPa load.",
    "Piston": "Piston at 0.4 µm/s under the temperature cycle.",
    "SameRateCold": "Piston at 0.4 µm/s with a 15 °C bath.",
}
HISTORY = ("height_mm load_Pa mean_C mean_set oil_g a_g b_g in_liquid_g crystal_g "
           "out_oil_g out_a_g out_b_g total_out_g bath_J work_J out_J thermal_J "
           "elastic_J hydraulic_J plastic_J error_J base_Pa top_Pa bath_C").split()
FIELDS = ("T_C oil_kg a_kg b_kg la_kg lb_kg z H_J dx_m e frame_Pa p_Pa "
          "face_m3_s phi Y_Pa").split()


def records(path):
    with path.open(encoding="utf-8", newline="") as source:
        for row in csv.DictReader(source):
            if row["case"] in DESCRIPTIONS:
                yield row["case"], row


def values(row, keys):
    numbers = [float(row[k]) for k in keys]
    if not all(map(isfinite, numbers)):
        raise ValueError("Nonfinite measurement")
    return numbers


def check(snapshot, cells, label):
    """Refuse mismatched or incomplete source pairs before drawing them."""
    if len(cells) != 16:
        raise ValueError(f"Missing layer at {label}")
    h = dict(zip(HISTORY, snapshot))
    sums = dict(zip(FIELDS, map(fsum, zip(*cells))))
    pairs = [(h["height_mm"], sums["dx_m"] * 1000),
             (h["mean_C"], sums["T_C"] / 16), (h["thermal_J"], sums["H_J"]),
             (h["mean_set"], sums["z"] / 16),
             (h["in_liquid_g"], 1000 * (sums["oil_kg"] + sums["la_kg"] + sums["lb_kg"])),
             (h["total_out_g"], h["out_oil_g"] + h["out_a_g"] + h["out_b_g"]),
             (h["total_out_g"], (6 - h["height_mm"]) * .36)]
    for component in ("oil", "a", "b"):
        pairs.append((h[component + "_g"], 1000 * sums[component + "_kg"]))
    if not all(isclose(x, y, abs_tol=1e-10, rel_tol=1e-12) for x, y in pairs):
        raise ValueError(f"Inconsistent history and layers at {label}")


def read_run(directory):
    history = {}
    for case, row in records(directory / "history.csv"):
        if int(row["n"]) != 16:
            continue
        t = int(row["s"])
        if t in history.setdefault(case, {}):
            raise ValueError(f"Duplicate history ({case}, {t})")
        history[case][t] = values(row, HISTORY)
    layers = {}
    for case, row in records(directory / "layers.csv"):
        t = int(row["s"])
        if case in history and t in history[case]:
            group = layers.setdefault(case, {}).setdefault(t, {})
            i = int(row["i"])
            if not 0 <= i < 16 or i in group:
                raise ValueError(f"Invalid layer ({case}, {t}, {i})")
            group[i] = values(row, FIELDS)
    stops = {}
    if (directory / "refused.csv").is_file():
        for case, row in records(directory / "refused.csv"):
            stops[case] = values(row, ["last_s", "rejected_end_s"]) + [row["reason"]]

    runs = {}
    for case, description in DESCRIPTIONS.items():
        if case not in history:
            continue
        frames = {}
        for t, group in sorted(layers.get(case, {}).items()):
            cells = [group[i] for i in sorted(group)]
            h = history[case][t]
            check(h, cells, (case, t))
            frames[t] = [h, cells]
        if len(frames) < 2 or min(frames) != 0:
            raise ValueError(f"No usable layer sequence for {case}")
        runs[case] = dict(desc=description, frames=frames, stop=stops.get(case),
                          last=max(frames), historyEnd=max(history[case]))
    if len(runs) < 2:
        raise ValueError("At least two named 16-layer cases are needed")
    return dict(history=HISTORY, fields=FIELDS, runs=runs)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run_dir", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    data = read_run(args.run_dir)
    template = Path(__file__).with_name("template.html.in").read_text(encoding="utf-8")
    payload = json.dumps(data, allow_nan=False, separators=(",", ":")).replace("<", "\\u003c")
    args.output.write_text(template.replace("@@RECORDS@@", payload), encoding="utf-8")
    print(f"{len(data['runs'])} named cases, {sum(len(r['frames']) for r in data['runs'].values())}"
          f" snapshots. Wrote {args.output}")


if __name__ == "__main__":
    main()
