#!/bin/sh
# JDK 21 and Python 3.9+. Supply a fresh directory. Optional second argument extended.
set -eu
mkdir "$1"
out=$(cd "$1" && pwd)
cd "$(dirname "$0")"
mkdir "$out/classes" "$out/Examples" "$out/Tables"
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$out/classes" \
    ../../engine/core/src/main/java/org/gastronomica/Clearance.java lab/*.java Headers.java Qualification.java
run(){
    tool=$1
    shift
    java -Xmx768m -Djava.awt.headless=true -cp "$out/classes" "org.gastronomica.research.$tool" "$@"
}
run GapChecks
run GapReference > "$out/Reference.csv"
run StopReference > "$out/Stop.csv"
run Headers > "$out/Headers.csv"
for f in Reference Stop Headers; do cmp "$f.csv" "$out/$f.csv"; done
run Qualification > "$out/Sweep.csv"
run GapDeskTest "$out/Desk"
cp lab/*.slit lab/*.mshot "$out/Examples/"
for p in lab/*.slit; do
    n=$(basename "$p" .slit)
    run GapRun "$p" "$out/$n"
    cp "$out/$n/history.gap" "$out/Examples/$n.gap"
    cp "$out/$n/balance.csv" "$out/Tables/$n.csv"
done
run GapRun lab/Pulse.slit "$out/StopAt" - 0 237
run GapRun lab/Pulse.slit "$out/Continue" "$out/StopAt/history.gap" 237
run GapRun lab/Keep.slit "$out/Change" "$out/Pulse/history.gap" 240
for pair in Continue:Pulse Change:Keep;do
    for name in history.gap balance.csv slices.csv;do
        cmp "$out/${pair%:*}/$name" "$out/${pair#*:}/$name"
    done
done
cmp "$out/Desk/child.gap" "$out/Keep/history.gap"
python3 -IB verify.py "$out"
for shot in Pulse-418 Pulse-601 Keep-180 Reverse-150; do
    n=${shot%-*}
    run GapPlate "$out/Examples/$n.gap" "lab/$n.mshot" 3840 "${shot#*-}" "$out/$shot.png"
done
python3 -IB bundle.py "$out"
python3 -IB - "$out" <<'PY'
import sys,zipfile
def read(p):
    with zipfile.ZipFile(p+'/Beneath-the-Surface.zip') as z:
        return {k:z.read(k) for k in z.namelist()}
if read('downloads')!=read(sys.argv[1]):raise ValueError('Different offline kit')
PY
sh evidence/test.sh
sh mechanics/test.sh "$out/mechanics"
(cd thermal && python3 -IB paths.py > "$out/Paths.csv" && cmp Paths.csv "$out/Paths.csv" && python3 -IB slab.py > "$out/Slab.csv" && cmp Slab.csv "$out/Slab.csv")
if [ "${2:-}" = extended ];then
    sh trace/test.sh "$out/trace"
    sh enclosure/test.sh "$out/enclosure"
fi
echo "PASS Lipids XVI clearance, branches, reference tables, inspection kit, component controls and requested studies"
