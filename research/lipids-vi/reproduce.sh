#!/bin/sh
# From the matching checkout. Never append to or merge old results.
set -eu
umask 077
export LC_ALL=C
test "$#" = 1
case "$1" in /*) out=$1 ;; *) exit 2 ;; esac
cd "$(dirname "$0")"
sh verify.sh "$out"
python3 -IB closure.py "$out"
export CP="$out/Classes" TMPDIR="$out/tmp"
sh tracer/run.sh "$out/Tracer"
javac -Xlint:all -Werror --release 21 -encoding UTF-8 -cp "$CP" -d "$CP" tracer/EnvelopeAudit.java
java -XX:-UsePerfData -Xmx256m -cp "$CP" EnvelopeAudit >"$out/envelope.csv"
if test -f reference.sha256; then
    ref="$PWD/reference.sha256"
    (cd "$out" && shasum -a 256 -c "$ref")
fi
