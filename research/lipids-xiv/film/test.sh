#!/bin/sh
# JDK 21 and Python 3.9+. Never reuse an existing verification directory.
set -eu
if [ "$#" -lt 1 ] || [ "$#" -gt 2 ] || [ "${2:-extended}" != extended ]; then
  echo "usage: sh test.sh NEW_DIRECTORY [extended]" >&2
  exit 2
fi
mkdir "$1"
out=$(cd "$1" && pwd)
cd "$(dirname "$0")"
src=../../../engine/core/src/main/java/org/gastronomica
compile() {
  mkdir "$1"
  javac --release 21 -Xlint:all -Werror -encoding UTF-8 -d "$1" "$src/GravityFilm.java" "$2" PanCheck.java
}
runcheck() {
  cp="$1"
  shift
  java -Xmx256m -Djava.awt.headless=true -cp "$cp" org.gastronomica.research.PanCheck "$@"
}
compile "$out/classes" "$src/PanFilm.java"
if [ "${2:-}" = extended ]; then runcheck "$out/classes" extended; else runcheck "$out/classes"; fi
runcheck "$out/classes" stop "$out/film.restart"
runcheck "$out/classes" resume "$out/film.restart"
python3 -IB pilot.py "$src/PanFilm.java" "$out/PanFilm.java"
compile "$out/pilot" "$out/PanFilm.java"
if [ "${2:-}" = extended ]; then runcheck "$out/pilot" extended; else runcheck "$out/pilot"; fi
