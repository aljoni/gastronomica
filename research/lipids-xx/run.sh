#!/bin/sh
# Rebuild the reference cases in a new directory. Edit Cases.csv for a separate study via column.sh.
set -eu
mkdir "$1"
o=$(cd "$1" && pwd)
cd "$(dirname "$0")"
sh column.sh "$o/dense"
python3 -IB verify.py "$o/dense" > "$o/verification.txt"
cat "$o/verification.txt"
for f in ledger endpoints slab selection;do cmp "$o/dense/$f.csv" "reference/$f.csv";done
cmp "$o/verification.txt" reference/verification.txt
(cd "$o/dense" && shasum -a 256 -c -) < reference/outputs.sha256
python3 -IB plots.py "$o/dense" "$o/figures"
for f in figures/*.svg;do cmp "$o/$f" "$f";done
if [ "${2:-}" = full ];then
  sh sweep.sh "$o/sweep"
  cmp "$o/sweep/grid.csv" reference/grid.csv
fi
python3 -IB bounds.py reference/grid.csv reference/fine.csv > "$o/bounds.csv"
cmp reference/bounds.csv "$o/bounds.csv"
if [ "${3:-}" = fine ];then
  java -Xmx1g -cp "$o/sweep/classes" org.gastronomica.research.PackingSweep "$o/sweep" Direct/10/4 > "$o/fine.csv"
  cmp reference/fine.csv "$o/fine.csv"
fi
echo "PASS Lipids XX checks including expected receiver limitations"
