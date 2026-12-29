#!/bin/sh
# Independent 45 degree rotation, freezing and remelting controls.
set -eu
if [ "$#" -ne 1 ]; then echo "usage: sh cycle.sh NEW_DIRECTORY" >&2; exit 2; fi
mkdir "$1"
out=$(cd "$1" && pwd)
cd "$(dirname "$0")"
src=../../../engine/core/src/main/java/org/gastronomica
mkdir "$out/classes"
javac --release 21 -Xlint:all -Werror -encoding UTF-8 -d "$out/classes" "$src/PanFilm.java" PanCycle.java
java -Xmx256m -Djava.awt.headless=true -cp "$out/classes" org.gastronomica.research.PanCycle
