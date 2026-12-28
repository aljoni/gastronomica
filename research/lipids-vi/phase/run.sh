#!/bin/sh
set -eu
umask 077
test "$#" = 1
case "$1" in /*) ;; *) echo "Supply a new absolute destination" >&2; exit 1 ;; esac
case "${CP:-}" in /*) ;; *) echo "Export CP as an absolute path to the compiled Core classes" >&2; exit 1 ;; esac
mkdir "$1"
cd "$(dirname "$0")"
java -XX:-UsePerfData -Xmx128m -Djava.awt.headless=true -Djava.io.tmpdir="$1" \
     -cp "$CP:../../../engine/core/src/main/resources" --source 21 PhaseLedger.java "$1"
