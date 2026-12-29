#!/bin/sh
# POSIX shell and JDK 21. Does not modify XVI or XV.
set -eu
if [ "$#" -lt 1 ] || [ "$#" -gt 2 ]; then
    echo "usage: sh test.sh NEW_DIRECTORY [RESEARCH_DIRECTORY]" >&2
    exit 2
fi
mkdir "$1"
out=$(cd "$1" && pwd)
if [ "$#" -eq 2 ]; then
    prior=$(cd "$2" && pwd)
else
    prior=../..
fi
cd "$(dirname "$0")"
mkdir "$out/classes"
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$out/classes" \
    "$prior/lipids-xv/trace/TraceSweep.java" "$prior/lipids-xvi/trace/Mixture.java" \
    Ordered.java OrderChecks.java PulseStudy.java
run() {
    java -Xmx128m -Djava.awt.headless=true -cp "$out/classes" "org.gastronomica.research.$1"
}
run OrderChecks
run PulseStudy > "$out/Pulse.csv"
cmp tables/Pulse.csv "$out/Pulse.csv"
echo 'PASS confined provenance. Observations alone cannot establish local attribution.'
