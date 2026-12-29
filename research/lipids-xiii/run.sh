#!/bin/sh
# Full independent reproduction in a new directory. No downloads or display.
set -eu
mkdir "$1"
out=$(cd "$1" && pwd)
cd "$(dirname "$0")"
mkdir "$out/classes" "$out/Examples" "$out/Tables"
core=../../engine/core/src/main/java/org/gastronomica
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$out/classes" \
  "$core/SoftBody.java" "$core/MemoryBody.java" "$core/MemoryRig.java" "$core/GravityFilm.java" \
  Histories.java MemoryCheck.java lab/*.java film/HandoffCheck.java
run() {
  tool=$1
  shift
  java -Xmx1g -Djava.awt.headless=true -cp "$out/classes" "org.gastronomica.research.$tool" "$@"
}
run MemoryCheck "$out/snapshot.txt"
run Checks "$out/checks"
run HandoffCheck
sh film/test.sh "$out/film" extended
python3 -IB mould/mould.py "$out/mould"
(cd evidence && python3 -IB check.py -v && python3 -IB compare.py temper)
python3 -IB bundle.py "$out"
python3 -IB - "$out" <<'PY'
import sys, zipfile
def read(p):
    with zipfile.ZipFile(p+'/Matter-Remembers.zip') as z:
        return {k:z.read(k) for k in z.namelist()}
if read('downloads') != read(sys.argv[1]):
    raise SystemExit("Kit contents differ")
PY
cp lab/*.gexp lab/*.mshot "$out/Examples/"
run MemoryRun lab/Cooling.gexp "$out/Cooling" 109
for n in Cooling Memory Outflow AtRest Cycles Sealed Unload; do
  run MemoryRun "lab/$n.gexp" "$out/$n"
  cp "$out/$n/record.gmem" "$out/Examples/$n.gmem"
  cp "$out/$n/observations.csv" "$out/Tables/$n.csv"
done
run MemoryRun lab/Cooling.gexp "$out/Fresh"
cmp "$out/Cooling/record.gmem" "$out/Fresh/record.gmem"
cmp "$out/Cooling/observations.csv" "$out/Fresh/observations.csv"
python3 -IB oracle/decode.py "$out/Examples" "$out/Tables"
for shot in Memory-8 Outflow-6 AtRest-7;do
  n=${shot%-*}
  run MemoryPlate "$out/Examples/$n.gmem" "lab/$n.mshot" 3840 "${shot#*-}" "$out/$shot.png"
done
python3 -IB - "$out" <<'PY'
import hashlib, sys
from pathlib import Path
for line in Path("results.sha256").read_text().splitlines():
    sha,p=line.split()
    if hashlib.sha256((Path(sys.argv[1])/p).read_bytes()).hexdigest()!=sha:
        raise SystemExit("Reference bytes differ for "+p+". Inspect full decoded values before claiming reproduction.")
print("PASS all record and table hashes, fresh-process restart and kit contents")
PY
