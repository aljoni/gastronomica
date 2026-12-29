#!/bin/sh
# Full small-sample qualification. Use an unused destination.
set -eu
mkdir "$1"
out=$(cd "$1" && pwd)
cd "$(dirname "$0")"
mkdir "$out/classes"
javac --release 21 -encoding UTF-8 -d "$out/classes" -sourcepath ../../engine/core/src/main/java lab/*.java press/*.java
launch() { cls=$1; shift; java -Xmx1g -Djava.awt.headless=true -cp "$out/classes" "org.gastronomica.research.$cls" "$@"; }
launch Expression > "$out/expression.csv"
python3 -IB press/independent.py "$out/expression.csv"
python3 -IB evidence/check.py
sh solid/test.sh "$out/body"
sh liquid/test.sh "$out/fluid"
for k in HEAT PRESS TILT COLUMN Benchmark;do
    launch MaterialRun "lab/$k.gmat" "$out/$k"
    python3 -IB verify.py "$out/$k" "$k"
done
launch MaterialRun lab/TILT.gmat "$out/resume" 29
launch MaterialRun lab/TILT.gmat "$out/resume"
launch MaterialRun lab/TILT.gmat "$out/resume"
cmp "$out/resume/observations.csv" "$out/TILT/observations.csv"
launch MaterialCheck "$out/broken" "$out/HEAT/record.gtape" "$out/TILT/record.gtape" "$out/PRESS/record.gtape" "$out/COLUMN/record.gtape"
launch MaterialPlate "$out/HEAT/record.gtape" lab/Shape.mcam 1360 10 "$out/heat.png"
python3 -IB bundle.py "$out"
echo "PASS Material Lab, recovery, thermal, release, fluid, empirical controls and source kit"
