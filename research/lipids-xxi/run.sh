#!/bin/sh
# Unmodified reference programme. Supply an unused output directory.
set -eu
export LC_ALL=C
export PYTHONUTF8=1
base=$(cd "$(dirname "$0")" && pwd)
sh "$base/study.sh" "$1"
sh "$base/extra.sh" "$1"
if [ "${2:-standard}" = full ]; then sh "$base/refine.sh" "$1";fi
o=$(cd "$1" && pwd)
cd "$base"
python3 -IB verify.py "$o" > "$o/assessment.txt"
python3 -IB inspector.py "$o" "$o/Inspect.html"
python3 -IB plots.py "$o"
python3 -IB match.py "$o"
