#!/bin/sh
set -eu
umask 077
case "$#" in
  1) mode=main ;;
  2) test "$2" = fine || exit 2; mode=fine ;;
  *) echo 'Usage: sh run.sh NEW_OUTPUT [fine]' >&2; exit 2 ;;
esac
case "$1" in
  /*) out=$1 ;;
  *) out=$PWD/$1 ;;
esac
mkdir "$out"
mkdir "$out/tmp"
export TMPDIR="$out/tmp"
cd "$(dirname "$0")"
sh ../../lipids-vi/compile.sh "$out/Classes"
javac -encoding UTF-8 -Xlint:all -Werror --release 21 -cp "$out/Classes" -d "$out/Classes" EvaporatingFace.java ThermalVII.java
if [ "$mode" = fine ]; then
  set -- fine
else
  set --
fi
java -XX:-UsePerfData -Xmx160m -cp "$out/Classes" ThermalVII "$out" "$@"
python3 -IB audit.py "$out" "$mode"
