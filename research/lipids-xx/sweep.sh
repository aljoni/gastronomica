#!/bin/sh
set -eu
cd "$(dirname "$0")"
src=../../engine/core/src/main/java/org/gastronomica
y=../lipids-xix
o=$1
mkdir "$o"
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$o/classes" "$src"/Island*.java "$src"/Bridge.java "$src"/PanHeat.java "$src"/PanPatch.java "$src"/PanSample.java "$src"/PanOil.java "$y"/lab/Hob.java PackingSweep.java
run(){
 java -Xmx1g -Djava.awt.headless=true -cp "$o/classes" org.gastronomica.research."$@"
}
for name in Direct Closed Continue Early;do
 case "$name" in
   Continue) plan=$y/release/Continue.hob;;
   Early) plan=Early.hob;;
   *) plan=$y/lab/$name.hob;;
 esac
 run Hob "$plan" "$o/$name"
 mv "$o/$name/history.pan" "$o/$name.pan"
done
python3 -IB audit/packing.py "$o" "$o/audit"
for f in history summary layers;do cmp "audit/reference/$f.csv" "$o/audit/$f.csv"; done
run PackingSweep "$o" Direct/4/4 Closed/4/4 Continue/4/4 Early/4/4 Direct/4/8 Direct/4/16 Direct/3/4 Direct/5/4 Direct/6/4 Direct/8/4 Closed/6/4 Closed/8/4 > "$o/grid.csv"
