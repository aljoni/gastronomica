#!/bin/sh
# Run from a fresh output path, using only Python standard library modules.
set -eu
if [ "$#" -ne 1 ]; then
    echo "usage: sh test.sh NEW_DIRECTORY" >&2
    exit 2
fi
mkdir "$1"
out=$(cd "$1" && pwd)
cd "$(dirname "$0")"
for study in shape slide
do
    python3 -IB "$study.py" > "$out/$study.csv"
    cmp "tables/$study.csv" "$out/$study.csv"
done
echo 'PASS independent synthetic deformation and sliding controls.'
