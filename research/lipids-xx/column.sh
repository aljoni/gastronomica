#!/bin/sh
set -eu
mkdir "$1"
o=$(cd "$1" && pwd)
cd "$(dirname "$0")"
src=../../engine/core/src/main/java/org/gastronomica
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$o/classes" "$src"/DenseColumn.java "$src"/PhaseCell.java Study.java Selection.java
run(){
 java -Xmx256m -cp "$o/classes" org.gastronomica.research.Study "$o" "$@"
}
run
java -Xmx128m -cp "$o/classes" org.gastronomica.research.Selection > "$o/selection.csv"
for name in parent resume directCut resumeCut;do run "$name"; done
cmp "$o/parent.state" "$o/resume.state"
cmp "$o/directCut.state" "$o/resumeCut.state"
if cmp -s "$o/resumeCut.state" "$o/parent.state";then exit 1;fi
python3 -IB oracle.py >"$o/oracle.csv"
python3 -IB receiver/strip.py > "$o/Results.csv" 2> "$o/Checks.txt"
cmp receiver/Checks.txt "$o/Checks.txt"
cmp receiver/Results.csv "$o/Results.csv"
python3 -IB inspector.py "$o"
