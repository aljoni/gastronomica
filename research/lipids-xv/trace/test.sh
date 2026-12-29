#!/bin/sh
# JDK 21 and POSIX shell. Never compile into the source tree.
set -eu
if [ "$#" -lt 1 ] || [ "$#" -gt 2 ]; then
    echo "usage: sh test.sh NEW_DIRECTORY [CORE_JAVA_DIRECTORY]" >&2
    exit 2
fi
mkdir "$1"
out=$(cd "$1" && pwd)
if [ "$#" -eq 2 ]; then
    core=$(cd "$2" && pwd)
fi
cd "$(dirname "$0")"
core=${core:-../../../engine/core/src/main/java/org/gastronomica}
mkdir "$out/classes"
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$out/classes" \
    "$core/PanFilm.java" "$core/PanBody.java" "$core/PanRig.java" \
    TraceSweep.java TraceProfile.java TracerCheck.java TraceSheet.java ObliqueCheck.java PhaseTrace.java \
    Section.java DiversionCheck.java DiversionReplay.java
run() {
    tool=$1
    shift
    java -Xmx256m -Djava.awt.headless=true -cp "$out/classes" "org.gastronomica.research.$tool" "$@"
}
run TracerCheck "$out" > "$out/Labels.csv"
run ObliqueCheck > "$out/Oblique.csv"
run PhaseTrace > "$out/Phase.csv"
run DiversionCheck "$out/Feed.csv" > "$out/Coupled.csv"
run DiversionReplay "$out/Feed.csv" > "$out/Replay.csv"
for table in Labels Oblique Phase Feed Coupled Replay Profile
do
    cmp "tables/$table.csv" "$out/$table.csv"
done
cmp tables/Profile.svg "$out/Profile.svg"
echo 'PASS tracer, phase and obstruction checks. Matched seven tables and profile chart.'
