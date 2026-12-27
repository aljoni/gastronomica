#!/usr/bin/env python3
"""Independently audit paired 1 Hz oven traces. Usage: python3 kitchen/audit.py FOLDER"""
import argparse
import csv
from math import fsum, isfinite
from pathlib import Path

TRACE = ("seconds,bakeS,door,heater,airC,wallC,rackC,tinC,vaporPa,meanC,centreC,topC,"
         "massG,waterG,depthMm,electricJ,ventJ,residualJ,residualKg")
BUDGET = "bakeS,dryKg,vaporKg,foodJ,wallJ,rackJ,tinJ,airJ,conversionJ,shellJ,ventKg,gasKg,gasJ"
OPEN, CLOSE, END = 480, 500, 1200
LIMIT = {"energy_J": 1e-4, "mass_kg": 1e-10, "meter_J": 1e-4, "pressure_Pa": 1e-7}


def load(path, columns):
    names = columns.split(",")
    data = []
    with path.open(encoding="ascii", newline="") as stream:
        reader = csv.reader(stream, strict=True)
        if next(reader, None) != names:
            raise ValueError(f"{path.name} has an unexpected header")
        for t, fields in enumerate(reader):
            numbers = list(map(float, fields))
            row = dict(zip(names, numbers))
            if (len(numbers) != len(names) or not all(map(isfinite, numbers))
                    or row["bakeS"] != t or t > END):
                raise ValueError(f"{path.name} invalid row at {t} s")
            data.append(row)
    if len(data) != END + 1:
        raise ValueError(f"Incomplete {path.name}")
    return data


def audit(folder, name):
    rows = load(folder / (name + ".csv"), TRACE)
    for row, ledger in zip(rows, load(folder / (name + "-budget.csv"), BUDGET)):
        row.update(ledger)
    start = rows[0]
    on_seconds = 0
    peaks = dict.fromkeys(LIMIT, 0.0)
    for t, row in enumerate(rows):
        where = f"{name} at {t} s"
        if (row["door"] != int(name == "opened" and OPEN <= t < CLOSE)
                or row["heater"] not in (0, 1) or row["seconds"] < 0
                or abs(row["seconds"] - start["seconds"] - t) > 1e-6):
            raise ValueError(f"{where} unexpected clock or controls")
        if (row["dryKg"] <= 0 or row["vaporKg"] < 0 or row["massG"] <= 0
                or not 0 <= row["waterG"] <= row["massG"] or row["depthMm"] <= 0
                or not 0 <= row["vaporPa"] <= 101325 or row["electricJ"] < 0
                or any(row[k] <= -273.15 for k in row if k.endswith("C"))):
            raise ValueError(f"{where} invalid physical state")

        # Difference all cumulative ledgers from insertion. Exhaust is positive out.
        d = {k: value - start[k] for k, value in row.items()}
        errors = {
            "energy_J": fsum([d["foodJ"], d["wallJ"], d["rackJ"], d["tinJ"], d["airJ"],
                              d["shellJ"], d["ventJ"], d["gasJ"], -d["conversionJ"], -d["electricJ"]]),
            "mass_kg": fsum([d["dryKg"], d["vaporKg"], d["massG"] / 1000, d["ventKg"], d["gasKg"]]),
            "meter_J": d["electricJ"] - 2400 * on_seconds,
            "pressure_Pa": row["vaporPa"] - 101325 * row["vaporKg"] /
                           (0.621945 * row["dryKg"] + row["vaporKg"]),
        }
        if t and abs(row["electricJ"] - rows[t-1]["electricJ"] - 2400 * rows[t-1]["heater"]) >= LIMIT["meter_J"]:
            raise ValueError(f"{where} incorrect heater energy over preceding second")
        for k, e in errors.items():
            if not abs(e) < LIMIT[k]:
                raise ValueError(f"{where} {k} discrepancy {e}")
            peaks[k] = max(peaks[k], abs(e))
        if abs(row["residualJ"]) >= LIMIT["energy_J"] or abs(row["residualKg"]) >= LIMIT["mass_kg"]:
            raise ValueError(f"{where} excessive solver residual")
        on_seconds += row["heater"]  # state at t applies to [t,t+1)
    return rows, peaks


def compare(closed, opened, stream=None):
    def emit(*args):
        print(*args, file=stream)

    for t, (x, y) in enumerate(zip(closed, opened)):
        if x["seconds"] != y["seconds"] or (t <= OPEN and any(
                x[k] != y[k] for k in x if k != "door")):
            raise ValueError(f"Clock or common history differs at {t} s")
    emit("Paired differences, opened minus closed. Times in bake seconds.")
    emit("field        at closure      final      max absolute (signed)    time")
    for k in "airC wallC rackC tinC vaporPa meanC centreC topC massG waterG depthMm electricJ ventJ".split():
        delta = [y[k] - x[k] for x, y in zip(closed, opened)]
        peak = max(range(OPEN, END + 1), key=lambda i: abs(delta[i]))
        when = str(peak) if delta[peak] else "none"
        emit(f"{k:10} {delta[CLOSE]:+12.6g} {delta[-1]:+12.6g} {delta[peak]:+20.6g} {when:>10}")
    air = [y["airC"] - x["airC"] for x, y in zip(closed, opened)]
    # Re-entry into a reporting band may be temporary when thermostat phases differ.
    near = [t for t in range(CLOSE, END + 1) if abs(air[t]) <= 1]
    emit("First air gap within 1 K from closure (s)", near[0] - CLOSE if near else "unobserved")
    outside = [t for t in range(CLOSE, END + 1) if abs(air[t]) > 1]
    emit("Last air gap outside 1 K (bake s)", outside[-1] if outside else "none")
    emit("The 1 K band describes sampled air only. It does not establish recovery of all states.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path)
    args = parser.parse_args()
    try:
        closed, a = audit(args.folder, "closed")
        opened, b = audit(args.folder, "opened")
        compare(closed, opened)
        for name, peaks in (("closed", a), ("opened", b)):
            print(name, "maximum discrepancies", " ".join(f"{k}={v:.6g}" for k, v in peaks.items()))
    except (ValueError, ArithmeticError, OSError, csv.Error) as exc:
        parser.error(str(exc))
