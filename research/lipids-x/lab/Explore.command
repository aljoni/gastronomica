#!/bin/sh
set -eu
cd "$(dirname "$0")"
if [ -n "${JAVA_HOME:-}" ];then export PATH="$JAVA_HOME/bin:$PATH";fi
dest=$(mktemp -d "${TMPDIR:-.}/Gastronomica.XXXXXXXX")
javac --release 21 -encoding UTF-8 -d "$dest" source/*.java
if [ "$#" -eq 0 ];then
    java -Xmx768m -cp "$dest" org.gastronomica.research.FatLab
else
    java -Xmx768m -cp "$dest" org.gastronomica.research.Comparison "$@"
fi
