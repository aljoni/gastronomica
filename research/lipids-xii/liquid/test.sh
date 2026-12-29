#!/bin/sh
set -eu
mkdir "$1"
dest=$(cd "$1" && pwd)
cd "$(dirname "$0")"
mkdir "$dest/classes"
cpdir="$dest/classes"
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$cpdir" \
    ../../../engine/core/src/main/java/org/gastronomica/FreeLiquid.java \
    LiquidCheck.java Balance.java Mirror.java
run() { cls=$1; shift; java -Xmx768m -cp "$cpdir" "org.gastronomica.research.$cls" "$@"; }
run LiquidCheck start "$dest/computed"
run LiquidCheck resume "$dest/computed"
python3 -IB independent.py "$dest/computed/first.bin"
if test "${2:-}" = extended; then
    sh sweep.sh "$cpdir" > "$dest/sweep.csv"
    for n in 4 8; do run Balance "$n" > "$dest/balance-$n.csv"; done
    for k in 20 24 32; do run Mirror 16 "$k" > "$dest/mirror-$k.csv"; done
    for pair in 0.4/20 0.8/20 0.4/32; do
        f=${pair%/*}
        k=${pair#*/}
        # A rejected trajectory remains rejected. Treat a changed failure mode
        # or an unexpected pass on a fresh runtime as a discrepancy to inspect.
        if run LiquidCheck series . 16 true false .0001 "$f" "$k" > "$dest/rejected-$f-$k.csv" 2> "$dest/rejected-$f-$k.log"; then
            echo "Unexpected symmetry pass, compare marker histories." >&2
            exit 1
        fi
        grep 'AssertionError: Mirror drift' "$dest/rejected-$f-$k.log"
    done
    sh balanced/run.sh "$dest/balanced"
    python3 -IB compare.py "$dest"
fi
