#!/bin/sh
set -eu
o=$(cd "$1" && pwd)
cd "$(dirname "$0")"
src=../../engine/core/src/main/java/org/gastronomica
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$o/classes" "$src/ConfinedBed.java" "$src/HeadReceiver.java" Filter.java Timing.java receiver/ReceiverProbe.java BedStudy.java failure/Stress.java
java -Xmx256m -cp "$o/classes" org.gastronomica.Filter > "$o/filter.csv"
python3 -IB filter.py < "$o/filter.csv" > "$o/filter.txt"
java -Xmx256m -cp "$o/classes" org.gastronomica.Timing > "$o/timing.csv"
java -Xmx256m -cp "$o/classes" org.gastronomica.Stress Cases.csv > "$o/stops.txt"
python3 -IB oracle/oracle.py > "$o/oracle.csv"
cmp oracle/oracle.csv "$o/oracle.csv"
python3 -IB receiver/verify.py "$o/classes" ../lipids-xx/receiver/strip.py > "$o/Results.csv" 2>"$o/Checks.txt"
cmp receiver/Results.csv "$o/Results.csv"
cmp receiver/Checks.txt "$o/Checks.txt"
for study in press/check networks/checks bounds/limits;do
 python3 -IB "$study.py" > "$o/${study%/*}.txt"
 cmp "${study%/*}/reference.txt" "$o/${study%/*}.txt"
done
echo "PASS slab filter, receiver, literature arithmetic and volume controls"
