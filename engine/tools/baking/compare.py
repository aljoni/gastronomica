"""Summarise a privately supplied 3 by 3 reference table without copying its rows."""
import csv
import math
from pathlib import Path
from statistics import mean
import sys

keys = {(o, c) for o in (200, 220, 240) for c in (90, 95, 98)}
predictions = Path(__file__).resolve().parents[2] / "docs/data/baking/proxy.csv"


def read_reference(stream):
    reference = {}
    for row in csv.DictReader(stream):
        key = int(row["oven_C"]), int(row["target_C"])
        t = float(row["minutes"])
        if key in reference or key not in keys or not (0 < t < math.inf):
            raise ValueError("Expected unique oven and core settings with positive finite minutes")
        reference[key] = t
    if set(reference) != keys:
        raise ValueError("Expected all nine observed times")
    return reference


def report(reference):
    with predictions.open(encoding="utf-8") as stream:
        rows = list(csv.DictReader(stream))
    for depth in ("90", "45"):
        errors, missed, seen = [], [], set()
        for row in rows:
            if row["initial_mm"] != depth:
                continue
            key = int(row["oven_C"]), int(row["target_C"])
            if key in seen or row["reached"] not in ("true", "false"):
                raise ValueError("Invalid prediction row")
            seen.add(key)
            delay = int(row["observation_s"]) / 60 - reference[key]
            if row["reached"] == "true":
                errors.append(delay)
            else:
                missed.append(delay)
        if seen != keys:
            raise ValueError("Missing prediction")
        print(f"{depth} mm, reached {len(errors)}/9, censored {len(missed)}/9")
        if errors:
            print(f"Reached only, bias {mean(errors):.2f} min, MAE {mean(map(abs,errors)):.2f} min")
        print(f"All targets, MAE lower bound {mean(list(map(abs,errors)) + [max(0,x) for x in missed]):.2f} min")


if __name__ == "__main__":
    report(read_reference(sys.stdin))
