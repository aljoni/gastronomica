#!/bin/sh
set -eu
base="$(CDPATH='' cd "$(dirname "$0")/../.." && pwd)"
output="${1:-$base/core/build/baking-study}"
jar="$base/core/build/libs/gastronomica-0.10.0.jar"
if [ ! -f "$jar" ]; then
    echo "Build the 0.10.0 JAR with ./gradlew :core:jar from engine first." >&2
    exit 1
fi
mkdir -p "$output"
classes="$base/core/build/baking-study-classes"
mkdir -p "$classes"
javac --release 21 -Xlint:all -Werror -d "$classes" -cp "$jar" "$base/tools/baking/BakeStudy.java" "$base/tools/baking/Diagnostics.java"
java -Xms256m -Xmx512m -cp "$jar:$classes" BakeStudy "$output" "${2:-}"
java -Xmx512m -cp "$jar:$classes" Diagnostics > "$output/diagnostics.csv"
