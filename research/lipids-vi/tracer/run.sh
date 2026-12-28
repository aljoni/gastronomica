#!/bin/sh
# From research/lipids-vi. OUT and adjacent OUT.classes must be absent.
set -eu
umask 077
export LC_ALL=C
test "$#" = 1
case $1 in /*) out=$1 ;; *) exit 2 ;; esac
mkdir "$out"
export TMPDIR="$out"
cd "$(dirname "$0")"
sh ../../lipids-v/compile.sh "$out.classes"
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -cp "$out.classes" -d "$out.classes" Frozen.java Barrier.java
python3 -IB replay.py "$out.classes" "$out"
python3 -IB pulses.py "$out"
