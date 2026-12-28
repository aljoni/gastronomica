#!/bin/sh
# Output must be new. Run every restoration in its own JVM.
set -eu
case "$1" in /*) r=$1 ;; *) r=$PWD/$1 ;; esac
cd "$(dirname "$0")"
mkdir "$r" "$r/Classes" "$r/grid"
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$r/Classes" \
  ../../engine/core/src/main/java/org/gastronomica/ConfinedColumn.java Column.java Crossing.java
col() { java -Xmx128m -XX:-UsePerfData -cp "$r/Classes" Column "$@"; }
for name in base restricted sealed drained fixed constant layered scaled calibrated linear stiff flat lessPore narrow
do
    col "$name" 32 .25 "$r/$name"
done
for p in 100 10 0 400
do
    col resume "$r/base/60.col" "$p" "$r/restart-$p"
done
for name in linear base
do
    for n in 8 16 32 64 128
    do
        col "$name" "$n" .0625 "$r/grid/$name-$n"
    done
    for dt in 1 .5 .25 .125
    do
        col "$name" 64 "$dt" "$r/grid/$name-dt$dt"
    done
done
python3 -IB audit.py "$r"
python3 -IB recovery.py "$r" > "$r/recovery.json"
java -XX:-UsePerfData -Xmx128m -cp "$r/Classes" Crossing > "$r/crossings.csv"
python3 -IB viewer.py "$r" "$r/index.html"
