#!/bin/sh
set -eu
umask 077
test "$#" = 1
mkdir "$1"
out=$(cd "$1" && pwd)
export TMPDIR="$out"
cd "$(dirname "$0")"
sh flow/run.sh "$out/flow"
sh lab/run.sh "$out/lab"
sh phase/run.sh "$out/phase"
python3 -IB mechanics/gallery.py "$out/relaxation.html"
python3 -IB mechanics/plate.py "$out/comparison.svg"
cmp mechanics/comparison.svg "$out/comparison.svg"
sh accuracy/run.sh "$out/accuracy"
python3 -IB verify.py "$out"
python3 -IB bundle.py "$out"
