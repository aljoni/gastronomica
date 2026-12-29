"""Necessary conditions, using frozen envelopes. No gas or head calibration."""
import csv
from pathlib import Path
import sys

def read(p):
    with Path(p).open() as f:
        return list(csv.DictReader(f))

grid=read(sys.argv[1])+read(sys.argv[2])
if len(grid)!=13 or any(r["status"] not in {"sweep","exact"} for r in grid):
    raise ValueError("Incomplete sweep. Retain diagnostics before interpretation.")
print("trial,n,hz,local_pct,global_pct,dense_matrix_alone_pct,rho_matrix_min_kgm3,rho_no_active_kgm3")
for row in grid:
    d,u,j=(float(row[k]) for k in ("max_cell_d","max_global_d","min_J"))
    if not (0 < u <= d <= .5 and j < .8-1e-10 and float(row["max_residual_J"])<1e-6):
        raise ValueError("Check the conditional rejection and original bound separately")
    print("%s,%s,%s,%.8f,%.8f,%.8f,%.8f,%.8f"%(row["trial"],row["n"],row["hz"],
          100*d,100*u,100*(.8-j),720/(.8-d),720/j))
for r in read("audit/reference/summary.csv"):
    g=next(q for q in grid if q["trial"]==r["trial"] and q["status"]=="exact")
    if any(float(g[k]) + 1e-10 < float(r[label]) for k,label in [
        ("max_cell_d","cell_peak_d"),("max_global_d","global_peak_d")]):
        raise ValueError("Missing interleaved peak")
    if abs(float(g["end_film_ml"])-float(r["final_film_mL"]))>1e-10:
        raise ValueError("End inventory")
