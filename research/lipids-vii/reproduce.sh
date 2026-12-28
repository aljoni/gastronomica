#!/bin/sh
# Compute to a fresh directory. Do not change scientific configurations to match a reference.
set -eu
umask 077
test "$#" = 1 || { echo 'Usage: sh reproduce.sh NEW_OUTPUT' >&2; exit 2; }
case "$1" in /*) out=$1 ;; *) out=$PWD/$1 ;; esac
cd "$(dirname "$0")"
mkdir "$out"
mkdir "$out/tmp"
export TMPDIR="$out/tmp" LC_ALL=C PYTHONUTF8=1
python3 -IB evidence/test_evidence.py
python3 -IB evidence/compare.py > "$out/cross-method.json"
python3 -IB phase/check.py ../lipids/paths.csv > "$out/phase.json"
sh columns.sh "$out/columns"
python3 -IB transport/run.py "$out/tracer"
python3 -IB transport/viewer.py "$out/tracer" "$out/tracer/index.html"
sh refine/run.sh "$out/refine"
sh thermal/run.sh "$out/main"
sh spatial/run.sh "$out/main" "$out/spatial"
sh thermal/run.sh "$out/fine" fine
python3 -IB thermal/view.py "$out/main" "$out/Thermal.html" "$out/fine"
python3 -IB verify.py "$out"
