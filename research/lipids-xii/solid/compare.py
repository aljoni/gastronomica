"""Compare independent reruns against the archived 12–14 significant digit tables."""
import csv
import math
import sys
from pathlib import Path

expected = sorted(Path(sys.argv[1]).glob("*.csv"))
if len(expected) != 17:
    raise ValueError("Missing reference series")
for path in expected:
    def table(p):
        with p.open(encoding="utf-8") as stream:
            return list(csv.DictReader(stream))
    old = table(path)
    new = table(Path(sys.argv[2]) / path.name)
    if len(old) != 4 or len(new) != 4:
        raise ValueError(f"Incomplete table {path}")
    for a, b in zip(old, new):
        if a.keys() != b.keys():
            raise ValueError(f"Header mismatch {path}")
        for field in a:
            if field in ("n", "s", "steps", "restart_B", "second"):
                match = float(a[field]) == float(b[field])
            else:
                match = math.isclose(float(a[field]), float(b[field]), rel_tol=1e-8,
                                     abs_tol=2e-9 if field == "residual_J" else 1e-11)
            if not match:
                raise ValueError(f"{path.name} t={a.get('s', a.get('second'))} {field}: {a[field]} vs {b[field]}")
print("Cuboid regressions agree for 17 runs × 4 sampled times.")
