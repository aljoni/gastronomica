#!/bin/sh
# Compute and verify. Existing paths are never replaced. No graphics or network.
set -eu
umask 077
export LC_ALL=C
if [ "$#" != 1 ];then echo 'Pass a new directory' >&2;exit 2;fi
case $1 in /*) out=$1 ;; *) out=$PWD/$1 ;; esac
mkdir "$out"
cd "$(dirname "$0")"
d=$(mktemp -d)
trap 'rm -rf "$d"' EXIT
sh compile.sh "$d/classes"
cp="$d/classes:../../engine/core/src/main/resources"
for prog in ForkIV ButterIV CatchIV PanIV TraceIV SweepIV; do
    java -Djava.awt.headless=true -Dfile.encoding=UTF-8 -Xmx320m -cp "$cp" "$prog" "$out"
done
for check in fork-check butter-iv cheese-iv film-iv independent assess; do
    python3 -IB "$check.py" "$out"
done
python3 -IB record-iv.py "$out"
