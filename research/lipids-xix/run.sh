#!/bin/sh
# Rebuild from a full source checkout. Pass a new output folder and optionally "extended".
set -eu
mkdir "$1"
out=$(cd "$1" && pwd)
cd "$(dirname "$0")"
core=../../engine/core/src/main/java/org/gastronomica
mkdir "$out/classes" "$out/Examples" "$out/Tables"
javac -encoding UTF-8 -Xlint:all -Werror --release 21 -d "$out/classes" \
    "$core"/Island*.java "$core"/Bridge.java "$core"/PanHeat.java "$core"/PanOil.java "$core"/PanSample.java "$core"/PanPatch.java lab/*.java Coupling.java DirectChecks.java History.java
run() {
    class=$1
    shift
    java -Djava.awt.headless=true -Xmx1g -cp "$out/classes" "org.gastronomica.research.$class" "$@"
}
for study in heat oil structure interface; do sh "$study/test.sh"; done
run HobDeskTest "$out/Desk"
for f in lab/*.hob;do
    n=$(basename "$f" .hob)
    run Hob "$f" "$out/$n"
    cp "$out/$n/history.pan" "$out/Examples/$n.pan"
    cp "$out/$n/summary.csv" "$out/Tables/$n.csv"
done
run Hob lab/Direct.hob "$out/Stop" - 0 127
run Hob lab/Direct.hob "$out/Continue" "$out/Stop/history.pan" 127
run Hob lab/Reverse.hob "$out/Fork" "$out/Olive/history.pan" 30
for f in summary.csv history.pan;do
    cmp "$out/Continue/$f" "$out/Direct/$f"
    cmp "$out/Fork/$f" "$out/Reverse/$f"
done
if run Hob lab/Reverse.hob "$out/False" "$out/Olive/history.pan" 31 2>"$out/refusal";then exit 1;fi
grep 'Cannot change the recorded prefix' "$out/refusal"
run HobFilm "$out/Release/history.pan" lab/Inspect.mshot 3840 120 "$out/Probe.png"
run HobFilm "$out/Direct/history.pan" lab/Surface.mshot 3840 200 "$out/Surface.png"
python3 -IB verify.py "$out"
python3 -IB bundle.py "$out"
python3 -IB - "$out" <<'PY'
import sys,zipfile
def kit(p):
    with zipfile.ZipFile(p+'/Into-the-Frying-Pan.zip') as z:
        return {k:z.read(k) for k in z.namelist()}
if kit('downloads')!=kit(sys.argv[1]):raise ValueError('Different offline kit')
PY
run DirectChecks > "$out/Direct.csv"
cmp Direct.csv "$out/Direct.csv"
run Coupling > "$out/Coupling.csv"
cmp Coupling.csv "$out/Coupling.csv"
run Coupling --replace > "$out/CouplingFilm.csv"
cmp CouplingFilm.csv "$out/CouplingFilm.csv"
if test "${2:-}" = extended; then
    run History > "$out/History.csv"
    cmp History.csv "$out/History.csv"
    run Coupling --high > "$out/CouplingHigh.csv"
    cmp CouplingHigh.csv "$out/CouplingHigh.csv"
    sh ../lipids-xv/run.sh "$out/Island"
    sh ../lipids-xviii/run.sh "$out/Previous" extended
fi
echo 'PASS finite pan, reciprocal transfer, free oil, history, branch, refusal and desktop'
