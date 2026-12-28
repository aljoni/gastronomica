#!/bin/sh
set -eu
umask 077
if [ "$#" -ne 2 ]; then
  echo 'Usage: sh spatial/run.sh MAIN_DIR NEW_OUTPUT_DIR' >&2
  exit 2
fi
case "$1" in /*) main=$1 ;; *) main=$PWD/$1 ;; esac
case "$2" in /*) out=$2 ;; *) out=$PWD/$2 ;; esac
test -f "$main/history.csv"
mkdir "$out"
mkdir "$out/tmp"
export TMPDIR="$out/tmp"
cd "$(dirname "$0")"
sh ../../lipids-vi/compile.sh "$out/Classes"
javac -encoding UTF-8 -Xlint:all -Werror --release 21 -cp "$out/Classes" -d "$out/Classes" \
    ../thermal/EvaporatingFace.java ../thermal/ThermalVII.java SpatialVII.java
java -XX:-UsePerfData -Xmx96m -cp "$out/Classes" SpatialVII "$main" "$out"
python3 -IB check.py "$main" "$out"
