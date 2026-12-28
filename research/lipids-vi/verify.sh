#!/bin/sh
set -eu
umask 077
test "$#" = 1
case "$1" in /*) out=$1 ;; *) exit 2 ;; esac
mkdir "$out"
mkdir "$out/tmp"
export CP="$out/Classes" TMPDIR="$out/tmp"
cd "$(dirname "$0")"
sh compile.sh "$CP"
java -XX:-UsePerfData -Xmx192m -cp "$CP" SeriesVI series "$out/Main"
java -XX:-UsePerfData -Xmx192m -cp "$CP" ForkVI prepare "$out/Parent"
java -XX:-UsePerfData -Xmx128m -cp "$CP" org.gastronomica.SurfaceVI >"$out/surface.csv"
python3 -IB pressure/run.py "$out/Pressure"
sh phase/run.sh "$out/Phase"
python3 -IB validate_view.py "$out/Main/view.json"
python3 -IB matrix.py "$CP" "$out/Grid"
python3 -IB audit.py "$out"
