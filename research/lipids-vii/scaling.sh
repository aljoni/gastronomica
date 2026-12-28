#!/bin/sh
# Re-enter with the same job directory to verify and reuse committed cases.
set -eu
umask 077
test "$#" = 1
case "$1" in /*) out=$1 ;; *) out=$PWD/$1 ;; esac
cd "$(dirname "$0")"
if ! test -d "$out"; then mkdir "$out"; fi
export TMPDIR="$out" LC_ALL=C PYTHONUTF8=1
python3 -IB scale.py "$out/Scale"
python3 -IB scale.py "$out/Mixed" --method mixed
python3 -IB scale.py "$out/Extension" --method mixed --grid 1280:.03125 2560:.03125 5120:.03125 10240:.03125 5120:.015625 10240:.015625 20480:.015625
python3 -IB scale.py "$out/Fraction" --method fraction --grid 20480:.015625 10240:.015625 5120:.015625 2560:.015625 1280:.015625 640:.015625
python3 -IB scale_report.py "$out"
