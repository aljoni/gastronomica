#!/bin/sh
# POSIX shell, JDK 21. No changes to XV.
set -eu
if [ "$#" -lt 1 ] || [ "$#" -gt 2 ]; then
    echo "usage: sh test.sh NEW_DIRECTORY [XV_TRACE_DIRECTORY]" >&2
    exit 2
fi
mkdir "$1"
out=$(cd "$1" && pwd)
if [ "$#" -eq 2 ]; then
    old=$(cd "$2" && pwd)
else
    old=../../lipids-xv/trace
fi
cd "$(dirname "$0")"
mkdir "$out/classes"
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$out/classes" \
    "$old/TraceSweep.java" Mixture.java WaveStudy.java PassageStudy.java
run() {
    java -Xmx128m -Djava.awt.headless=true -cp "$out/classes" "$@"
}
run org.gastronomica.research.WaveStudy > "$out/Wave.csv"
run org.gastronomica.research.PassageStudy > "$out/Passage.csv"
run org.gastronomica.research.PassageStudy narrow-gap > "$out/Gap.csv"
for table in Wave Passage Gap
do
    cmp "tables/$table.csv" "$out/$table.csv"
done
echo 'PASS passive transport. Matched three tables. Local attribution remains uncertain.'
