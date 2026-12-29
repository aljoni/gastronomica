#!/bin/sh
set -eu
cd "$(dirname "$0")"
out=$(mktemp -d "${TMPDIR:-/tmp}/pan-oil.XXXXXXXX")
base=../../../engine/core/src/main/java/org/gastronomica
javac -encoding UTF-8 --release 21 -Xlint:all -Werror -d "$out" "$base"/Bridge.java "$base"/PanOil.java OilChecks.java
java -Xmx256m -cp "$out" org.gastronomica.research.OilChecks > "$out/check.csv"
cmp Reference.csv "$out/check.csv"
echo 'PASS exact oil results. Preserve any differences for investigation.'
