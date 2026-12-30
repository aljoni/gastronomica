#!/bin/sh
# POSIX, JDK 21, Python 3.9+, fresh output directory
set -eu
mkdir "$1"
out=$(cd "$1" && pwd)
cd "$(dirname "$0")"
core=../../engine/core/src/main/java/org/gastronomica
mkdir "$out/classes" "$out/Examples" "$out/Tables"
javac -encoding UTF-8 -Xlint:all -Werror --release 21 -d "$out/classes" \
    "$core/Bridge.java" lab/*.java Sweep.java "$core/PhaseCell.java" ../lipids-ix/phase/Cycles.java Contact.java
run() {
    class=$1
    shift
    java -Djava.awt.headless=true -Xmx768m -cp "$out/classes" "org.gastronomica.research.$class" "$@"
}
run DoseChecks > "$out/slab.csv"
run Sweep > "$out/Sweep.csv" 2> "$out/timing.csv"
java -Xmx256m -cp "$out/classes" Contact > "$out/Contact.csv"
run DoseDeskTest "$out/Desk"
for f in lab/*.dose;do
    name=$(basename "$f" .dose)
    run DoseRun "$f" "$out/$name"
    cp "$out/$name/history.bridge" "$out/Examples/$name.bridge"
    cp "$out/$name/balance.csv" "$out/Tables/$name.csv"
done
run DoseRun lab/Olive.dose "$out/Pause" - 0 119
run DoseRun lab/Olive.dose "$out/Continue" "$out/Pause/history.bridge" 119
run DoseRun lab/Cool.dose "$out/Fork" "$out/Olive/history.bridge" 60
for f in history.bridge slices.csv balance.csv;do
    cmp "$out/Olive/$f" "$out/Continue/$f"
    cmp "$out/Cool/$f" "$out/Fork/$f"
done
cmp "$out/Desk/child.bridge" "$out/Cool/history.bridge"
python3 -IB verify.py "$out"
run DosePlate "$out/Cool/history.bridge" lab/Probe.mshot 3840 120 "$out/Probe.png"
python3 -IB bundle.py "$out"
python3 -IB - "$out" <<'PY'
import sys,zipfile
def kit(p):
    with zipfile.ZipFile(p+'/The-Nature-of-Fat-r2.zip') as z:
        return {k:z.read(k) for k in z.namelist()}
if kit('downloads/r2')!=kit(sys.argv[1]):raise ValueError('Different offline kit')
PY
sh entry/test.sh
sh source/test.sh
python3 -IB origin/compare.py --check
sh trace/test.sh "$out/trace"
echo 'PASS thermal, pressure, phase, origin, contact, transport, restart, instrument and kit checks'
