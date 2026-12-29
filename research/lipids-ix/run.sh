#!/bin/sh
set -eu
test "$#" = 1
case "$1" in /*) out=$1 ;; *) out=$PWD/$1 ;; esac
mkdir "$out"
cd "$(dirname "$0")"
sh phase/run.sh "$out/phase"
python3 -IB phase/newton.py "$out/phase/data/bath.csv" >"$out/newton.json"
sh adaptive/run.sh "$out/adaptive"
python3 -IB mechanics/gallery.py "$out/conditioning.html"
python3 -IB mechanics/plate.py "$out/comparison.svg"
python3 -IB bundle.py "$out" > "$out/SHA256SUMS"
cat "$out/SHA256SUMS"
