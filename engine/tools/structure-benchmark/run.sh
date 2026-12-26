#!/bin/sh
# Run from Core's project root. A second, historical jar is optional.
set -eu
here=$(dirname "$0")
current=$1
scratch=$(mktemp -d)
trap 'rm -f "$scratch"/*.class; rmdir "$scratch"' EXIT
javac --release 21 -cp "$current" -d "$scratch" "$here/StructureBenchmark.java"
echo 'core,mode,cells_per_column,round,simulated_s,elapsed_ns,final_mass_kg,disk_mean_C'
measure() {
    shasum -a 256 "$2" >&2
    java -Xms256m -Xmx256m -cp "$scratch:$2" StructureBenchmark "$1"
}
if [ "$#" -gt 1 ]; then measure 0.4.0 "$2"; fi
measure 0.5.0 "$current"
