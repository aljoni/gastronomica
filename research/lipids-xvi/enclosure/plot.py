"""Write the detector comparison from the archived observations to standard output."""
import csv
from math import log2
from pathlib import Path

with Path(__file__).with_name("Onsets.csv").open(encoding="utf-8", newline="") as f:
    rows = [r for r in csv.DictReader(f) if r["body"] == "4" and r["split_s"] == "0.2500"
            and r["mu_Pas"] == "1.0"]


def x(count):
    return 82 + log2(int(count) / 18) * 173


def y(time):
    return 485 - (float(time) - 25) * 5


def label(px, py, text, size, color="#284455", anchor="start", weight=400):
    print(f'<text x="{px:.2f}" y="{py:.2f}" fill="{color}" font-size="{size}" '
          f'text-anchor="{anchor}" font-weight="{weight}">{text}</text>')


print("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1100 590" role="img">
<title>The time of the first 1 µm depth ring depends on detector size</title>
<desc>At fixed source resolution, changing the detector size changes onset from 90 to 33.5 seconds.
Once the mesh resolves the 1 mm detector its reported time is stable at 51.75 seconds.
The 2 mm result still changes. Lines connect individual runs.</desc>
<rect width="1100" height="590" fill="#f7f8f5"/>
<g font-family="Arial, Helvetica, sans-serif">""")
label(32, 47, "When does the film surround the specimen?", 32, weight=700)
label(33, 80, "First 1 µm depth ring   /   four-sided release   /   4³ specimen   /   0.25 s sampling", 19)
label(32, 123, "Time (s)", 17, weight=700)
for t in range(30, 100, 10):
    py = y(t)
    print(f'<path d="M82 {py}H774" stroke="#d3dcd9"/>')
    label(66, py + 6, t, 17, anchor="end")
for i in (18, 24, 30, 48, 60, 96, 120, 144, 192, 240, 288):
    label(x(i), 509, i, 16, anchor="middle")
label(428, 540, "Plate columns per axis  ·  logarithmic scale", 18, anchor="middle")
for field, color, title, start, dash in (
        ("ring1_s", "#993d19", "One cell", 18, ""),
        ("avg1mm_s", "#175575", "Fixed 1 mm", 60, "9 5"),
        ("avg2mm_s", "#037258", "Fixed 2 mm", 30, "2 6")):
    points = [(x(r["plate"]), y(r[field])) for r in rows if int(r["plate"]) >= start]
    line = " ".join(f"{px:.2f},{py:.2f}" for px, py in points)
    print(f'<polyline points="{line}" fill="none" stroke="{color}" stroke-width="3.3" '
          f'stroke-linecap="round" stroke-dasharray="{dash or "none"}"/>')
    for px, py in points:
        print(f'<circle cx="{px:.2f}" cy="{py:.2f}" r="4.8" stroke="{color}" stroke-width="2.7" fill="white"/>')
    label(797, points[-1][1] + 6, f"{title}   ·   {float(rows[-1][field]):g} s", 19, color, weight=700)
label(32, 574, "Fixed gauges shown for grids at least as fine as each gauge. Lines connect runs. No physical validation.", 16)
print("</g></svg>")
