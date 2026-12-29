#!/bin/sh
set -eu
cd "$(dirname "$0")"
out=$1
mkdir "$out"
javac --release 21 -encoding UTF-8 -d "$out" ../../../engine/core/src/main/java/org/gastronomica/PhaseCell.java Cycles.java
java -Xmx192m -cp "$out" Cycles ../../lipids-viii/phase/material.csv "$out/data" 64 4 3 study
python3 -IB audit.py "$out/data" > "$out/metrics.json"
python3 -IB view.py "$out/data" "$out/Cycles.html"
