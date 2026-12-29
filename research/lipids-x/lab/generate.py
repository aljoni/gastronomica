"""Generate the two-assay explorer using only the repository's CC BY milk-fat landmarks."""
import csv
import hashlib
import json
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
SOURCE = HERE / "../../lipids-viii/phase/material.csv"
FIELDS = "sample,C,pNMR_pct,pNMR_spread_pp,DSC_pct,DSC_spread_pp,H_J_g,H_spread_J_g".split(",")


def read():
    data = {"AMF": [], "AMF41": []}
    with SOURCE.open(encoding="utf-8", newline="") as stream:
        reader = csv.DictReader(stream)
        if reader.fieldnames != FIELDS:
            raise ValueError("Incompatible landmark schema")
        for row in reader:
            if row["sample"] not in data:
                continue
            values = [float(row[key]) for key in FIELDS[1:]]
            if (not all(math.isfinite(v) and v >= 0 for v in values)
                    or values[1] > 100 or values[3] > 100 or values[5] <= 0):
                raise ValueError("Invalid assay entry")
            data[row["sample"]].append(values)
    for group in data.values():
        if [v[0] for v in group] != [10, 20, 30, 35]:
            raise ValueError("Temperature landmarks changed")
        if any(v[5:] != group[0][5:] for v in group):
            raise ValueError("Inconsistent sample enthalpy scale")
    return data


def extracts():
    data = {"chicken": [], "beef": [], "mutton": []}
    temperatures = [0, 10, 20, 25, 30, 35, 40, 45, 50]
    with (HERE / "animal.csv").open(encoding="utf-8", newline="") as f:
        reader = csv.DictReader(f)
        if reader.fieldnames != ["id", "temp_C", "sfc_pct", "sfc_sd_pct"]:
            raise ValueError("Incompatible extract data")
        for row in reader:
            t, pct, sd = int(row["temp_C"]), float(row["sfc_pct"]), float(row["sfc_sd_pct"])
            if not 0 <= pct <= 100 or not math.isfinite(sd) or sd < 0:
                raise ValueError("Invalid TD-NMR measurement")
            data[row["id"]].append([t, pct, sd])
    for group, n in zip(data.values(), [6, 9, 8]):
        if [r[0] for r in group] != temperatures[:n]:
            raise ValueError("Expected only numeric observations from Table 3")
    return data


def generate(path):
    payload = json.dumps(read(), allow_nan=False, separators=(",", ":"))
    text = (HERE / "lab.in").read_text(encoding="utf-8")
    if text.count("@@LANDMARKS@@") != 1 or text.count("@@EXTRACTS@@") != 1:
        raise ValueError("Template missing data slot")
    text = text.replace("@@LANDMARKS@@", payload)
    text = text.replace("@@EXTRACTS@@", json.dumps(extracts(), allow_nan=False, separators=(",", ":")))
    encoded = text.encode("utf-8")
    with path.open("xb") as f:
        f.write(encoded)
    print("Landmarks.html", len(encoded), "bytes · SHA-256", hashlib.sha256(encoded).hexdigest())


if __name__ == "__main__":
    generate(Path(sys.argv[1]))
