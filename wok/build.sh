#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
out=${1:?Provide a build directory}
mkdir -p "$out"
javac --source-path engine/core/src/main/java --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$out" engine/core/src/main/java/org/gastronomica/*.java wok/Trial.java
cp -R engine/core/src/main/resources/. "$out/"
