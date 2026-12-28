#!/bin/sh
set -eu
umask 077
if [ "$#" != 1 ] || [ -e "$1" ]; then echo 'Provide a new output directory.' >&2; exit 2; fi
case "$1" in /*) out="$1" ;; *) out="$PWD/$1" ;; esac
cd "$(dirname "$0")"
src=../../engine/core/src/main
classes=$(mktemp -d)
trap 'rm -rf "$classes"' EXIT
find "$src/java" -type f -name "*.java" > "$classes/sources"
javac -encoding UTF-8 --release 21 -Xlint:all -Werror -d "$classes" @"$classes/sources" LayerStudy.java
java -Xmx256m -cp "$classes:$src/resources" LayerStudy "$out"
python3 -IB transport.py > "$out/transport.json"
python3 -IB verify.py "$out" > "$out/verification.json"
python3 -IB inspect_layer.py "$out" "$out/Butter-in-section.html"
python3 -IB notebook.py "$out"
