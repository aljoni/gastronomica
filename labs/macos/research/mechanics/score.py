"""Optional local scoring for the six nominal treatments in comparison-plan.md.

Supply your own authorised readings. See docs/Mechanics.md for units and source
selection. No empirical readings or individual residuals are distributed.
"""
import argparse
import csv
import statistics as st
from pathlib import Path

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--loss", type=Path, required=True,
                    help="Private CSV with nominalC,min,lossPct columns")
parser.add_argument("--results", type=Path, default=Path(__file__).resolve().parent / "results",
                    help="Directory containing simulated transfer.csv")
args = parser.parse_args()

with (args.results / "transfer.csv").open(encoding="utf-8") as f:
    data = list(csv.DictReader(f))
cases = {(int(r["nominalC"]), int(r["min"])) for r in data}
loss = {}
with args.loss.open(encoding="utf-8") as f:
    for row in csv.DictReader(f):
        key = int(row["nominalC"]), int(row["min"])
        value = float(row["lossPct"])
        if key in loss or not 0 <= value <= 100:
            parser.error("Duplicate treatment or loss outside 0 to 100 percent")
        loss[key] = value
if set(loss) != cases or len(cases) != 6:
    parser.error("Supply one loss for each nominal temperature and duration in transfer.csv")
for delta in [0, -10, 10]:
    for model in ["moving", "coupled"]:
        selected = [r for r in data if r["model"] == model
                    and int(r["panC"]) == int(r["nominalC"]) + delta]
        keys = [(int(r["nominalC"]), int(r["min"])) for r in selected]
        if len(keys) != len(cases) or set(keys) != cases:
            parser.error("Incomplete or duplicate predictions")
        errors = [float(r["restedYield"]) - 100 + loss[k] for r, k in zip(selected, keys)]
        print(model, delta, "bias %+.2f MAE %.2f" % (st.mean(errors), st.mean(map(abs, errors))))
