#!/bin/sh
set -eu
umask 077
test "$#" -eq 1 || { echo 'Usage: sh run.sh NEW_DIRECTORY' >&2; exit 2; }
case "$1" in
    /*) out=$1 ;;
    *) out=$PWD/$1 ;;
esac
mkdir "$out"
mkdir "$out/Classes" "$out/tmp"
export TMPDIR="$out/tmp"
cd "$(dirname "$0")"
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$out/Classes" Pulse.java
java -Xmx64m -XX:-UsePerfData -cp "$out/Classes" Pulse "$out"
python3 -IB verify.py "$out"
