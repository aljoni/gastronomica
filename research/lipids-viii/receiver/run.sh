#!/bin/sh
# Rebuild in a fresh directory. Custom R C G inputs run the plug protocol alone.
set -eu
umask 077
if [ "$#" -ne 1 ] && [ "$#" -ne 4 ]; then
    echo "Usage: sh run.sh NEW_DIRECTORY [R C G]" >&2
    exit 2
fi
case "$1" in /*) out=$1 ;; *) out=$PWD/$1 ;; esac
shift
cd "$(dirname "$0")"
mkdir "$out"
mkdir "$out/classes"
export TMPDIR="$out" PYTHONUTF8=1 LC_ALL=C
core=../../../engine/core/src/main/java/org/gastronomica/ConfinedColumn.java
javac -encoding UTF-8 --release 21 -Xlint:all -Werror -d "$out/classes" "$core" Blank.java Transfer.java
java -XX:-UsePerfData -Xmx128m -cp "$out/classes" Transfer "$out/series" "$@"
if [ "$#" -eq 0 ]; then
    python3 -IB audit.py "$out/series"
    python3 -IB inspector.py "$out/series"
    echo "Open $out/series/Receiver.html"
fi
