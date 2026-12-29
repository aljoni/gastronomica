#!/bin/sh
set -eu
mkdir "$1"
d=$(cd "$1" && pwd)
export TMPDIR="$d"
cd "$(dirname "$0")"
base=../../lipids-viii/phase
src=../../../engine/core/src/main/java
javac --release 21 -encoding UTF-8 -sourcepath "$src" -d "$d" *.java "$base/ArrayTrial.java"
java -cp "$d" VerifyAnchors "$base/material.csv" > "$d/core.csv"
python3 -IB check_anchors.py "$d/core.csv"
python3 -IB anchors.py > "$d/anchors.json"
cmp anchors.json "$d/anchors.json"
for f in AMF AMF41;do
    java -Xmx224m -cp "$d" ArrayTrial "$base/material.csv" "$d/$f" "$f" split 2 2 10 34 140 180 0 34
done
java -Djava.awt.headless=true -Xmx768m -cp "$d" org.gastronomica.research.LabCheck "$d/AMF/field.f64" "$d/AMF41/field.f64"
for key in 1_4_split 2_2_split 2_4_split 3_4_split 2_2_flat;do
    set -- $(echo "$key" | tr _ ' ')
    java -Djava.awt.headless=true -Xmx512m -cp "$d" org.gastronomica.research.Comparison AMF41 10 34 140 "$@" > "$d/$key.csv"
done
for law in split flat;do
    java -Djava.awt.headless=true -Xmx512m -cp "$d" org.gastronomica.research.Comparison AMF41 20 34 140 2 2 "$law" > "$d/warm_$law.csv"
done
for level in 1 2 3;do
    java -Djava.awt.headless=true -Xmx512m -cp "$d" org.gastronomica.research.Comparison AMF41 20 34 140 "$level" 4 split > "$d/warm_${level}_4.csv"
done
python3 -IB verify.py "$d" > "$d/numerical.json"
cmp numerical.json "$d/numerical.json"
python3 -IB generate.py "$d/Landmarks.html"
