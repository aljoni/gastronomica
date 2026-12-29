#!/bin/sh
# JDK 21 and Python 3.9+. A preexisting output path is never reused.
set -eu
if [ "$#" -lt 1 ] || [ "$#" -gt 2 ]; then echo "usage: sh test.sh NEW_DIRECTORY [extended]" >&2; exit 2; fi
mkdir "$1"
out=$(cd "$1" && pwd)
cd "$(dirname "$0")"
mkdir "$out/classes"
src=../../../engine/core/src/main/java/org/gastronomica/GravityFilm.java
javac --release 21 -encoding UTF-8 -d "$out/classes" "$src" FilmCheck.java
runcheck() { java -Xmx256m -cp "$out/classes" org.gastronomica.research.FilmCheck "$@"; }
if [ "${2:-}" = extended ]; then runcheck extended; else runcheck; fi
runcheck stop "$out/film.restart"
runcheck resume "$out/film.restart"
python3 -IB contact.py
