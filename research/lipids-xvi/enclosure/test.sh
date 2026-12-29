#!/bin/sh
# Supply a new output directory. Leave the original tables in place.
set -eu
test "$#" = 1 || { echo "Usage: sh test.sh NEW_DIRECTORY" >&2; exit 2; }
mkdir "$1"
out=$(cd "$1" && pwd)
cd "$(dirname "$0")"
repo=${GASTRONOMICA_ROOT:-../../..}
core="$repo/engine/core/src/main/java/org/gastronomica"
mkdir "$out/classes"
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$out/classes" \
    "$core/IslandRig.java" "$core/IslandFilm.java" "$core/IslandBody.java" CompactFilm.java Enclosure.java
run() {
    java -Xmx256m -Djava.awt.headless=true -cp "$out/classes" "org.gastronomica.$1"
}
run CompactFilm > "$out/Compact.csv"
run Enclosure > "$out/Onsets.csv"
python3 -IB check.py "$out" "$repo/research/lipids-xv/Fronts.csv"
