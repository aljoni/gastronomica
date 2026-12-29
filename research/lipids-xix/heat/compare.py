"""Verify output fields and numerical agreement independently of display rounding."""
import csv
from math import isclose
from pathlib import Path
import sys


def rows(path):
    with Path(path).open(encoding="utf-8", newline="") as handle:
        return list(csv.reader(handle))


expected, actual = rows(Path(__file__).with_name("Reference.csv")), rows(sys.argv[1])
if len(actual) != len(expected) or actual[0] != expected[0]:
    raise ValueError("benchmark structure or row count changed")
for index, (a, b) in enumerate(zip(expected[1:], actual[1:]), 2):
    if a[:4] != b[:4] or len(a) != len(b):
        raise ValueError(f"unexpected definition in row {index}")
    for x, y in zip(a[4:], b[4:]):
        if not isclose(float(x), float(y), abs_tol=1e-9, rel_tol=1e-10):
            raise ValueError(f"numerical difference in row {index}: {x} vs {y}")
print(f"PASS heat reference rows {len(actual)-1}")
