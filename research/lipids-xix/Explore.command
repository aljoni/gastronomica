#!/bin/sh
set -eu
cd "$(dirname "$0")"
if [ -n "${JAVA_HOME:-}" ];then export PATH="$JAVA_HOME/bin:$PATH";fi
dest=$(mktemp -d "${TMPDIR:-.}/Gastronomica.XXXXXXXX")
javac --release 21 -encoding UTF-8 -d "$dest" source/*.java lab/*.java
java -Xmx1g -cp "$dest" org.gastronomica.research.HobLab
