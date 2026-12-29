"""Pack an offline, read-only comparison of 32-layer observations."""
import csv
from pathlib import Path
import json
import sys
root = Path(sys.argv[1])
def read(p):
    with p.open() as f:
        return list(csv.DictReader(f))
plans = {r["case"]:r for r in read(Path("Cases.csv")) if r["layers"]=="32" and r["active"]=="0.2"}
by = {}
for r in read(root/"endpoints.csv"):
    if r["case"] in plans:
        by.setdefault(r["case"], {})[r["s"]] = dict(**r, cells=[])
for r in read(root/"cells.csv"):
    if r["case"] in plans:
        table = by[r["case"]][r["s"]]["cells"]
        if len(table)!=int(r["i"]):
            raise ValueError("Layer order")
        table.append([float(r[k]) for k in ("T_C","w","f","H_J","dx_m")])
for k in plans:
    if len(by[k])!=7 or any(len(state["cells"])!=32 for state in by[k].values()):
        raise ValueError("Incomplete recording")
data=json.dumps([plans,by],separators=(",",":"),allow_nan=False).replace("<","\\u003c")
(root/"Inspect.html").write_text(Path("inspector.html.in").read_text().replace("/*DATA*/",data))
