"""Generate a portable, offline reader. No Javascript numerical solver."""
from pathlib import Path
import sys, csv, json, itertools

p,out=map(Path,sys.argv[1:])
here=Path(__file__).resolve().parent
summary=json.loads((p/"summary.json").read_text())
records={}
with (p/"records.csv").open() as f:
    for r in csv.DictReader(f):
        key=".".join(r[k] for k in ("return","protocol","draw"))
        if key not in records:
            records[key]=dict(packet=float(r["packet_J"]),first=float(r["draw_first_g"]),seq=[])
        records[key]["seq"].append([int(r["C"])]+[float(r[k]) for k in ("Q_J","Q_phase_J","liquid_g","excess_J")])
with (here/"palm.csv").open() as f:
    palm={k:[[int(r["t_min"]),float(r["SFC_pp"])] for r in g]
          for k,g in itertools.groupby(csv.DictReader(f),lambda r:r["fraction"])}
slabs={}
with (p/"cold.csv").open() as f:
    for row in list(csv.reader(f))[1:]:
        slabs.setdefault(row[0],[]).append([float(v) for v in row[1:]])
payload=dict(slabs=slabs,draw=summary["draw_g"],n=summary["n"],records=records,
             obs=palm,fits=json.loads((here/"kinetics.json").read_text()))
template=(here/"return.in").read_text(encoding="utf-8")
data=json.dumps(payload,allow_nan=False,separators=(",",":"))
if "<" in data:
    raise ValueError("Unsafe input")
with out.open("x",encoding="utf-8") as page:
    page.write(template.replace("__RECORDS__",data))
