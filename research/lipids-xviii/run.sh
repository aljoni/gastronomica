#!/bin/sh
# POSIX, JDK 21, Python 3.9+, fresh output directory
set -eu
mkdir "$1"
out=$(cd "$1" && pwd)
cd "$(dirname "$0")"
core=../../engine/core/src/main/java/org/gastronomica
mkdir "$out/classes" "$out/Examples" "$out/Tables"
javac -encoding UTF-8 -Xlint:all -Werror --release 21 -d "$out/classes" \
    "$core/Bridge.java" "$core/Bearing.java" lab/*.java Response.java
run() {
    class=$1
    shift
    java -Djava.awt.headless=true -Xmx768m -cp "$out/classes" "org.gastronomica.research.$class" "$@"
}
run LiftChecks > "$out/raw.csv" 2> "$out/timing.log"
awk '/^fixed|^moving/ {print > f; next} {print}' f="$out/Continuous.csv" "$out/raw.csv" > "$out/Sweep.csv"
run Response > "$out/Response.csv" 2> "$out/refinement.log"
run LiftDeskTest "$out/Desk"
for f in lab/*.rig;do
    name=$(basename "$f" .rig)
    run LiftRun "$f" "$out/$name"
    cp "$out/$name/history.lift" "$out/Examples/$name.lift"
    cp "$out/$name/balance.csv" "$out/Tables/$name.csv"
done
run LiftRun lab/Through.rig "$out/Pause" - 0 119
run LiftRun lab/Through.rig "$out/Continue" "$out/Pause/history.lift" 119
run LiftRun lab/Return.rig "$out/Fork" "$out/Through/history.lift" 60
for f in history.lift slices.csv balance.csv;do
    cmp "$out/Through/$f" "$out/Continue/$f"
    cmp "$out/Return/$f" "$out/Fork/$f"
done
cmp "$out/Desk/child.lift" "$out/Return/history.lift"
python3 -IB verify.py "$out"
python3 -IB feedback.py "$out" > "$out/Power.csv"
run LiftPlate "$out/Return/history.lift" lab/Probe.mshot 3840 120 "$out/Probe.png"
python3 -IB bundle.py "$out"
python3 -IB - "$out" <<'PY'
import sys,zipfile
def kit(p):
    with zipfile.ZipFile(p+'/Breaking-Contact-r2.zip') as z:
        return {k:z.read(k) for k in z.namelist()}
if kit('downloads/r2')!=kit(sys.argv[1]):raise ValueError('Different offline kit')
PY
sh edge/test.sh
sh trace/test.sh
sh origin/test.sh
if test "${2:-}" = extended;then
    sh ../lipids-xvii/run.sh "$out/Previous"
    sh ../lipids/run.sh "$out/Butter"
    grep '0.082525' "$out/Butter/verification.json"
fi
echo 'PASS motion, ring flux, feedback, access, order, capillarity, restart and instrument checks'
