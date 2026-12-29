#!/bin/sh
# JDK 21 and Python >= 3.9. Use a fresh output path. No network.
set -eu
mkdir "$1"
out=$(cd "$1" && pwd)
cd "$(dirname "$0")"
mkdir "$out/classes"
if [ -d ../source ]; then
  src=../source
else
  src=../../../engine/core/src/main/java/org/gastronomica
fi
javac -encoding UTF-8 --release 21 -Xlint:all -Werror -d "$out/classes" \
  "$src"/Island*.java "$src"/Bridge.java "$src"/PanHeat.java "$src"/PanPatch.java \
  "$src"/PanSample.java "$src"/PanOil.java ../lab/*.java ./*.java
run() {
  name=$1
  shift
  java -Djava.awt.headless=true -Xmx1g -cp "$out/classes" "org.gastronomica.research.$name" "$@"
}
run Hob ../lab/Direct.hob "$out/Direct"
run Hob ../lab/Closed.hob "$out/Closed"
run Balance "$out/replay" "$out/Direct/history.pan" > "$out/Trace.txt"
run Hob Continue.hob "$out/branch" "$out/Direct/history.pan" 180
cmp "$out/replay/Continue.pan" "$out/branch/history.pan"
python3 -IB Independent.py "$out/Direct/history.pan" > "$out/direct.json"
python3 -IB Independent.py "$out/Closed/history.pan" > "$out/closed.json"
python3 -IB Independent.py "$out/branch/history.pan" > "$out/continued.json"
python3 -IB verify.py "$out"
if [ "${2:-}" = all ]; then
  run Sensitivity > "$out/Sensitivity.csv"
  cmp Sensitivity.csv "$out/Sensitivity.csv"
  echo 'PASS paired film, time and access sensitivity'
fi
