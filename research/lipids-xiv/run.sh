#!/bin/sh
# Headless. Use a fresh folder. JDK 21 and Python 3.9 or later.
set -eu
mkdir "$1"
out=$(cd "$1" && pwd)
cd "$(dirname "$0")"
mkdir "$out/classes" "$out/Examples" "$out/Tables"
core=../../engine/core/src/main/java/org/gastronomica
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$out/classes" \
  "$core/PanBody.java" "$core/PanRig.java" "$core/PanFilm.java" PanStudies.java Sweep.java Feedback.java lab/*.java
run() {
  tool=$1
  shift
  java -Xmx1g -Djava.awt.headless=true -cp "$out/classes" "org.gastronomica.research.$tool" "$@"
}
run Checks "$out/checks"
(cd evidence && python3 -IB check.py -v && python3 -IB film.py && python3 -IB contrasts.py units)
python3 -IB bundle.py "$out"
python3 -IB - "$out" <<'PY'
import sys, zipfile
def read(p):
    with zipfile.ZipFile(p+'/Into-the-Pan.zip') as z:
        return {k:z.read(k) for k in z.namelist()}
if read('downloads') != read(sys.argv[1]):
    raise SystemExit("Kit contents differ")
PY
cp lab/*.gpan lab/*.mshot "$out/Examples/"
run PanRun lab/Turn.gpan "$out/Turn" 131
for n in First Turn Cool Again Barrier Branch Cold Contact Diversion Gate Tilt; do
  run PanRun "lab/$n.gpan" "$out/$n"
  cp "$out/$n/record.gplate" "$out/Examples/$n.gplate"
  cp "$out/$n/observations.csv" "$out/Tables/$n.csv"
done
run PanRun lab/Turn.gpan "$out/Fresh"
cmp "$out/Turn/record.gplate" "$out/Fresh/record.gplate"
cmp "$out/Turn/observations.csv" "$out/Fresh/observations.csv"
python3 -IB oracle/decode.py "$out/Examples" "$out/Tables"
for shot in First-3.8 First-6 Turn-9 Cool-7; do
  n=${shot%-*}
  run PanPlate "$out/Examples/$n.gplate" "lab/$n.mshot" 3840 "${shot#*-}" "$out/$shot.png"
done
run PanPlate "$out/Examples/Diversion.gplate" Diversion.mshot 3840 8 "$out/Diversion-8.png"
sh film/test.sh "$out/film" extended
sh film/cycle.sh "$out/cycle"
python3 -IB - "$out" <<'PY'
import hashlib, sys
from pathlib import Path
for line in Path("results.sha256").read_text().splitlines():
    sha,p=line.split()
    if hashlib.sha256((Path(sys.argv[1])/p).read_bytes()).hexdigest()!=sha:
        raise SystemExit("Reference bytes differ for "+p+". Inspect full decoded values before claiming reproduction.")
print("PASS all record and table hashes, fresh-process restart and kit contents")
PY
