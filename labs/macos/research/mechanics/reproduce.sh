#!/bin/bash
# Run with JDK 21 on PATH. Never overwrite the forecast to check it.
set -euo pipefail
cd "$(dirname "$0")/../.."
r=research/mechanics
b=build/mechanics
mkdir -p "$b/classes"
for f in baseline forecast comparison; do shasum -a 256 -c "$r/$f.sha256"; done
cp="lib/gastronomica-0.6.0.jar"
javac --release 21 -encoding UTF-8 -cp "$cp" -d "$b/classes" "$r"/frozen/Engine/*.java "$r"/{External,MechanicsStudy,Trace,Sensitivity}.java
java -Xmx512m -cp "$b/classes:$cp" MechanicsStudy "$b"
java -Xmx512m -cp "$b/classes:$cp" External > "$b/transfer.csv"
java -Xmx512m -cp "$b/classes:$cp" Trace "$b/shape.csv"
java -Xmx512m -cp "$b/classes:$cp" Sensitivity > "$b/sensitivity.csv"
for f in trials stations transfer shape sensitivity; do cmp "$r/results/$f.csv" "$b/$f.csv"; done
echo "All three forecast exports and the additional geometry and sensitivity traces reproduced exactly."
