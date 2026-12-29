#!/bin/sh
set -eu
cd "$(dirname "$0")"
core=${1:-../../../engine/core/src/main/java/org/gastronomica/PanHeat.java}
scratch=$(mktemp -d "${TMPDIR:-/tmp}/heat-pan.XXXXXX")
javac -Xlint:all -Werror -encoding UTF-8 --release 21 -d "$scratch" "$core" HeatChecks.java
java -cp "$scratch" org.gastronomica.HeatChecks > "$scratch/out.csv"
python3 -IB compare.py "$scratch/out.csv"
