#!/bin/sh
set -eu
umask 077
export LC_ALL=C
if [ "$#" != 1 ] || [ -e "$1" ] || [ -L "$1" ]; then
    echo 'Provide one new destination directory.' >&2
    exit 2
fi
case "$1" in /*) out=$1 ;; *) out=$PWD/$1 ;; esac
mkdir "$out"
cd "$(dirname "$0")"
src=../../engine/core/src/main
classes=$(mktemp -d)
trap 'rm -rf "$classes"' EXIT
find "$src/java" -type f -name '*.java' | sort > "$classes/sources"
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$classes" @"$classes/sources" \
    ReleaseStudy.java CreepStudy.java FilmStudy.java Sensitivity.java
study() {
    java -Dfile.encoding=UTF-8 -Xmx192m -cp "$classes:$src/resources" "$@"
}
cp thermal-inputs.csv extraction-inputs.csv "$out/"
study ReleaseStudy "$out"
study CreepStudy > "$out/creep.csv"
study FilmStudy "$out"
study Sensitivity "$out"
python3 -IB cheese.py > "$out/cheese.json"
python3 -IB tissue.py > "$out/tissue.json"
python3 -IB audit.py "$out" > "$out/verification.json"
python3 -IB benchmarks.py "$out" > "$out/benchmarks.json"
python3 -IB view.py "$out" "$out/Inspector.html"
python3 -IB film-view.py "$out" "$out/Film.html"
python3 -IB notebook.py "$out"
