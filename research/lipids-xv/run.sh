#!/bin/sh
# A new destination keeps completed investigations intact.
set -eu
mkdir "$1"
out=$(cd "$1" && pwd)
cd "$(dirname "$0")"
mkdir "$out/classes" "$out/Examples" "$out/Tables"
core=../../engine/core/src/main/java/org/gastronomica
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$out/classes" \
  "$core/IslandBody.java" "$core/IslandRig.java" "$core/IslandFilm.java" IslandStudies.java Sweep.java Passage.java Fronts.java lab/*.java
run() {
    tool=$1
    shift
    java -Xmx1g -Djava.awt.headless=true -cp "$out/classes" "org.gastronomica.research.$tool" "$@"
}
run Checks "$out/checks"
python3 -IB evidence/wetting.py > "$out/Wetting.csv"
cmp evidence/Wetting.csv "$out/Wetting.csv"
python3 -IB bundle.py "$out"
python3 -IB - "$out" <<'PY'
import sys, zipfile
def read(p):
    with zipfile.ZipFile(p+'/Breaking-Free.zip') as z:
        return {k:z.read(k) for k in z.namelist()}
if read('downloads') != read(sys.argv[1]):
    raise SystemExit("Kit contents differ")
PY
cp lab/*.gisle lab/*.mshot "$out/Examples/"
run IslandRun lab/Turn.gisle "$out/Turn" 156
for n in Island Turn Gate Again Barrier Branch Cold Contact Freeze Gradient Press Tilt; do
    run IslandRun "lab/$n.gisle" "$out/$n"
    cp "$out/$n/record.gisland" "$out/Examples/$n.gisland"
    cp "$out/$n/observations.csv" "$out/Tables/$n.csv"
done
run IslandRun lab/Turn.gisle "$out/Fresh"
cmp "$out/Turn/record.gisland" "$out/Fresh/record.gisland"
cmp "$out/Turn/observations.csv" "$out/Fresh/observations.csv"
python3 -IB decode.py "$out/Examples" "$out/Tables"
for shot in Island-5.8 Gate-2 Turn-7 Again-7 Gradient-3; do
    n=${shot%-*}
    run IslandPlate "$out/Examples/$n.gisland" "lab/$n.mshot" 3840 "${shot#*-}" "$out/$shot.png"
done
python3 -IB - "$out" <<'PY'
import hashlib, sys
from pathlib import Path
for line in Path("results.sha256").read_text().splitlines():
    sha,p=line.split()
    if hashlib.sha256((Path(sys.argv[1])/p).read_bytes()).hexdigest()!=sha:
        raise SystemExit("Reference bytes differ for "+p+". Inspect full decoded values before claiming reproduction.")
print("PASS all paired records, tables, fresh-process restart, wetting and kit contents")
PY
if [ "${2:-}" = extended ]; then
    sh trace/test.sh "$out/trace"
    for series in body film time coupling;do run Sweep "$out/scales" "$series";done
    python3 -IB scales.py "$out/scales" > "$out/Refinement.csv"
    cmp Refinement.csv "$out/Refinement.csv"
    run Passage > "$out/Passage.csv"
    cmp Passage.csv "$out/Passage.csv"
    run Fronts > "$out/Fronts.csv"
    cmp Fronts.csv "$out/Fronts.csv"
fi
