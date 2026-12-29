#!/bin/sh
set -eu
cd "$(dirname "$0")"
out=$(mktemp "${TMPDIR:-/tmp}/oil-shear.XXXXXXXX")
python3 -IB shear.py > "$out"
cmp Reference.csv "$out"
echo 'PASS exact interface replay'
