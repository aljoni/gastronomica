"""Build an offline, read-only flow inspector from the verified Strip CSVs."""
import base64
import csv
import gzip
import hashlib
import io
import json
import math
import sys
from pathlib import Path

SCHEMA = "s,cell,angle_deg,h_mm,T_C,left_mg,right_mg,flux_mg_s,plate_C,liquid_J,potential_J,work_J,loss_J,residual_J,steps"
# Matched subsets of design.csv. A 121 s intervention lies outside the 120 s recording.
CASES = {
    "hold": (48, "Hold the incline", 121, 48),
    "turn": (48, "Reverse the incline", 45, 48),
    "level": (48, "Level control", 45, 48),
    "first": (48, "Viscosity I · 39 °C", 45, 39),
    "second": (48, "Viscosity II · 39 °C", 45, 39),
    "n24": (24, "Reverse · 24 cells", 45, 48),
    "n96": (96, "Reverse · 96 cells", 45, 48),
    "n192": (192, "Reverse · 192 cells", 45, 48),
    "n384": (384, "Reverse · 384 cells", 45, 48),
    "t1": (48, "Reverse · smaller steps", 45, 48),
}


def diagnostics(cells):
    """Same order and comparator as check.py. The reference permits a split edge cell."""
    left = math.fsum(v[5] + v[6] for v in cells[:len(cells) // 2])
    stock = math.fsum(v[5] for v in cells)
    gap = 0.0
    for v in cells:
        sharp = min(v[5] + v[6], stock)
        gap += abs(sharp - v[5])
        stock -= sharp
    return [left, gap / 2]


def read(folder, key):
    count, label, turn, support = CASES[key]
    path = folder / (key + ".csv")
    if path.is_symlink() or not path.is_file() or path.stat().st_size > 32_000_000:
        raise ValueError("Expected a regular Strip file for " + key)
    raw = path.read_bytes()
    # Embed only the solver's numeric export. Never copy directory contents or free text.
    if set(raw) - set((SCHEMA + "0123456789+-.Ee,\r\n").encode()):
        raise ValueError("Unexpected data in " + key)
    with io.StringIO(raw.decode("ascii")) as f:
        reader = csv.reader(f)
        if next(reader) != SCHEMA.split(","):
            raise ValueError("Schema changed in " + key)
        result = []
        for s in range(121):
            cells = []
            for i in range(count):
                line = next(reader, [])
                if len(line) != 15 or any(c not in "0123456789+-.Ee" for val in line for c in val):
                    raise ValueError(f"Invalid row {key} / {s} / {i}")
                v = list(map(float, line))
                slope = 0.0 if key == "level" else (0.4 if s < turn else -0.4)
                if (v[:3] != [s, i, slope] or not all(map(math.isfinite, v))
                        or not 0 < v[3] <= 2 or not 30 <= v[4] <= 50
                        or min(v[5:7]) < 0 or sum(v[5:7]) <= 0
                        or (cells and cells[0][8:] != v[8:])
                        or (s == 0 and (v[3:5] != [1, 32] or v[8] != support))):
                    raise ValueError(f"Study or display bounds changed {key} / {s} / {i}")
                cells.append(v)
            left, gap = diagnostics(cells)
            if not 1200 <= left <= 2100 or not 0 <= gap <= 150:
                raise ValueError("Revisit chart range for " + key)
            result.append([left, gap])
        if next(reader, None) is not None:
            raise ValueError("Unexpected records in " + key)
    return dict(name=label, n=count, records=result, sha=hashlib.sha256(raw).hexdigest(),
                source=base64.b64encode(gzip.compress(raw, compresslevel=6, mtime=0)).decode("ascii"))


def main(folder):
    payload = {key: read(folder, key) for key in CASES}
    template = Path(__file__).with_name("view.in").read_text(encoding="utf-8")
    dataset = json.dumps(payload, separators=(",", ":"), allow_nan=False).replace("<", r"\u003c")
    if template.count("@@RECORDINGS@@") != 1:
        raise ValueError("Missing or duplicate dataset marker")
    with (folder / "Flow.html").open("x", encoding="utf-8", newline="\n") as dest:
        dest.write(template.replace("@@RECORDINGS@@", dataset))
    print(f"Flow.html · {len(payload)} recordings · 121 states each · original CSV bytes embedded")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
