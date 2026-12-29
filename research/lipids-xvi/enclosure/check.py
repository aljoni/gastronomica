"""Compare reported observables and independently archived XV event times."""
import csv
from math import isclose
from pathlib import Path
import sys


def check(ok, context):
    if not ok:
        raise ValueError(context)


def rows(path):
    with path.open(encoding="utf-8", newline="") as f:
        return list(csv.DictReader(f))


def compare(filename):
    before = rows(Path(filename))
    after = rows(Path(sys.argv[1]) / filename)
    check(len(before) == len(after), filename)
    for i, (a, b) in enumerate(zip(before, after)):
        check(list(a) == list(b), (filename, i))
        for name, expected in a.items():
            actual = b[name]
            if expected == actual:
                continue
            # Binary-fraction split times must agree exactly. Other printed
            # diagnostics allow a last-digit difference from JVM math libraries.
            if name == "full_2D" or (filename == "Onsets.csv" and name.endswith("_s")):
                raise ValueError((filename, i, name, actual, expected))
            check(isclose(float(actual), float(expected), rel_tol=2e-6, abs_tol=2e-8),
                  (filename, i, name, actual, expected))
    return after


def key(row, version):
    cols = ("body", "plate", "split_s") if version == 16 else ("n", "m", "split_s")
    return tuple(float(row[k]) for k in cols)


def main():
    compact = compare("Compact.csv")
    onsets = compare("Onsets.csv")
    old = [r for r in rows(Path(sys.argv[2])) if float(r["gradient"]) == 0]
    current = {key(r, 16): r for r in onsets if float(r["mu_Pas"]) == 1}
    check(len(old) == 13 and len(current) == 21, "Grid inventory")
    for r in old:
        new = current[key(r, 15)]
        for col in ("first_s", "ring1_s", "ring10_s"):
            check(float(new[col]) == float(r[col]), (col, r))
    for r in onsets:
        check(r["ring1_s"] == r["liquid_s"] == r["corner_s"] == r["input_s"], r)
        check(abs(float(r["corner_um"]) - float(r["input_um"])) < .001, r)
    check(sum(r["full_2D"] == "pass" for r in compact) == 3, "Full film comparisons")
    print(f"{len(onsets)} enclosure and {len(compact)} compact-film rows reproduced. "
          f"{len(old)} XV histories agree at all three reference events.")


if __name__ == "__main__":
    main()
