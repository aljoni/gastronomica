#!/bin/sh
# Compile only in a fresh directory. This is a separate experiment.
set -eu
mkdir "$1"
out=$(cd "$1" && pwd)
cd "$(dirname "$0")"
python3 -IB variant.py ../../../../engine/core/src/main/java/org/gastronomica/FreeLiquid.java "$out/FreeLiquid.java"
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$out" "$out/FreeLiquid.java" Offset.java ../LiquidCheck.java ../Mirror.java
run() { cls=$1; shift; java -Xmx768m -cp "$out" "org.gastronomica.research.$cls" "$@"; }
run Offset
run LiquidCheck start "$out/check"
run LiquidCheck resume "$out/check"
for k in 20 32; do
    run Mirror 16 "$k" > "$out/mirror-$k.csv"
    python3 -IB - "$out/mirror-$k.csv" <<'PY'
import csv,sys
with open(sys.argv[1]) as f:
    rows=list(csv.DictReader(f))
assert len(rows)==36
for row in rows:
    if abs(float(row['mean_y_offset_m']))>=1e-9 or float(row['max_pair_distance_m'])>=1e-11 or int(row['misregistered_pairs'])!=0:
        raise ValueError(row)
print("No mismatched reflected pairs, 36 outputs")
PY
done
