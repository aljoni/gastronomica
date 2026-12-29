#!/bin/sh
set -eu
cd "$(dirname "$0")"
out=$1
mkdir "$out"
javac --release 21 -encoding UTF-8 -d "$out" ../../../engine/core/src/main/java/org/gastronomica/PhaseCell.java ../../lipids-ix/phase/Cycles.java Pairs.java
java -Xmx192m -cp "$out" Pairs ../../lipids-viii/phase/material.csv "$out/records.csv" "${2:-64}" "${3:-3}" > "$out/ledger.json"
python3 -IB audit.py "$out" > "$out/summary.json"
python3 -IB cold.py "$out" > "$out/cold.json"
python3 -IB verify.py "$out"
python3 -IB tests.py
python3 -IB view.py "$out" "$out/Return.html"
