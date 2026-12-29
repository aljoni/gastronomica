#!/bin/sh
# Fresh, unprivileged output. No network or Studio needed. Optional second argument is a verified local gel ZIP.
set -eu
umask 077
case "$#" in 1|2) ;; *) echo "Usage: sh reproduce.sh NEW_DIRECTORY [gel.zip]" >&2; exit 2;; esac
case "$1" in /*) out=$1 ;; *) out=$PWD/$1 ;; esac
raw=""
if [ "$#" = 2 ]; then case "$2" in /*) raw=$2 ;; *) raw=$PWD/$2 ;; esac; fi
mkdir "$out" "$out/tmp"
export LC_ALL=C PYTHONUTF8=1 TMPDIR="$out/tmp"
cd "$(dirname "$0")"
sh phase/run.sh "$out/phase"
sh receiver/run.sh "$out/receiver"
sh adaptive/run.sh "$out/adaptive"
if command -v node >/dev/null; then
    node phase/check-fork.cjs "$out/phase"
    node receiver/check-viewer.cjs "$out/receiver/series/Receiver.html" "$out/receiver/series/plug.csv"
else
    echo "No Node. Browser-kernel and receiver script tests skipped."
fi
if [ -n "$raw" ]; then
    py=${SCI_PYTHON:-python3}
    (
        cd porous
        "$py" -B -m unittest -v test_cycles
        "$py" -B cycles.py "$raw" "$out/primary.json"
        "$py" -B cycles.py "$raw" "$out/native.json" --stride 1
        "$py" -B cycles.py "$raw" "$out/late.json" --late-tare
        "$py" -B sensitivity.py "$raw" "$out/primary.json" "$out/native.json" "$out/late.json" "$out/check.json"
        "$py" -B gallery.py "$raw" "$out/cycles.html"
    )
    echo "Mechanical data comparison completed."
else
    echo "No input archive. Using packaged gel viewer. No raw data refit or SciPy tests."
fi
python3 -IB package.py "$out" "$out/Inspectors.zip"
echo "Inspectors ready in $out"
