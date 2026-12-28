#!/bin/sh
# Exercise the two read-only scientific displays against the verified study runs.
set -eu
umask 077
if [ "$#" != 4 ]; then
    echo 'Supply the build, III Study, IV Study and a new output directory.' >&2
    exit 2
fi
case $4 in /*) out=$4 ;; *) out=$PWD/$4 ;; esac
mkdir "$out"
export TMPDIR="$out"
pkg=org.gastronomica.research.desktop
java -Djava.awt.headless=true -Xmx384m -cp "$1/Lipids-III.jar" "$pkg.DeskCheck" "$out/III" "$2"
java -Djava.awt.headless=true -Xmx512m -cp "$1/Lipids-IV.jar" "$pkg.WorkspaceCheck" "$3" "$out/IV"
printf 'Verified both display paths. Component images in %s\n' "$out"
