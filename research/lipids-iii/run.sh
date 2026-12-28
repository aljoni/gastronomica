#!/bin/sh
# The headless path never loads Swing, Studio or a renderer.
set -eu
umask 077
export LC_ALL=C
if [ "$#" -lt 1 ] || [ "$#" -gt 2 ] || [ -e "$1" ] || [ -L "$1" ]; then
    echo 'Provide a NEW output directory followed optionally by --final or --full.' >&2
    exit 2
fi
case "${2-}" in --final|--full|"") ;; *) exit 2 ;; esac
case "$1" in /*) out=$1 ;; *) out=$PWD/$1 ;; esac
mkdir "$out"
cd "$(dirname "$0")"
src=../../engine/core/src/main
classes=$(mktemp -d)
trap 'rm -rf "$classes"' EXIT
find "$src/java" -type f -name '*.java' | sort > "$classes/sources"
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$classes" @"$classes/sources" \
    ../lipids-ii/ReleaseStudy.java ButterStudy.java Joint.java JointStudy.java Controls.java FilterStudy.java Decant.java
compute() {
    java -Djava.awt.headless=true -Dfile.encoding=UTF-8 -Xmx192m -cp "$classes:$src/resources" "$@"
}
if [ "${2-}" = --final ]; then
    compute JointStudy "$out" --final
    python3 -IB record.py "$out" final
    exit 0
fi
for study in JointStudy ButterStudy Controls FilterStudy Decant; do
    compute "$study" "$out"
done
python3 -IB beef-assay.py > "$out/beef-assay.json"
python3 -IB halloumi.py > "$out/halloumi.json"
python3 -IB butter-check.py "$out" > "$out/butter.json"
python3 -IB check-controls.py "$out" > "$out/controls.json"
python3 -IB decant-check.py "$out" > "$out/decant.json"
python3 -IB origin-audit.py "$out" > "$out/sampled.json"
if [ "${2-}" = --full ]; then
    python3 -IB origin-audit.py "$out" --full > "$out/independent.json"
fi
python3 -IB record.py "$out" "${2-normal}"
